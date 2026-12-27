package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Account
import com.example.data.AccountHistory
import com.example.data.BankTransaction
import com.example.data.BudgetDao
import com.example.data.Category
import com.example.data.CheckingBalance
import com.example.data.isDebitCategory
import com.example.data.isCreditCategory
import com.example.data.isOutflow
import com.example.data.toDbTypeString
import com.example.data.EmpiricalRule
import com.example.data.ProjectGoal
import com.example.data.UserProfile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class DemoProfileType(
    val title: String,
    val description: String,
    val emoji: String,
    val tag: String
) {
    PICSOU(
        title = "Picsou Deluxe",
        description = "Patrimoine équilibré (30k€), 2 cartes bancaires, épargne diversifiée & projets types",
        emoji = "💰",
        tag = "Équilibré"
    ),
    STUDENT(
        title = "Thomas - Étudiant",
        description = "Budget serré (~950€/mois), bourse CROUS, jobs d'été/cours, Livret Jeune & LEP, 1 carte",
        emoji = "🎓",
        tag = "Budget serré"
    ),
    COUPLE(
        title = "Emma & Lucas - Jeune Couple",
        description = "Double salaire (~4.6k€/mois), compte joint & perso (3 cartes), PEL & projet achat immo",
        emoji = "👫",
        tag = "Comptes partagés"
    ),
    EXECUTIVE(
        title = "Alexandre - Cadre Sup",
        description = "Hauts flux (~8k€/mois), bonus, SCPI, PEA, Assurance-Vie, patrimoine élevé (~180k€)",
        emoji = "💼",
        tag = "Haut patrimoine"
    )
}

