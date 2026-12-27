package com.example.ui

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.InvalidationTracker
import com.example.data.AppDatabase
import com.example.data.BackupSnapshotCodec
import com.example.data.BudgetDao
import com.example.data.DriveApiResult
import com.example.data.DriveAuthResult
import com.example.data.DriveBackupEntry
import com.example.data.GoogleDriveBackupManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DriveBackupUiState(
    val isConnected: Boolean = false,
    val accountEmail: String? = null,
    val autoBackupEnabled: Boolean = true,
    val isSyncing: Boolean = false,
    val isLoadingList: Boolean = false,
    val isRestoring: Boolean = false,
    val lastBackupTimestampMs: Long? = null,
    val backups: List<DriveBackupEntry> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val pendingResolution: PendingIntent? = null,
    val openRestoreDialogAfterConnect: Boolean = false
)

private enum class DriveUploadSlot {
    DAILY,
    MANUAL
}

private sealed class PendingDriveAction {
    data class Connect(val openRestoreDialogIfFound: Boolean, val uploadIfEmptyAndHasProfiles: Boolean) : PendingDriveAction()
    data class BackupNow(val activeProfileId: Int, val markValidatedMonthKey: String?) : PendingDriveAction()
    data object RefreshBackups : PendingDriveAction()
    data class RestoreBackup(
        val entry: DriveBackupEntry,
        val onComplete: (Boolean, String, Int?) -> Unit
    ) : PendingDriveAction()
}

/**
 * Pilote l'état de sauvegarde sur Google Drive (`appDataFolder`) :
 * - Sauvegarde automatique regroupée (~8 s après modification) : 2 récentes + 2 mensuelles
 * - Sauvegarde manuelle dédiée (remplace automatiquement la précédente manuelle)
 * - Filet de sécurité « Avant restauration » créé automatiquement avant toute restauration
 * - Restauration depuis l'onboarding ou Paramètres
 */