class ProfileViewModel(
    private val dao: BudgetDao,
    private val context: android.content.Context,
    private val database: com.example.data.AppDatabase? = null
) : ViewModel() {

    private val profilePrefs by lazy {
        context.getSharedPreferences("app_profile_prefs", android.content.Context.MODE_PRIVATE)
    }

    private fun persistActiveProfileId(id: Int?) {
        if (id != null && id > 0) {
            profilePrefs.edit().putInt("last_active_profile_id", id).apply()
        } else {
            profilePrefs.edit().remove("last_active_profile_id").apply()
        }
    }

    fun getSavedActiveProfileId(): Int? {
        val saved = profilePrefs.getInt("last_active_profile_id", -1)
        return if (saved > 0) saved else null
    }

    val activeProfileId = MutableStateFlow<Int?>(getSavedActiveProfileId())

    val profiles: StateFlow<List<UserProfile>> = dao.getAllProfiles().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val activeProfile: StateFlow<UserProfile?> = combine(profiles, activeProfileId) { list, id ->
        list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val categories: StateFlow<List<Category>> = activeProfile.flatMapLatest { p ->
        if (p == null) flowOf(emptyList()) else dao.getAllCategories(p.id)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val goals: StateFlow<List<ProjectGoal>> = activeProfile.flatMapLatest { p ->
        if (p == null) flowOf(emptyList()) else dao.getAllProjectGoals(p.id)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    init {
        viewModelScope.launch {
            activeProfile
                .distinctUntilChangedBy { p -> p?.let { Triple(it.id, it.isSetupComplete, it.isGoalsEnabled) } }
                .collectLatest { p ->
                    if (p != null) {
                        cleanupDuplicateRules(p.id)
                        cleanupDuplicateCushionGoals(p.id)
                        ensureSafetyCushionGoal(p.id)
                        autoValidatePastMonths(p.id)
                    }
                }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val accounts: StateFlow<List<Account>> = activeProfile.flatMapLatest { p ->
        if (p == null) flowOf(emptyList()) else dao.getAllAccounts(p.id)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val accountHistory: StateFlow<List<AccountHistory>> = activeProfile.flatMapLatest { p ->
        if (p == null) flowOf(emptyList()) else dao.getAccountHistory(p.id)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val rules: StateFlow<List<EmpiricalRule>> = activeProfile.flatMapLatest { p ->
        if (p == null) flowOf(emptyList()) else dao.getAllRulesFlow(p.id)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun setActiveProfileId(id: Int) {
        activeProfileId.value = id
        persistActiveProfileId(id)
        cleanupDuplicateRules(id)
        cleanupDuplicateCushionGoals(id)
        ensureSafetyCushionGoal(id)
        autoValidatePastMonths(id)
    }

    fun cleanupDuplicateCushionGoals(profileId: Int) {
        if (profileId <= 0) return
        viewModelScope.launch {
            val list = dao.getAllProjectGoalsList().filter { it.profileId == profileId }
            val cushionGoals = list.filter { isSecurityCushionGoal(it) }
            if (cushionGoals.size > 1) {
                // Keep the cushion with the highest targetAmount (or the first one if all zero)
                val primaryCushion = cushionGoals.maxByOrNull { it.targetAmount } ?: cushionGoals.first()
                val duplicates = cushionGoals.filter { it.id != primaryCushion.id }
                duplicates.forEach { dup ->
                    dao.deleteProjectGoal(dup.id)
                }
            }
        }
    }

    fun ensureSafetyCushionGoal(profileId: Int) {
        if (profileId <= 0) return
        viewModelScope.launch {
            val profile = profiles.value.firstOrNull { it.id == profileId }
            // Do not auto-create a cushion goal while the user is still in the onboarding wizard
            if (profile != null && !profile.isSetupComplete) {
                return@launch
            }
            cleanupDuplicateCushionGoals(profileId)
            val list = dao.getAllProjectGoalsList().filter { it.profileId == profileId }
            val existingCushion = list.firstOrNull { isSecurityCushionGoal(it) }
            if (existingCushion != null) {
                val trimmed = existingCushion.name.trim()
                if (trimmed.contains("coussin", ignoreCase = true)) {
                    val renamed = Regex("(?i)coussin de s[ée]curit[ée]").replace(trimmed, "Épargne de précaution")
                        .let { if (it.contains("coussin", ignoreCase = true)) "Épargne de précaution" else it }
                    if (renamed != existingCushion.name) {
                        dao.upsertProjectGoal(existingCushion.copy(name = renamed))
                    }
                }
            } else if (profile != null && profile.isSetupComplete && profile.isGoalsEnabled) {
                dao.upsertProjectGoal(
                    ProjectGoal(
                        profileId = profileId,
                        name = "Épargne de précaution",
                        targetAmount = 0.0,
                        currentAmount = 0.0,
                        emoji = "🛡️",
                        targetDate = null
                    )
                )
            }
        }
    }

    fun autoValidatePastMonths(profileId: Int) {
        if (profileId <= 0) return
        viewModelScope.launch {
            val currentYearMonth = java.time.YearMonth.now().toString()
            val categories = dao.getCategoriesSync(profileId)
            val fallbackDebit = categories.firstOrNull { it.isDebitCategory() }?.id
            val fallbackCredit = categories.firstOrNull { it.isCreditCategory() }?.id
            val pastTxs = dao.getAllTransactionsList().filter { it.profileId == profileId && it.importedAtMonth < currentYearMonth }

            val toUpdate = pastTxs.filter { !it.isValidated || it.categoryId == null }
            if (toUpdate.isNotEmpty()) {
                val updatedTxs = toUpdate.map { tx ->
                    val catId = tx.categoryId ?: if (tx.isDebit) fallbackDebit else fallbackCredit
                    tx.copy(isValidated = true, categoryId = catId)
                }
                dao.insertTransactions(updatedTxs)
            }
            dao.validatePastCheckingBalances(profileId, currentYearMonth)
        }
    }

    fun cleanupDuplicateRules(profileId: Int) {
        if (profileId <= 0) return
        viewModelScope.launch {
            val rawRules = dao.getAllRules(profileId)
            if (rawRules.isEmpty()) return@launch

            val grouped = rawRules.groupBy {
                val extracted = extractKeywordFromLabel(it.keyword)
                if (extracted.isNotBlank()) extracted else it.keyword.trim().uppercase()
            }

            for ((cleanKw, ruleList) in grouped) {
                if (cleanKw.isBlank()) continue
                val mainRule = ruleList.maxByOrNull { it.occurrenceCount } ?: ruleList.first()
                if (mainRule.keyword != cleanKw) {
                    dao.upsertRule(mainRule.copy(keyword = cleanKw))
                }
                ruleList.filter { it.id != mainRule.id }.forEach { duplicate ->
                    dao.deleteRule(duplicate.id)
                }
            }
        }
    }

    fun upsertCategory(category: Category) {
        val pid = activeProfile.value?.id ?: category.profileId
        val cleanName = category.name.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            val existing = dao.getCategoriesSync(pid)
            if (existing.any { it.id != category.id && it.name.trim().equals(cleanName, ignoreCase = true) }) {
                return@launch
            }
            dao.insertCategory(category.copy(profileId = pid, name = cleanName))
        }
    }

    fun addCategory(
        name: String,
        estimatedBudget: Double = 0.0,
        isDebitBudget: Boolean = true,
        coefficient: Double = 1.0,
        categoryType: com.example.data.CategoryType = if (isDebitBudget) com.example.data.CategoryType.DEBIT else com.example.data.CategoryType.CREDIT
    ) {
        val pid = activeProfile.value?.id ?: 0
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            val existing = dao.getCategoriesSync(pid)
            if (existing.any { it.name.trim().equals(cleanName, ignoreCase = true) }) {
                return@launch
            }
            dao.insertCategory(
                Category(
                    profileId = pid,
                    name = cleanName,
                    isSuperficial = false,
                    estimatedBudget = estimatedBudget,
                    coefficient = coefficient,
                    categoryType = categoryType.toDbTypeString(),
                    isDebitBudget = categoryType.isOutflow()
                )
            )
        }
    }

    fun deleteCategory(id: Int) {
        val pid = activeProfile.value?.id ?: 0
        viewModelScope.launch {
            val transactions = dao.getAllTransactionsList().filter { it.profileId == pid }
            val hasLinkedTransactions = transactions.any { it.categoryId == id }
            if (hasLinkedTransactions) {
                val currentCats = dao.getCategoriesSync(pid)
                val cat = currentCats.firstOrNull { it.id == id }
                if (cat != null) {
                    val archivedName = if (cat.name.contains("(Archivée)", ignoreCase = true)) cat.name else "${cat.name} (Archivée)"
                    dao.insertCategory(cat.copy(name = archivedName, estimatedBudget = 0.0))
                } else {
                    dao.deleteCategory(id)
                }
            } else {
                dao.deleteCategory(id)
            }
        }
    }

    fun upsertProjectGoal(goal: ProjectGoal) {
        val pid = activeProfile.value?.id ?: goal.profileId
        viewModelScope.launch {
            dao.upsertProjectGoal(goal.copy(profileId = pid))
        }
    }

    fun deleteProjectGoal(id: Int) {
        viewModelScope.launch {
            val goal = goals.value.firstOrNull { it.id == id }
            if (goal != null && isSecurityCushionGoal(goal)) {
                return@launch
            }
            dao.deleteProjectGoal(id)
        }
    }

    fun upsertAccount(account: Account, dateIso: String? = null) {
        val pid = activeProfile.value?.id ?: account.profileId
        viewModelScope.launch {
            val updatedAcc = account.copy(profileId = pid)
            dao.upsertAccount(updatedAcc)
            if (dateIso != null && pid > 0) {
                val yearMonth = dateIso.take(7)
                dao.deleteAccountHistoryForMonth(pid, updatedAcc.id, yearMonth)
                dao.insertAccountHistory(
                    AccountHistory(
                        profileId = pid,
                        accountId = updatedAcc.id,
                        accountName = updatedAcc.name,
                        balance = updatedAcc.balance,
                        date = dateIso,
                        tranchesJson = updatedAcc.tranchesJson
                    )
                )
            }
        }
    }

    fun deleteAccount(id: Int) {
        viewModelScope.launch {
            dao.deleteAccount(id)
        }
    }

    fun upsertRule(keyword: String, categoryId: Int, ruleId: Int = 0) {
        val pid = activeProfile.value?.id ?: 0
        if (pid <= 0) return
        val extracted = extractKeywordFromLabel(keyword)
        val cleanKw = if (extracted.isNotBlank()) extracted else keyword.trim().uppercase()
        if (cleanKw.isBlank()) return
        viewModelScope.launch {
            val rules = dao.getAllRules(pid)
            val existing = if (ruleId != 0) rules.firstOrNull { it.id == ruleId }
                           else rules.firstOrNull { it.keyword.equals(cleanKw, ignoreCase = true) }
            val targetId = existing?.id ?: ruleId
            dao.upsertRule(EmpiricalRule(id = targetId, profileId = pid, keyword = cleanKw, categoryId = categoryId))
        }
    }

    fun deleteRule(id: Int) {
        viewModelScope.launch {
            dao.deleteRule(id)
        }
    }

    fun upsertProfile(profile: UserProfile, onComplete: ((UserProfile) -> Unit)? = null) {
        viewModelScope.launch {
            val newId = dao.upsertProfile(profile)
            val updated = if (profile.id == 0) profile.copy(id = newId.toInt()) else profile
            activeProfileId.value = updated.id
            persistActiveProfileId(updated.id)
            onComplete?.invoke(updated)
        }
    }

    fun updateProfile(profile: UserProfile, onComplete: ((UserProfile) -> Unit)? = null) {
        viewModelScope.launch {
            dao.upsertProfile(profile)
            onComplete?.invoke(profile)
        }
    }

    fun createDemoProfile(
        type: DemoProfileType,
        context: android.content.Context,
        onComplete: ((UserProfile) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val demo = when (type) {
                DemoProfileType.PICSOU -> com.example.data.DemoProfileGenerator.createDemoProfile(context, dao)
                DemoProfileType.STUDENT -> com.example.data.DemoProfileGenerator.createStudentDemoProfile(context, dao)
                DemoProfileType.COUPLE -> com.example.data.DemoProfileGenerator.createCoupleDemoProfile(context, dao)
                DemoProfileType.EXECUTIVE -> com.example.data.DemoProfileGenerator.createExecutiveDemoProfile(context, dao)
            }
            activeProfileId.value = demo.id
            persistActiveProfileId(demo.id)
            onComplete?.invoke(demo)
        }
    }

    fun createDemoProfile(context: android.content.Context, onComplete: ((UserProfile) -> Unit)? = null) {
        createDemoProfile(DemoProfileType.PICSOU, context, onComplete)
    }

    fun deleteProfile(id: Int) {
        viewModelScope.launch {
            dao.deleteProfileAndAllData(id)
            if (activeProfileId.value == id) {
                val remaining = profiles.value.filter { it.id != id }
                val nextId = remaining.firstOrNull()?.id
                activeProfileId.value = nextId
                persistActiveProfileId(nextId)
            }
        }
    }

    fun exportBackupJson(onResult: (String) -> Unit) =
        exportBackupJson(markValidatedMonthKey = null, selectedProfileIds = null, onResult = onResult)

    fun exportBackupJson(
        markValidatedMonthKey: String?,
        onResult: (String) -> Unit
    ) = exportBackupJson(markValidatedMonthKey = markValidatedMonthKey, selectedProfileIds = null, onResult = onResult)

    fun exportBackupJson(
        markValidatedMonthKey: String? = null,
        selectedProfileIds: Set<Int>? = null,
        onResult: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = runCatching {
                com.example.data.BackupSnapshotCodec.exportBackupJson(
                    dao = dao,
                    context = context,
                    selectedProfileIds = selectedProfileIds,
                    isParametersOnly = false,
                    activeProfileId = activeProfile.value?.id ?: 0,
                    markValidatedMonthKey = markValidatedMonthKey,
                    prettyPrint = true
                )
            }.getOrElse { "{}" }
            onResult(result)
        }
    }

    fun exportParametersJson(
        selectedProfileIds: Set<Int>? = null,
        onResult: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = runCatching {
                com.example.data.BackupSnapshotCodec.exportBackupJson(
                    dao = dao,
                    context = context,
                    selectedProfileIds = selectedProfileIds,
                    isParametersOnly = true,
                    activeProfileId = activeProfile.value?.id ?: 0,
                    markValidatedMonthKey = null,
                    prettyPrint = true
                )
            }.getOrElse { "{}" }
            onResult(result)
        }
    }

    fun inspectBackupJson(
        jsonString: String,
        onResult: (com.example.data.BackupInspectionResult) -> Unit
    ) {
        viewModelScope.launch {
            val inspection = com.example.data.BackupSnapshotCodec.inspectBackup(dao, jsonString)
            onResult(inspection)
        }
    }

    fun importBackupSmart(
        jsonString: String,
        actionsBySourceProfileId: Map<Int, com.example.data.ProfileImportAction>,
        onResult: (Boolean, String, Int?) -> Unit
    ) {
        viewModelScope.launch {
            val db = database
            if (db == null) {
                onResult(false, "Base de données indisponible.", null)
                return@launch
            }
            val res = com.example.data.BackupSnapshotCodec.importProfilesSmart(
                database = db,
                dao = dao,
                context = context,
                jsonString = jsonString,
                actionsBySourceProfileId = actionsBySourceProfileId
            )
            if (res.success && res.firstProfileId != null && res.firstProfileId > 0) {
                setActiveProfileId(res.firstProfileId)
            }
            onResult(res.success, res.message, res.firstProfileId)
        }
    }

    fun importBackupJson(jsonString: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val db = database
            if (db == null) {
                onResult(false, "Base de données indisponible.")
                return@launch
            }
            val inspection = com.example.data.BackupSnapshotCodec.inspectBackup(dao, jsonString)
            if (!inspection.isValid) {
                onResult(false, inspection.errorMessage ?: "Fichier de sauvegarde invalide.")
                return@launch
            }
            val defaultActions = inspection.profiles.associate { it.sourceProfileId to it.defaultAction }
            val res = com.example.data.BackupSnapshotCodec.importProfilesSmart(
                database = db,
                dao = dao,
                context = context,
                jsonString = jsonString,
                actionsBySourceProfileId = defaultActions
            )
            if (res.success && res.firstProfileId != null && res.firstProfileId > 0) {
                setActiveProfileId(res.firstProfileId)
            }
            onResult(res.success, res.message)
        }
    }
}

const val BACKUP_MIME_TYPE = "application/vnd.monbudget.backup"
const val BACKUP_FILE_EXTENSION = ".monbudget"

/**
 * Construit un nom de fichier de sauvegarde lisible incluant le nom du profil
 * ainsi que la date et l'heure (ex: MonBudget_Sauvegarde_Pierre_2026-12-14_14h35.monbudget).
 */
fun buildBackupFileName(
    profileName: String?,
    isParametersOnly: Boolean = false,
    includeExtension: Boolean = true
): String {
    val normalizedName = profileName
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.let { raw ->
            Normalizer.normalize(raw, Normalizer.Form.NFD)
                .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
                .replace(Regex("[^A-Za-z0-9]+"), "_")
                .trim('_')
        }
        ?.takeIf { it.isNotEmpty() }
        ?: "Profil"

    val timestamp = SimpleDateFormat("yyyy-MM-dd_HH'h'mm", Locale.FRANCE).format(Date())
    val prefix = if (isParametersOnly) "MonBudget_Parametres" else "MonBudget_Sauvegarde"
    val baseName = "${prefix}_${normalizedName}_${timestamp}"
    return if (includeExtension) "$baseName$BACKUP_FILE_EXTENSION" else baseName
}

/**
 * Écrit une sauvegarde temporaire dans cache/backups/ et renvoie son Uri FileProvider
 * afin que le partage (Google Drive, e-mail, etc.) conserve le nom de fichier complet.
 */
fun createShareableBackupUri(context: Context, fileName: String, content: String): Uri? {
    return runCatching {
        val dir = File(context.cacheDir, "backups").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, fileName)
        file.writeText(content, Charsets.UTF_8)
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }.getOrNull()
}