class GoogleDriveBackupViewModel(
    private val database: AppDatabase,
    private val dao: BudgetDao,
    private val appContext: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        DriveBackupUiState(
            isConnected = GoogleDriveBackupManager.isConnected(appContext),
            accountEmail = GoogleDriveBackupManager.getSavedEmail(appContext),
            autoBackupEnabled = GoogleDriveBackupManager.isAutoBackupEnabled(appContext),
            lastBackupTimestampMs = GoogleDriveBackupManager.getLastBackupTimestampMs(appContext)
        )
    )
    val uiState: StateFlow<DriveBackupUiState> = _uiState.asStateFlow()

    private var pendingAction: PendingDriveAction? = null
    private var debounceJob: Job? = null
    @Volatile
    private var suppressAutoBackupUntilMs: Long = 0L

    private val dbObserver = object : InvalidationTracker.Observer(
        "user_profiles",
        "categories",
        "transactions",
        "empirical_rules",
        "accounts",
        "project_goals",
        "account_history",
        "checking_balances"
    ) {
        override fun onInvalidated(tables: Set<String>) {
            scheduleDebouncedAutoBackup()
        }
    }

    init {
        database.invalidationTracker.addObserver(dbObserver)
        if (_uiState.value.isConnected) {
            refreshBackups(silentOnly = true)
        }
    }

    override fun onCleared() {
        super.onCleared()
        debounceJob?.cancel()
        database.invalidationTracker.removeObserver(dbObserver)
    }

    fun clearFeedback() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun consumePendingResolution() {
        _uiState.update { it.copy(pendingResolution = null) }
    }

    fun consumeOpenRestoreDialogRequest() {
        _uiState.update { it.copy(openRestoreDialogAfterConnect = false) }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        GoogleDriveBackupManager.saveAutoBackupEnabled(appContext, enabled)
        _uiState.update { it.copy(autoBackupEnabled = enabled) }
        if (!enabled) {
            debounceJob?.cancel()
        }
    }

    fun disconnect() {
        debounceJob?.cancel()
        pendingAction = null
        GoogleDriveBackupManager.saveConnectionState(appContext, connected = false, email = null)
        _uiState.update {
            it.copy(
                isConnected = false,
                accountEmail = null,
                lastBackupTimestampMs = null,
                backups = emptyList(),
                statusMessage = "Compte Google Drive déconnecté.",
                errorMessage = null,
                pendingResolution = null,
                openRestoreDialogAfterConnect = false
            )
        }
    }

    fun connectForBackup() {
        executeInteractiveAction(
            PendingDriveAction.Connect(
                openRestoreDialogIfFound = false,
                uploadIfEmptyAndHasProfiles = true
            )
        )
    }

    fun connectForRestore() {
        executeInteractiveAction(
            PendingDriveAction.Connect(
                openRestoreDialogIfFound = true,
                uploadIfEmptyAndHasProfiles = false
            )
        )
    }

    fun backupNow(activeProfileId: Int = 0, markValidatedMonthKey: String? = null) {
        debounceJob?.cancel()
        executeInteractiveAction(PendingDriveAction.BackupNow(activeProfileId, markValidatedMonthKey))
    }

    fun triggerPostValidationBackup(activeProfileId: Int, monthKey: String) {
        if (!_uiState.value.isConnected || !_uiState.value.autoBackupEnabled) return
        debounceJob?.cancel()
        viewModelScope.launch {
            runBackupWithAuth(
                activeProfileId = activeProfileId,
                markValidatedMonthKey = monthKey,
                slot = DriveUploadSlot.DAILY,
                silentOnly = true
            )
        }
    }

    fun refreshBackups(silentOnly: Boolean = false) {
        if (silentOnly) {
            viewModelScope.launch {
                runListWithAuth(silentOnly = true)
            }
        } else {
            executeInteractiveAction(PendingDriveAction.RefreshBackups)
        }
    }

    fun restoreBackup(
        entry: DriveBackupEntry,
        onComplete: (Boolean, String, Int?) -> Unit
    ) {
        debounceJob?.cancel()
        executeInteractiveAction(PendingDriveAction.RestoreBackup(entry, onComplete))
    }

    fun handleAuthorizationActivityResult(resultCode: Int, data: Intent?) {
        val action = pendingAction
        pendingAction = null
        if (resultCode != Activity.RESULT_OK || data == null) {
            _uiState.update {
                it.copy(
                    isSyncing = false,
                    isLoadingList = false,
                    isRestoring = false,
                    errorMessage = "Autorisation Google Drive annulée."
                )
            }
            return
        }
        when (val extracted = GoogleDriveBackupManager.extractTokenFromIntent(appContext, data)) {
            is DriveAuthResult.Authorized -> {
                if (action != null) {
                    viewModelScope.launch {
                        runActionWithToken(action, extracted.accessToken)
                    }
                }
            }
            is DriveAuthResult.Error -> {
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        isLoadingList = false,
                        isRestoring = false,
                        errorMessage = extracted.message
                    )
                }
            }
            is DriveAuthResult.NeedsResolution -> {
                _uiState.update { it.copy(pendingResolution = extracted.pendingIntent) }
            }
        }
    }

    private fun scheduleDebouncedAutoBackup() {
        val state = _uiState.value
        if (!state.isConnected || !state.autoBackupEnabled || state.isRestoring) return
        if (System.currentTimeMillis() < suppressAutoBackupUntilMs) return

        debounceJob?.cancel()
        debounceJob = viewModelScope.launch {
            delay(8_000L)
            val current = _uiState.value
            if (!current.isConnected || !current.autoBackupEnabled || current.isRestoring) return@launch
            if (System.currentTimeMillis() < suppressAutoBackupUntilMs) return@launch

            val completedProfiles = dao.getAllProfilesList().filter { it.isSetupComplete }
            if (completedProfiles.isEmpty()) return@launch

            runBackupWithAuth(
                activeProfileId = completedProfiles.first().id,
                markValidatedMonthKey = null,
                slot = DriveUploadSlot.DAILY,
                silentOnly = true
            )
        }
    }

    private fun executeInteractiveAction(action: PendingDriveAction) {
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
            when (val auth = GoogleDriveBackupManager.authorize(appContext)) {
                is DriveAuthResult.Authorized -> runActionWithToken(action, auth.accessToken)
                is DriveAuthResult.NeedsResolution -> {
                    pendingAction = action
                    _uiState.update { it.copy(pendingResolution = auth.pendingIntent) }
                }
                is DriveAuthResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            isLoadingList = false,
                            isRestoring = false,
                            errorMessage = auth.message
                        )
                    }
                }
            }
        }
    }

    private suspend fun runActionWithToken(action: PendingDriveAction, token: String) {
        when (action) {
            is PendingDriveAction.Connect -> {
                _uiState.update { it.copy(isLoadingList = true, errorMessage = null) }
                val email = GoogleDriveBackupManager.fetchAccountEmail(token)
                    ?: _uiState.value.accountEmail
                GoogleDriveBackupManager.saveConnectionState(appContext, connected = true, email = email)
                _uiState.update {
                    it.copy(
                        isConnected = true,
                        accountEmail = email
                    )
                }

                val listResult = executeWithTokenRetry(token, silentOnly = false) { activeToken ->
                    GoogleDriveBackupManager.listBackups(activeToken)
                }
                when (listResult) {
                    is DriveApiResult.Success -> {
                        val backups = listResult.data
                        val shouldOpenRestore = action.openRestoreDialogIfFound && backups.isNotEmpty()
                        val emptyMsg = if (action.openRestoreDialogIfFound && backups.isEmpty()) {
                            "Aucune sauvegarde trouvée sur ce compte Google Drive."
                        } else null

                        _uiState.update {
                            it.copy(
                                isLoadingList = false,
                                backups = backups,
                                openRestoreDialogAfterConnect = shouldOpenRestore,
                                statusMessage = if (!action.openRestoreDialogIfFound && backups.isNotEmpty()) {
                                    "Google Drive connecté (${backups.size} sauvegarde(s) disponible(s))."
                                } else null,
                                errorMessage = emptyMsg
                            )
                        }

                        if (action.uploadIfEmptyAndHasProfiles) {
                            val hasCompleted = dao.getAllProfilesList().any { it.isSetupComplete }
                            if (hasCompleted) {
                                runBackupWithToken(
                                    token = token,
                                    activeProfileId = 0,
                                    markValidatedMonthKey = null,
                                    slot = DriveUploadSlot.DAILY,
                                    silentOnly = false
                                )
                            }
                        }
                    }
                    is DriveApiResult.Error -> {
                        _uiState.update { it.copy(isLoadingList = false, errorMessage = listResult.message) }
                    }
                    DriveApiResult.Unauthorized -> {
                        _uiState.update {
                            it.copy(
                                isLoadingList = false,
                                errorMessage = "Session Google Drive expirée. Réessayez."
                            )
                        }
                    }
                }
            }

            is PendingDriveAction.BackupNow -> {
                runBackupWithToken(
                    token = token,
                    activeProfileId = action.activeProfileId,
                    markValidatedMonthKey = action.markValidatedMonthKey,
                    slot = DriveUploadSlot.MANUAL,
                    silentOnly = false
                )
            }

            PendingDriveAction.RefreshBackups -> {
                _uiState.update { it.copy(isLoadingList = true, errorMessage = null) }
                when (val res = executeWithTokenRetry(token, silentOnly = false) { GoogleDriveBackupManager.listBackups(it) }) {
                    is DriveApiResult.Success -> {
                        _uiState.update { it.copy(isLoadingList = false, backups = res.data) }
                    }
                    is DriveApiResult.Error -> {
                        _uiState.update { it.copy(isLoadingList = false, errorMessage = res.message) }
                    }
                    DriveApiResult.Unauthorized -> {
                        _uiState.update { it.copy(isLoadingList = false, errorMessage = "Reconnexion Google Drive requise.") }
                    }
                }
            }

            is PendingDriveAction.RestoreBackup -> {
                _uiState.update { it.copy(isRestoring = true, errorMessage = null, statusMessage = null) }
                when (val dl = executeWithTokenRetry(token, silentOnly = false) {
                    GoogleDriveBackupManager.downloadBackup(it, action.entry.id)
                }) {
                    is DriveApiResult.Success -> {
                        // Filet de sécurité : sauvegarde automatique de l'état local avant d'écraser
                        // (uniquement si l'appareil possède déjà au moins un profil configuré).
                        var updatedBackups: List<DriveBackupEntry>? = null
                        val hasExistingData = runCatching {
                            dao.getAllProfilesList().any { it.isSetupComplete }
                        }.getOrDefault(false)
                        if (hasExistingData) {
                            val preRestoreJson = runCatching {
                                BackupSnapshotCodec.exportFullBackupJson(
                                    dao = dao,
                                    context = appContext
                                )
                            }.getOrNull()
                            if (!preRestoreJson.isNullOrBlank()) {
                                val preRes = executeWithTokenRetry(token, silentOnly = true) { activeToken ->
                                    GoogleDriveBackupManager.uploadPreRestoreBackup(activeToken, preRestoreJson)
                                }
                                if (preRes is DriveApiResult.Success) {
                                    updatedBackups = preRes.data
                                }
                            }
                        }

                        suppressAutoBackupUntilMs = System.currentTimeMillis() + 6_000L
                        val restoreResult = BackupSnapshotCodec.restoreFullBackup(
                            database = database,
                            dao = dao,
                            context = appContext,
                            jsonString = dl.data,
                            replaceAllExisting = true
                        )
                        suppressAutoBackupUntilMs = System.currentTimeMillis() + 5_000L
                        _uiState.update {
                            it.copy(
                                isRestoring = false,
                                backups = updatedBackups ?: it.backups,
                                statusMessage = if (restoreResult.success) restoreResult.message else null,
                                errorMessage = if (!restoreResult.success) restoreResult.message else null
                            )
                        }
                        action.onComplete(restoreResult.success, restoreResult.message, restoreResult.firstProfileId)
                    }
                    is DriveApiResult.Error -> {
                        _uiState.update { it.copy(isRestoring = false, errorMessage = dl.message) }
                        action.onComplete(false, dl.message, null)
                    }
                    DriveApiResult.Unauthorized -> {
                        val msg = "Session Google Drive expirée. Réessayez."
                        _uiState.update { it.copy(isRestoring = false, errorMessage = msg) }
                        action.onComplete(false, msg, null)
                    }
                }
            }
        }
    }

    private suspend fun runBackupWithAuth(
        activeProfileId: Int,
        markValidatedMonthKey: String?,
        slot: DriveUploadSlot,
        silentOnly: Boolean
    ) {
        when (val auth = GoogleDriveBackupManager.authorize(appContext)) {
            is DriveAuthResult.Authorized -> {
                runBackupWithToken(auth.accessToken, activeProfileId, markValidatedMonthKey, slot, silentOnly)
            }
            is DriveAuthResult.NeedsResolution -> {
                if (silentOnly) {
                    _uiState.update { it.copy(errorMessage = "Reconnexion Google Drive requise dans Paramètres.") }
                } else {
                    pendingAction = PendingDriveAction.BackupNow(activeProfileId, markValidatedMonthKey)
                    _uiState.update { it.copy(pendingResolution = auth.pendingIntent) }
                }
            }
            is DriveAuthResult.Error -> {
                if (!silentOnly) {
                    _uiState.update { it.copy(errorMessage = auth.message) }
                }
            }
        }
    }

    private suspend fun runListWithAuth(silentOnly: Boolean) {
        val auth = GoogleDriveBackupManager.authorize(appContext)
        if (auth is DriveAuthResult.Authorized) {
            when (val res = executeWithTokenRetry(auth.accessToken, silentOnly) { GoogleDriveBackupManager.listBackups(it) }) {
                is DriveApiResult.Success -> _uiState.update { it.copy(backups = res.data) }
                else -> {}
            }
        }
    }

    private suspend fun runBackupWithToken(
        token: String,
        activeProfileId: Int,
        markValidatedMonthKey: String?,
        slot: DriveUploadSlot,
        silentOnly: Boolean
    ) {
        _uiState.update { it.copy(isSyncing = true, errorMessage = if (silentOnly) it.errorMessage else null) }
        val json = runCatching {
            BackupSnapshotCodec.exportFullBackupJson(
                dao = dao,
                context = appContext,
                activeProfileId = activeProfileId,
                markValidatedMonthKey = markValidatedMonthKey
            )
        }.getOrNull()

        if (json.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    isSyncing = false,
                    errorMessage = if (!silentOnly) "Impossible de préparer la sauvegarde." else it.errorMessage
                )
            }
            return
        }

        when (val res = executeWithTokenRetry(token, silentOnly) { activeToken ->
            when (slot) {
                DriveUploadSlot.DAILY -> GoogleDriveBackupManager.uploadDailyBackup(activeToken, json)
                DriveUploadSlot.MANUAL -> GoogleDriveBackupManager.uploadManualBackup(activeToken, json)
            }
        }) {
            is DriveApiResult.Success -> {
                val nowMs = System.currentTimeMillis()
                GoogleDriveBackupManager.saveLastBackupTimestampMs(appContext, nowMs)
                val successMsg = if (slot == DriveUploadSlot.MANUAL) {
                    "Sauvegarde manuelle effectuée ✓"
                } else {
                    "Sauvegarde Google Drive effectuée ✓"
                }
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        lastBackupTimestampMs = nowMs,
                        backups = res.data,
                        errorMessage = null,
                        statusMessage = if (!silentOnly) successMsg else it.statusMessage
                    )
                }
            }
            is DriveApiResult.Error -> {
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        errorMessage = if (!silentOnly) res.message else it.errorMessage
                    )
                }
            }
            DriveApiResult.Unauthorized -> {
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        errorMessage = "Reconnexion Google Drive requise."
                    )
                }
            }
        }
    }

    private suspend fun <T> executeWithTokenRetry(
        initialToken: String,
        silentOnly: Boolean,
        block: suspend (String) -> DriveApiResult<T>
    ): DriveApiResult<T> {
        val first = block(initialToken)
        if (first !is DriveApiResult.Unauthorized) return first

        GoogleDriveBackupManager.clearToken(appContext, initialToken)
        return when (val refreshed = GoogleDriveBackupManager.authorize(appContext)) {
            is DriveAuthResult.Authorized -> block(refreshed.accessToken)
            is DriveAuthResult.NeedsResolution -> {
                if (!silentOnly) {
                    _uiState.update { it.copy(pendingResolution = refreshed.pendingIntent) }
                }
                DriveApiResult.Unauthorized
            }
            is DriveAuthResult.Error -> DriveApiResult.Error(refreshed.message)
        }
    }
}
