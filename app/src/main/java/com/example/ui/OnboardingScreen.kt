package com.example.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Account
import com.example.data.isDebitCategory
import com.example.data.GeminiDocumentParser
import com.example.data.ParsedStatementResult
import com.example.data.ProjectGoal
import com.example.data.StatementVerification
import com.example.data.UserProfile
import com.example.data.alignTransactionsToMonth
import com.example.data.extractDistinctMonthsFromTransactions
import com.example.data.formatAmount
import com.example.data.getTranches
import com.example.data.verify
import com.example.ui.theme.ThemePreferences
import kotlinx.coroutines.launch
import java.util.Calendar

enum class OnboardingStep {
    WELCOME,
    MODULES,
    ACCOUNTS,
    GOALS,
    CUSHION,
    MARGIN,
    IMPORT_CSV,
    CATEGORIZE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    profileViewModel: ProfileViewModel,
    dashboardViewModel: DashboardViewModel,
    validationViewModel: ValidationViewModel,
    driveBackupViewModel: GoogleDriveBackupViewModel? = null,
    onCancel: () -> Unit = {},
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val driveState by driveBackupViewModel?.uiState?.collectAsState() ?: remember { mutableStateOf(DriveBackupUiState()) }
    var showDriveRestoreDialog by remember { mutableStateOf(false) }

    LaunchedEffect(driveState.openRestoreDialogAfterConnect) {
        if (driveState.openRestoreDialogAfterConnect) {
            driveBackupViewModel?.consumeOpenRestoreDialogRequest()
            showDriveRestoreDialog = true
        }
    }
    val profiles by profileViewModel.profiles.collectAsState()
    val goals by dashboardViewModel.goals.collectAsState()
    val accounts by dashboardViewModel.accounts.collectAsState()
    val categories by dashboardViewModel.categories.collectAsState()
    val transactions by validationViewModel.allTransactions.collectAsState()
    val monthlyLivingExpenses = remember(categories) {
        categories.filter { it.isDebitCategory() }.sumOf { it.estimatedBudget }
    }
    
    val profile = profiles.firstOrNull { !it.isSetupComplete }

    LaunchedEffect(profile?.id) {
        profile?.id?.let { pid ->
            profileViewModel.setActiveProfileId(pid)
            dashboardViewModel.setActiveProfileId(pid)
            validationViewModel.setActiveProfileId(pid)
        }
    }

    // Step state preserved without resetting when draft profile is saved
    var currentStep by rememberSaveable { 
        mutableStateOf(OnboardingStep.WELCOME)
    }
    var draftEnableSavings by rememberSaveable { mutableStateOf(true) }
    var draftEnableGoals by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(profile?.id, profile?.enableSavings, profile?.enableGoals) {
        if (profile != null) {
            draftEnableSavings = profile.enableSavings
            draftEnableGoals = profile.isGoalsEnabled
        }
    }

    val effectiveEnableSavings = profile?.enableSavings ?: draftEnableSavings
    val effectiveEnableGoals = effectiveEnableSavings && (profile?.enableGoals ?: draftEnableGoals)
    fun previousStepBeforeImport(): OnboardingStep = when {
        effectiveEnableGoals -> OnboardingStep.MARGIN
        effectiveEnableSavings -> OnboardingStep.ACCOUNTS
        else -> OnboardingStep.MODULES
    }

    val hasCompletedProfiles = remember(profiles) { profiles.any { it.isSetupComplete } }

    val handleCancel: () -> Unit = {
        profile?.let { draft ->
            if (hasCompletedProfiles) {
                profileViewModel.deleteProfile(draft.id)
            }
        }
        val existingCompleted = profiles.firstOrNull { it.isSetupComplete && it.id != profile?.id }
        if (existingCompleted != null) {
            profileViewModel.setActiveProfileId(existingCompleted.id)
            dashboardViewModel.setActiveProfileId(existingCompleted.id)
            validationViewModel.setActiveProfileId(existingCompleted.id)
        }
        onCancel()
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Configuration du profil", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                navigationIcon = {
                    if (currentStep != OnboardingStep.WELCOME) {
                        IconButton(onClick = {
                            currentStep = when (currentStep) {
                                OnboardingStep.MODULES -> OnboardingStep.WELCOME
                                OnboardingStep.ACCOUNTS -> OnboardingStep.MODULES
                                OnboardingStep.GOALS -> OnboardingStep.ACCOUNTS
                                OnboardingStep.CUSHION -> OnboardingStep.GOALS
                                OnboardingStep.MARGIN -> OnboardingStep.CUSHION
                                OnboardingStep.IMPORT_CSV -> previousStepBeforeImport()
                                OnboardingStep.CATEGORIZE -> OnboardingStep.IMPORT_CSV
                                else -> OnboardingStep.WELCOME
                            }
                        }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Écran précédent")
                        }
                    }
                },
                actions = {
                    if (hasCompletedProfiles) {
                        IconButton(onClick = handleCancel) {
                            Icon(Icons.Default.Close, contentDescription = "Annuler la création")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            AnimatedContent(targetState = currentStep, label = "OnboardingStep") { step ->
                when (step) {
                    OnboardingStep.WELCOME -> {
                        var showLocalImportDialog by remember { mutableStateOf(false) }

                        if (showLocalImportDialog) {
                            SmartImportBackupDialog(
                                onInspect = { jsonStr, onResult ->
                                    profileViewModel.inspectBackupJson(jsonStr, onResult)
                                },
                                onConfirmImport = { jsonStr, actionsMap, onResult ->
                                    profileViewModel.importBackupSmart(jsonStr, actionsMap, onResult)
                                },
                                onImportSuccess = { firstPid ->
                                    profile?.let { draft ->
                                        if (!draft.isSetupComplete && draft.id != firstPid) {
                                            profileViewModel.deleteProfile(draft.id)
                                        }
                                    }
                                    if (firstPid != null && firstPid > 0) {
                                        profileViewModel.setActiveProfileId(firstPid)
                                        dashboardViewModel.setActiveProfileId(firstPid)
                                        validationViewModel.setActiveProfileId(firstPid)
                                    }
                                    showLocalImportDialog = false
                                    onFinish()
                                },
                                onDismiss = { showLocalImportDialog = false }
                            )
                        }

                        if (showDriveRestoreDialog && driveBackupViewModel != null) {
                            DriveRestoreDialog(
                                state = driveState,
                                requireOverwriteConfirmation = hasCompletedProfiles,
                                onRefresh = { driveBackupViewModel.refreshBackups() },
                                onRestoreEntry = { entry ->
                                    driveBackupViewModel.restoreBackup(entry) { success, msg, firstPid ->
                                        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                                        if (success) {
                                            if (firstPid != null && firstPid > 0) {
                                                profileViewModel.setActiveProfileId(firstPid)
                                                dashboardViewModel.setActiveProfileId(firstPid)
                                                validationViewModel.setActiveProfileId(firstPid)
                                            }
                                            showDriveRestoreDialog = false
                                            onFinish()
                                        }
                                    }
                                },
                                onDismiss = { showDriveRestoreDialog = false }
                            )
                        }

                        WelcomeStep(
                            existingProfiles = profiles.filter { it.id != profile?.id },
                            initialName = profile?.name ?: "",
                            initialPhotoUri = profile?.photoUri,
                            onNext = { name, photoUri ->
                                if (profile == null) {
                                    profileViewModel.upsertProfile(
                                        UserProfile(
                                            name = name,
                                            photoUri = photoUri,
                                            safetyMargin = 0.10,
                                            isSetupComplete = false,
                                            enableSavings = draftEnableSavings,
                                            enableGoals = draftEnableSavings && draftEnableGoals
                                        )
                                    ) { created ->
                                        profileViewModel.setActiveProfileId(created.id)
                                        dashboardViewModel.setActiveProfileId(created.id)
                                        validationViewModel.setActiveProfileId(created.id)
                                    }
                                } else {
                                    profileViewModel.upsertProfile(
                                        profile.copy(
                                            name = name,
                                            photoUri = photoUri
                                        )
                                    )
                                }
                                currentStep = OnboardingStep.MODULES
                            },
                            onLoadBackup = { showLocalImportDialog = true },
                            onRestoreFromDrive = if (driveBackupViewModel != null) {
                                {
                                    if (driveState.isConnected && driveState.backups.isNotEmpty()) {
                                        showDriveRestoreDialog = true
                                    } else {
                                        driveBackupViewModel.connectForRestore()
                                    }
                                }
                            } else null,
                            driveBackupLoading = driveState.isLoadingList || driveState.isRestoring,
                            driveStatusError = driveState.errorMessage,
                            onCreateDemoProfile = { type ->
                                profileViewModel.createDemoProfile(type, context) { created ->
                                    profileViewModel.setActiveProfileId(created.id)
                                    dashboardViewModel.setActiveProfileId(created.id)
                                    validationViewModel.setActiveProfileId(created.id)
                                    onFinish()
                                }
                            },
                            onCancel = if (hasCompletedProfiles) handleCancel else null,
                            showThemePicker = !hasCompletedProfiles
                        )
                    }
                    OnboardingStep.MODULES -> {
                        ModulesStep(
                            initialEnableSavings = effectiveEnableSavings,
                            initialEnableGoals = effectiveEnableGoals,
                            onNext = { enableSavings, enableGoals ->
                                val resolvedGoals = enableSavings && enableGoals
                                draftEnableSavings = enableSavings
                                draftEnableGoals = resolvedGoals
                                profile?.let { draft ->
                                    profileViewModel.upsertProfile(
                                        draft.copy(
                                            enableSavings = enableSavings,
                                            enableGoals = resolvedGoals
                                        )
                                    )
                                }
                                currentStep = if (enableSavings) OnboardingStep.ACCOUNTS else OnboardingStep.IMPORT_CSV
                            },
                            onBack = { currentStep = OnboardingStep.WELCOME }
                        )
                    }
                    OnboardingStep.ACCOUNTS -> {
                        AccountsStep(
                            accounts = accounts,
                            onAddAccount = { dashboardViewModel.upsertAccount(it) },
                            onDeleteAccount = { dashboardViewModel.deleteAccount(it) },
                            onNext = {
                                currentStep = if (effectiveEnableGoals) OnboardingStep.GOALS else OnboardingStep.IMPORT_CSV
                            },
                            onBack = { currentStep = OnboardingStep.MODULES }
                        )
                    }
                    OnboardingStep.GOALS -> {
                        GoalsStep(
                            goals = goals.filter { !isSecurityCushionGoal(it) },
                            monthlyLivingExpenses = monthlyLivingExpenses,
                            onAddGoal = { dashboardViewModel.upsertProjectGoal(it) },
                            onDeleteGoal = { dashboardViewModel.deleteProjectGoal(it) },
                            onNext = { currentStep = OnboardingStep.CUSHION },
                            onBack = { currentStep = OnboardingStep.ACCOUNTS }
                        )
                    }
                    OnboardingStep.CUSHION -> {
                        CushionStep(
                            monthlyLivingExpenses = monthlyLivingExpenses,
                            onNext = { cushionAmount ->
                                val pid = profile?.id ?: (profileViewModel.activeProfileId.value ?: 0)
                                val existingCushion = goals.firstOrNull { isSecurityCushionGoal(it) }
                                val cushionGoal = if (existingCushion != null) {
                                    existingCushion.copy(profileId = pid, targetAmount = cushionAmount)
                                } else {
                                    ProjectGoal(
                                        profileId = pid,
                                        name = "Épargne de précaution",
                                        targetAmount = cushionAmount,
                                        emoji = "🛡️",
                                        targetDate = null,
                                        currentAmount = 0.0
                                    )
                                }
                                dashboardViewModel.upsertProjectGoal(cushionGoal)
                                profileViewModel.cleanupDuplicateCushionGoals(pid)
                                currentStep = OnboardingStep.MARGIN
                            },
                            onBack = { currentStep = OnboardingStep.GOALS }
                        )
                    }
                    OnboardingStep.MARGIN -> {
                        MarginStep(
                            currentMargin = profile?.safetyMargin ?: 0.10,
                            onNext = { margin ->
                                profile?.let {
                                    profileViewModel.upsertProfile(it.copy(safetyMargin = margin))
                                }
                                currentStep = OnboardingStep.IMPORT_CSV
                            },
                            onBack = { currentStep = OnboardingStep.CUSHION }
                        )
                    }
                    OnboardingStep.IMPORT_CSV -> {
                        var pendingTargetMonth by remember { mutableStateOf("") }
                        var isLoadingDocument by remember { mutableStateOf(false) }
                        var parsingJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
                        var selectedImportMonth by remember { mutableStateOf("") }
                        var showMonthPickerForImport by remember { mutableStateOf(false) }

                        var mismatchVerification by remember { mutableStateOf<StatementVerification?>(null) }
                        var pendingParsedResult by remember { mutableStateOf<ParsedStatementResult?>(null) }
                        var pendingDetectedMonths by remember { mutableStateOf<List<String>>(emptyList()) }
                        var showMonthMismatchDialog by remember { mutableStateOf(false) }
                        var showDocumentViewer by remember { mutableStateOf(false) }
                        var lastImportResult by remember { mutableStateOf<ParsedStatementResult?>(null) }
                        var showImportInfoDialog by remember { mutableStateOf(false) }
                        var loadingStatusMessage by remember { mutableStateOf("Recherche des modèles disponibles...") }
                        var loadingAttempts by remember { mutableStateOf<List<com.example.data.ModelAttemptEntry>>(emptyList()) }

                        if (isLoadingDocument) {
                            AnalysisLoadingDialog(
                                statusMessage = loadingStatusMessage,
                                attempts = loadingAttempts,
                                onCancel = {
                                    parsingJob?.cancel()
                                    parsingJob = null
                                    isLoadingDocument = false
                                }
                            )
                        }

                        val documentLauncher = rememberLauncherForActivityResult(contract = ActivityResultContracts.GetContent()) { uri: Uri? ->
                            uri?.let {
                                isLoadingDocument = true
                                loadingStatusMessage = "Recherche des modèles disponibles..."
                                loadingAttempts = emptyList()
                                parsingJob?.cancel()
                                parsingJob = scope.launch {
                                    try {
                                        val pid = profile?.id ?: 0
                                        val result = kotlinx.coroutines.withTimeoutOrNull(930_000L) {
                                            GeminiDocumentParser.parseDocument(
                                                context = context,
                                                uri = it,
                                                targetMonth = pendingTargetMonth,
                                                profileId = pid,
                                                onStatusUpdate = { status -> loadingStatusMessage = status },
                                                onAttemptsUpdate = { attempts -> loadingAttempts = attempts }
                                            )
                                        }
                                        isLoadingDocument = false

                                        if (result == null) {
                                            val attemptsSummary = if (loadingAttempts.isNotEmpty()) {
                                                "\n\nTentatives :\n" + loadingAttempts.joinToString("\n") { entry ->
                                                    val dur = entry.durationSeconds?.let { s ->
                                                        if (s >= 60) " (${s / 60}m ${"%02d".format(s % 60)}s)" else " (${s}s)"
                                                    } ?: ""
                                                    "• ${entry.displayName} : ${entry.detail ?: "Interrompu"}$dur"
                                                }
                                            } else ""
                                            lastImportResult = ParsedStatementResult(
                                                transactions = emptyList(),
                                                errorMessage = "Délai d'attente dépassé (abandon)",
                                                errorDetails = "Aucun modèle n'a répondu dans le temps imparti.$attemptsSummary",
                                                attemptLog = loadingAttempts
                                            )
                                            showImportInfoDialog = true
                                        } else {
                                            lastImportResult = result
                                            pendingParsedResult = result
                                            val detectedMonths = extractDistinctMonthsFromTransactions(result.transactions)
                                            pendingDetectedMonths = detectedMonths

                                            val inferredMonth = result.detectedStatementMonth
                                                ?: detectedMonths.firstOrNull()
                                                ?: {
                                                    val cal = Calendar.getInstance()
                                                    "%04d-%02d".format(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
                                                }()

                                            selectedImportMonth = inferredMonth
                                            pendingTargetMonth = inferredMonth

                                            // Display the dialog for the user to review
                                            showImportInfoDialog = true
                                        }
                                    } catch (e: kotlinx.coroutines.CancellationException) {
                                        isLoadingDocument = false
                                    } catch (e: Exception) {
                                        isLoadingDocument = false
                                        lastImportResult = ParsedStatementResult(
                                            transactions = emptyList(),
                                            errorMessage = "Erreur lors de la lecture",
                                            errorDetails = e.message
                                        )
                                        showImportInfoDialog = true
                                    } finally {
                                        isLoadingDocument = false
                                        parsingJob = null
                                    }
                                }
                            }
                        }

                        if (showMonthPickerForImport) {
                            val currentParts = selectedImportMonth.split("-")
                            val cal = Calendar.getInstance()
                            var tempYear by remember(selectedImportMonth) {
                                mutableStateOf(currentParts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR))
                            }
                            var tempMonth by remember(selectedImportMonth) {
                                mutableStateOf(currentParts.getOrNull(1)?.toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1))
                            }

                            AlertDialog(
                                onDismissRequest = { showMonthPickerForImport = false },
                                icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                title = { Text("Modifier le mois du relevé", fontWeight = FontWeight.Bold) },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Text(
                                            "Choisissez le mois et l'année auxquels ce relevé bancaire doit être rattaché :",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        MonthYearPicker(
                                            selectedMonth = tempMonth,
                                            selectedYear = tempYear,
                                            onMonthSelected = { tempMonth = it },
                                            onYearSelected = { tempYear = it }
                                        )
                                    }
                                },
                                confirmButton = {
                                    Button(onClick = {
                                        selectedImportMonth = "%04d-%02d".format(tempYear, tempMonth)
                                        pendingTargetMonth = selectedImportMonth
                                        showMonthPickerForImport = false
                                    }) {
                                        Text("Appliquer ce mois")
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showMonthPickerForImport = false }) {
                                        Text("Annuler")
                                    }
                                }
                            )
                        }

                        if (showMonthMismatchDialog && pendingParsedResult != null) {
                            StatementMonthMismatchDialog(
                                detectedMonths = pendingDetectedMonths,
                                expectedMonth = selectedImportMonth,
                                onViewDocument = {
                                    showDocumentViewer = true
                                },
                                onForceImport = {
                                    showMonthMismatchDialog = false
                                    val res = pendingParsedResult!!
                                    val alignedTxs = alignTransactionsToMonth(res.transactions, selectedImportMonth)
                                    val updatedRes = res.copy(transactions = alignedTxs, detectedStatementMonth = selectedImportMonth)
                                    val verification = updatedRes.verify()
                                    if (verification.hasMismatch) {
                                        mismatchVerification = verification
                                        pendingParsedResult = updatedRes
                                    } else {
                                        validationViewModel.importParsedTransactions(alignedTxs, selectedImportMonth)
                                        if (updatedRes.endBalance != null) {
                                            validationViewModel.saveCheckingBalance(selectedImportMonth, updatedRes.startBalance, updatedRes.endBalance, null)
                                        }
                                        pendingParsedResult = null
                                        currentStep = OnboardingStep.CATEGORIZE
                                    }
                                },
                                onAbandon = {
                                    showMonthMismatchDialog = false
                                    pendingParsedResult = null
                                    pendingDetectedMonths = emptyList()
                                }
                            )
                        }

                        if (mismatchVerification != null && pendingParsedResult != null) {
                            StatementMismatchDialog(
                                verification = mismatchVerification!!,
                                parsedResult = pendingParsedResult,
                                onApplyCorrection = { updatedParsedResult ->
                                    val aligned = alignTransactionsToMonth(updatedParsedResult.transactions, selectedImportMonth)
                                    val alignedRes = updatedParsedResult.copy(transactions = aligned, detectedStatementMonth = selectedImportMonth)
                                    pendingParsedResult = alignedRes
                                    val newVerif = alignedRes.verify()
                                    mismatchVerification = if (newVerif.hasMismatch) newVerif else null
                                },
                                onSuccessContinue = { finalParsedResult ->
                                    val alignedTxs = alignTransactionsToMonth(finalParsedResult.transactions, selectedImportMonth)
                                    validationViewModel.importParsedTransactions(alignedTxs, selectedImportMonth)
                                    if (finalParsedResult.endBalance != null) {
                                        validationViewModel.saveCheckingBalance(selectedImportMonth, finalParsedResult.startBalance, finalParsedResult.endBalance, null)
                                    }
                                    mismatchVerification = null
                                    pendingParsedResult = null
                                    currentStep = OnboardingStep.CATEGORIZE
                                },
                                onViewDocument = { showDocumentViewer = true },
                                onPickNewDocument = {
                                    mismatchVerification = null
                                    pendingParsedResult = null
                                    documentLauncher.launch("*/*")
                                },
                                onBypassAndForceContinue = {
                                    val res = pendingParsedResult!!
                                    val alignedTxs = alignTransactionsToMonth(res.transactions, selectedImportMonth)
                                    validationViewModel.importParsedTransactions(alignedTxs, selectedImportMonth)
                                    if (res.endBalance != null) {
                                        validationViewModel.saveCheckingBalance(selectedImportMonth, res.startBalance, res.endBalance, null)
                                    }
                                    mismatchVerification = null
                                    pendingParsedResult = null
                                    currentStep = OnboardingStep.CATEGORIZE
                                }
                            )
                        }

                        if (showDocumentViewer && pendingParsedResult != null) {
                            DocumentContentViewerDialog(
                                content = pendingParsedResult!!.documentRawContent,
                                parsedResult = pendingParsedResult,
                                onUpdateTransactions = { updatedList ->
                                    val aligned = alignTransactionsToMonth(updatedList, selectedImportMonth)
                                    val updated = pendingParsedResult!!.copy(transactions = aligned)
                                    pendingParsedResult = updated
                                    val newVerif = updated.verify()
                                    mismatchVerification = if (newVerif.hasMismatch) newVerif else null
                                },
                                onDismiss = { showDocumentViewer = false }
                            )
                        }

                        if (showImportInfoDialog && lastImportResult != null) {
                            val res = lastImportResult!!
                            val totalDebits = res.transactions.filter { it.isDebit }.sumOf { it.amount }
                            val totalCredits = res.transactions.filter { !it.isDebit }.sumOf { it.amount }
                            AlertDialog(
                                onDismissRequest = { showImportInfoDialog = false },
                                icon = {
                                    Icon(
                                        imageVector = if (res.transactions.isNotEmpty()) Icons.Default.CheckCircle else Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = if (res.transactions.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                    )
                                },
                                title = {
                                    Text(
                                        if (res.transactions.isNotEmpty()) "Relevé bancaire analysé"
                                        else "Résultat d'analyse du fichier"
                                    )
                                },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        if (res.transactions.isNotEmpty()) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                                            Text("Mois du relevé détecté :", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                                        }
                                                        TextButton(
                                                            onClick = { showMonthPickerForImport = true },
                                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                                        ) {
                                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text("Modifier", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                    Text(
                                                        text = formatMonthLabel(selectedImportMonth),
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                }
                                            }

                                            Text(
                                                text = "✅ ${res.transactions.size} opération(s) analysée(s)",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium
                                            )
                                        } else {
                                            Text(
                                                text = "⚠️ Aucune opération n'a été extraite du fichier.",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.error,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                if (res.transactions.isNotEmpty()) {
                                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                                        Text("Somme des débits :", style = MaterialTheme.typography.bodyMedium)
                                                        Text(formatAmount(totalDebits), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                                    }
                                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                                        Text("Somme des crédits :", style = MaterialTheme.typography.bodyMedium)
                                                        Text(formatAmount(totalCredits), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                                    }
                                                    if (res.startBalance != null || res.endBalance != null) {
                                                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                                        if (res.startBalance != null) {
                                                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                                                Text("Solde initial relevé :", style = MaterialTheme.typography.bodySmall)
                                                                Text(formatAmount(res.startBalance!!), fontWeight = FontWeight.SemiBold)
                                                            }
                                                        }
                                                        if (res.endBalance != null) {
                                                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                                                Text("Solde final relevé :", style = MaterialTheme.typography.bodySmall)
                                                                Text(formatAmount(res.endBalance!!), fontWeight = FontWeight.SemiBold)
                                                            }
                                                        }
                                                    }
                                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                                }
                                                if (res.usedModel != null) {
                                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                                        Text("Modèle IA :", style = MaterialTheme.typography.bodyMedium)
                                                        Text(res.usedModel!!, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                                    }
                                                } else {
                                                    Surface(
                                                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                            Text(
                                                                text = "❌ ${res.errorMessage ?: "Erreur d'analyse IA"}",
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                fontWeight = FontWeight.Bold,
                                                                color = MaterialTheme.colorScheme.error
                                                            )
                                                            if (!res.errorDetails.isNullOrBlank()) {
                                                                Text(
                                                                    text = res.errorDetails!!,
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = MaterialTheme.colorScheme.onErrorContainer
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        if (!res.documentRawContent.isNullOrBlank()) {
                                            OutlinedButton(
                                                onClick = { showDocumentViewer = true },
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Aperçu du document analysé", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                },
                                confirmButton = {
                                    Button(onClick = {
                                        showImportInfoDialog = false
                                        val currentRes = lastImportResult
                                        if (currentRes != null && currentRes.transactions.isNotEmpty()) {
                                            val alignedTxs = alignTransactionsToMonth(currentRes.transactions, selectedImportMonth)
                                            val updatedRes = currentRes.copy(transactions = alignedTxs, detectedStatementMonth = selectedImportMonth)
                                            val verification = updatedRes.verify()

                                            if (verification.hasMismatch) {
                                                pendingParsedResult = updatedRes
                                                mismatchVerification = verification
                                            } else {
                                                validationViewModel.importParsedTransactions(alignedTxs, selectedImportMonth)
                                                if (updatedRes.endBalance != null) {
                                                    validationViewModel.saveCheckingBalance(selectedImportMonth, updatedRes.startBalance, updatedRes.endBalance, null)
                                                }
                                                pendingParsedResult = null
                                                currentStep = OnboardingStep.CATEGORIZE
                                            }
                                        }
                                    }) {
                                        Text(if (res.transactions.isNotEmpty()) "Confirmer pour ${formatMonthLabel(selectedImportMonth)}" else "Fermer")
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = {
                                        showImportInfoDialog = false
                                        pendingParsedResult = null
                                    }) {
                                        Text("Annuler")
                                    }
                                }
                            )
                        }
                        
                        ImportCsvStep(
                            isLoading = isLoadingDocument,
                            hasLastImport = lastImportResult != null,
                            onShowLastImport = { showImportInfoDialog = true },
                            onCancelLoading = {
                                parsingJob?.cancel()
                                parsingJob = null
                                isLoadingDocument = false
                            },
                            onImportClick = {
                                pendingTargetMonth = ""
                                documentLauncher.launch("*/*")
                            },
                            onSkip = {
                                profile?.let {
                                    profileViewModel.upsertProfile(it.copy(isSetupComplete = true))
                                }
                                onFinish()
                            },
                            onBack = { currentStep = previousStepBeforeImport() }
                        )
                    }
                    OnboardingStep.CATEGORIZE -> {
                        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                            Text("Dernière étape : Catégoriser", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("Validez vos premières transactions pour initialiser votre routine.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(16.dp))
                            
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                ValidationScreen(viewModel = validationViewModel)
                            }
                            
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { currentStep = OnboardingStep.IMPORT_CSV },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Précédent")
                                }
                                Button(
                                    onClick = {
                                        profile?.let {
                                            profileViewModel.upsertProfile(it.copy(isSetupComplete = true))
                                        }
                                        onFinish()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Terminer")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StepHeader(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(60.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                icon()
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
    }
}

@Composable
fun CushionStep(
    monthlyLivingExpenses: Double = 0.0,
    onNext: (Double) -> Unit,
    onBack: () -> Unit
) {
    var amountStr by remember { mutableStateOf("1500") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        StepHeader(
            icon = { Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary) },
            title = "Épargne de précaution",
            subtitle = "Une réserve d'épargne intouchable pour faire face aux imprévus (panne, urgence, baisse de revenus)."
        )
        Spacer(modifier = Modifier.height(16.dp))
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    "💡 Conseil : Visez l'équivalent de deux mois de charges fixes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
        CushionTierQuickPicker(
            monthlyLivingExpenses = monthlyLivingExpenses,
            currentAmount = amountStr.replace(',', '.').toDoubleOrNull(),
            onSelectAmount = { amountStr = it.toLong().toString() }
        )
        if (monthlyLivingExpenses > 0.0) {
            Spacer(modifier = Modifier.height(12.dp))
        }
        OutlinedTextField(
            value = amountStr,
            onValueChange = { amountStr = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
            label = { Text("Montant cible (€)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            suffix = { Text("€", fontWeight = FontWeight.Bold) },
            shape = RoundedCornerShape(12.dp)
        )
        Spacer(modifier = Modifier.height(24.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Précédent")
            }
            Button(
                onClick = {
                    val amt = amountStr.replace(',', '.').toDoubleOrNull() ?: 1500.0
                    onNext(amt)
                },
                modifier = Modifier.weight(1f),
                enabled = amountStr.replace(',', '.').toDoubleOrNull() != null,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Continuer")
            }
        }
    }
}

@Composable
fun WelcomeStep(
    existingProfiles: List<UserProfile>,
    initialName: String = "",
    initialPhotoUri: String? = null,
    onNext: (String, String?) -> Unit,
    onLoadBackup: (() -> Unit)? = null,
    onRestoreFromDrive: (() -> Unit)? = null,
    driveBackupLoading: Boolean = false,
    driveStatusError: String? = null,
    onCreateDemoProfile: ((DemoProfileType) -> Unit)? = null,
    onCancel: (() -> Unit)? = null,
    showThemePicker: Boolean = false
) {
    val context = LocalContext.current
    val selectedTheme by ThemePreferences.selectedTheme.collectAsState()
    var name by remember(initialName) { mutableStateOf(initialName) }
    var photoUri by remember(initialPhotoUri) { mutableStateOf(initialPhotoUri) }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var isSubmitted by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            pendingCropUri = uri
        }
    }

    if (pendingCropUri != null) {
        PhotoCropperDialog(
            imageUri = pendingCropUri!!,
            onDismiss = { pendingCropUri = null },
            onCropConfirmed = { croppedUriString ->
                photoUri = croppedUriString
                pendingCropUri = null
            }
        )
    }

    val isNameDuplicate = remember(name, existingProfiles) {
        val trimmed = name.trim()
        trimmed.isNotEmpty() && existingProfiles.any { it.name.trim().equals(trimmed, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Photo Avatar Picker
        Box(
            modifier = Modifier
                .size(110.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .clickable {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            if (photoUri != null) {
                AsyncImage(
                    model = photoUri,
                    contentDescription = "Photo de profil",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Default.AddAPhoto,
                        contentDescription = "Ajouter une photo",
                        modifier = Modifier.size(36.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        TextButton(
            onClick = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        ) {
            Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (photoUri == null) "Ajouter & recadrer une photo" else "Changer / recadrer la photo")
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text("Bienvenue !", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text("Créons votre profil.", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(24.dp))
        
        OutlinedTextField(
            value = name,
            onValueChange = { input ->
                val formatted = if (input.isNotEmpty() && input.length == 1) {
                    input.substring(0, 1).uppercase()
                } else {
                    input
                }
                name = formatted
            },
            label = { Text("Nom du profil") },
            isError = isNameDuplicate,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words
            ),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )

        if (isNameDuplicate) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Un profil nommé \"${name.trim()}\" existe déjà. Veuillez choisir un autre nom.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        if (showThemePicker) {
            Spacer(modifier = Modifier.height(20.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Thème",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ThemeColorPickerRow(
                    selectedTheme = selectedTheme,
                    onSelectTheme = { ThemePreferences.setTheme(context, it) }
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (onCancel != null) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Annuler")
                }
            }
            Button(
                onClick = {
                    if (name.isNotBlank() && !isNameDuplicate && !isSubmitted) {
                        isSubmitted = true
                        onNext(name.trim(), photoUri)
                    }
                },
                modifier = Modifier.weight(1f),
                enabled = name.isNotBlank() && !isNameDuplicate && !isSubmitted,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Suivant")
            }
        }

        if (onLoadBackup != null || onRestoreFromDrive != null) {
            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f))
                Text(
                    "OU",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                HorizontalDivider(modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (onRestoreFromDrive != null) {
                FilledTonalButton(
                    onClick = onRestoreFromDrive,
                    enabled = !driveBackupLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_restore_drive_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (driveBackupLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Restaurer depuis Google Drive", fontWeight = FontWeight.SemiBold)
                }

                if (!driveStatusError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = driveStatusError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
            }

            if (onLoadBackup != null) {
                OutlinedButton(
                    onClick = onLoadBackup,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_restore_local_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Restaurer depuis un fichier local", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (onCreateDemoProfile != null) {
            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            "Ou tester l'app avec un profil pré-rempli :",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    DemoProfileType.values().forEach { type ->
                        OutlinedButton(
                            onClick = { onCreateDemoProfile(type) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(type.emoji, fontSize = 22.sp)
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            type.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                type.tag,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        type.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        lineHeight = 14.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ModulesStep(
    initialEnableSavings: Boolean,
    initialEnableGoals: Boolean,
    onNext: (enableSavings: Boolean, enableGoals: Boolean) -> Unit,
    onBack: () -> Unit
) {
    var enableSavings by remember(initialEnableSavings) { mutableStateOf(initialEnableSavings) }
    var enableGoals by remember(initialEnableGoals, initialEnableSavings) {
        mutableStateOf(initialEnableSavings && initialEnableGoals)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            StepHeader(
                icon = {
                    Icon(
                        Icons.Default.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(30.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                title = "Personnalisez votre suivi",
                subtitle = "Vos budgets et routines mensuelles sont toujours actifs. Choisissez les options utiles pour vous."
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Option 1: Comptes épargne
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        val next = !enableSavings
                        enableSavings = next
                        if (!next) enableGoals = false
                    },
                shape = RoundedCornerShape(16.dp),
                color = if (enableSavings) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (enableSavings) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    }
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (enableSavings) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.AccountBalance,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = if (enableSavings) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Comptes épargne",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Suivez vos livrets et placements, et actualisez leurs soldes à chaque routine.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Switch(
                        checked = enableSavings,
                        onCheckedChange = { checked ->
                            enableSavings = checked
                            if (!checked) enableGoals = false
                        },
                        modifier = Modifier.testTag("onboarding_toggle_savings")
                    )
                }
            }

            // Option 2: Projets & précaution (dépend de l'épargne)
            val goalsActive = enableSavings && enableGoals
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = enableSavings) {
                        enableGoals = !enableGoals
                    },
                shape = RoundedCornerShape(16.dp),
                color = if (goalsActive) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (enableSavings) 1f else 0.6f)
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (goalsActive) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (enableSavings) 0.6f else 0.35f)
                    }
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (goalsActive) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enableSavings) 1f else 0.6f)
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.RocketLaunch,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = if (goalsActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enableSavings) 1f else 0.5f)
                                }
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Projets & précaution",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (enableSavings) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            }
                        )
                        Text(
                            text = if (enableSavings) {
                                "Planifiez vos projets futurs et estimez l'épargne à mettre de côté."
                            } else {
                                "Nécessite d'activer les comptes épargne."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enableSavings) 1f else 0.6f)
                        )
                    }

                    Switch(
                        checked = goalsActive,
                        enabled = enableSavings,
                        onCheckedChange = { checked ->
                            enableGoals = checked
                        },
                        modifier = Modifier.testTag("onboarding_toggle_goals")
                    )
                }
            }

            Text(
                text = "Modifiable à tout moment dans votre profil.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Précédent")
            }
            Button(
                onClick = { onNext(enableSavings, enableSavings && enableGoals) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("onboarding_modules_continue"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Continuer")
            }
        }
    }
}

@Composable
fun GoalsStep(
    goals: List<ProjectGoal>,
    monthlyLivingExpenses: Double = 0.0,
    onAddGoal: (ProjectGoal) -> Unit,
    onDeleteGoal: (Int) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    var selectedGoalForEdit by remember { mutableStateOf<ProjectGoal?>(null) }

    val presetSuggestions = listOf(
        Pair("🏡 Achat Immo", "🏠"),
        Pair("✈️ Voyage", "✈️"),
        Pair("🚗 Véhicule", "🚗"),
        Pair("💍 Événement", "💍"),
        Pair("🎓 Formation", "🎓"),
        Pair("👶 Bébé", "👶")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StepHeader(
            icon = { Icon(Icons.Default.RocketLaunch, contentDescription = null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary) },
            title = "Projets & Dépenses à venir",
            subtitle = "Prévoyez vos grands projets et vos dépenses récurrentes non-mensuelles (ex: révision voiture, chauffage, charges de copropriété, cadeaux)."
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Preset Pills horizontally scrollable
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Suggestions de projets / dépenses :", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(modifier = Modifier.height(4.dp))
        val presetSuggestions = listOf(
            Pair("🪵 Bois / Chauffage", "🪵"),
            Pair("🚗 Révision Auto", "🚗"),
            Pair("🎁 Cadeaux Noël", "🎁"),
            Pair("🏠 Charges Copro", "🏠"),
            Pair("🧹 Ramonage", "🧹"),
            Pair("✈️ Voyage", "✈️"),
            Pair("🏡 Projet Immo", "🏡")
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            presetSuggestions.forEach { (label, emoji) ->
                SuggestionChip(
                    onClick = {
                        val cleanName = label.replace(Regex("""^[^\w\s]+\s*"""), "").trim()
                        selectedGoalForEdit = ProjectGoal(
                            name = cleanName,
                            targetAmount = 0.0,
                            emoji = emoji,
                            targetDate = null,
                            currentAmount = 0.0
                        )
                    },
                    label = { Text(label, fontSize = 11.sp, maxLines = 1) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(goals) { goal ->
                val isCushion = isSecurityCushionGoal(goal)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Row(
                        modifier = Modifier
                            .padding(14.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${goal.emoji} ${goal.name}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Cible : ${goal.targetAmount} €", style = MaterialTheme.typography.bodySmall)
                                val dateText = formatTargetDate(goal.targetDate)
                                Text("• Échéance : $dateText", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { selectedGoalForEdit = goal }) {
                                Icon(Icons.Default.Edit, contentDescription = "Modifier", tint = MaterialTheme.colorScheme.primary)
                            }
                            if (!isCushion) {
                                IconButton(onClick = { onDeleteGoal(goal.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            onClick = { showDialog = true },
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Ajouter un projet ou une provision")
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                Text("Précédent")
            }
            Button(onClick = onNext, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                Text("Continuer")
            }
        }
    }

    if (showDialog) {
        GoalDialog(
            goalToEdit = null,
            monthlyLivingExpenses = monthlyLivingExpenses,
            onDismiss = { showDialog = false },
            onSave = { updated -> 
                onAddGoal(updated)
                showDialog = false
            }
        )
    }

    selectedGoalForEdit?.let { goal ->
        GoalDialog(
            goalToEdit = goal,
            monthlyLivingExpenses = monthlyLivingExpenses,
            onDismiss = { selectedGoalForEdit = null },
            onSave = { updated ->
                onAddGoal(updated)
                selectedGoalForEdit = null
            }
        )
    }
}

@Composable
fun MarginStep(
    currentMargin: Double,
    onNext: (Double) -> Unit,
    onBack: () -> Unit
) {
    var marginStr by remember { mutableStateOf((currentMargin * 100).toInt().toString()) }
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(16.dp))
        Text("Marge projets", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Définissez un pourcentage supplémentaire à ajouter à vos projets & provisions pour pallier aux imprévus (par défaut 10%).", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(32.dp))
        OutlinedTextField(
            value = marginStr,
            onValueChange = { marginStr = it },
            label = { Text("Marge en %") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        Spacer(modifier = Modifier.height(24.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) {
                Text("Précédent")
            }
            Button(
                onClick = { 
                    val m = (marginStr.toDoubleOrNull() ?: 10.0) / 100.0
                    onNext(m) 
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Continuer")
            }
        }
    }
}

@Composable
fun AccountsStep(
    accounts: List<Account>,
    onAddAccount: (Account) -> Unit,
    onDeleteAccount: (Int) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    var selectedAccountForEdit by remember { mutableStateOf<Account?>(null) }

    val suggestionPills = listOf("Livret A", "LDDS", "LEP", "Assurance-Vie", "PEA")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StepHeader(
            icon = { Icon(Icons.Default.AccountBalance, contentDescription = null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary) },
            title = "Comptes & Livrets d'épargne",
            subtitle = "Faisons l'inventaire de tous vos comptes et placements d'épargne."
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Suggestion pills horizontally scrollable
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Ajout rapide :", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            suggestionPills.forEach { label ->
                SuggestionChip(
                    onClick = {
                        selectedAccountForEdit = Account(name = label, balance = 0.0)
                    },
                    label = { Text("+ $label", fontSize = 11.sp, maxLines = 1) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(accounts) { account ->
                val tranches = account.getTranches()
                val isMultiTranche = tranches.size > 1

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Row(
                        modifier = Modifier
                            .padding(14.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(account.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Solde total : ${account.balance} €", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                if (isMultiTranche) {
                                    Text("• ${tranches.size} tranches", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                } else {
                                    val dispoLabel = formatAvailabilityDate(account.availabilityDate)
                                    val imm = dispoLabel.contains("Immédiate", ignoreCase = true)
                                    Text(
                                        if (imm) "• Dispo immédiate" else "• 🔒 Dispo : $dispoLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (imm) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFFD81B60),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { selectedAccountForEdit = account }) {
                                Icon(Icons.Default.Edit, contentDescription = "Modifier", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { onDeleteAccount(account.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            onClick = { showDialog = true },
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Ajouter un compte")
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                Text("Précédent")
            }
            Button(onClick = onNext, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                Text("Continuer")
            }
        }
    }

    if (showDialog) {
        AccountEditorDialog(
            accountToEdit = null,
            onDismiss = { showDialog = false },
            onSave = { updated -> 
                onAddAccount(updated)
                showDialog = false
            }
        )
    }

    selectedAccountForEdit?.let { acc ->
        AccountEditorDialog(
            accountToEdit = acc,
            onDismiss = { selectedAccountForEdit = null },
            onSave = { updated ->
                onAddAccount(updated)
                selectedAccountForEdit = null
            }
        )
    }
}

@Composable
fun ImportCsvStep(
    isLoading: Boolean = false,
    hasLastImport: Boolean = false,
    onShowLastImport: () -> Unit = {},
    onCancelLoading: () -> Unit = {},
    onImportClick: () -> Unit,
    onSkip: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(16.dp))
        Text("Début du suivi 📊", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Importez votre premier relevé bancaire (fichier CSV, Excel ou PDF). L'IA analysera le document et détectera automatiquement le mois du relevé.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(28.dp))

        if (hasLastImport && !isLoading) {
            OutlinedButton(
                onClick = onShowLastImport,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Consulter le résultat de l'analyse", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(44.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Text("Analyse du document en cours...", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(
                onClick = onCancelLoading,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Annuler l'analyse")
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) {
                    Text("Précédent")
                }
                Button(
                    onClick = onImportClick,
                    modifier = Modifier.weight(1.3f)
                ) {
                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Charger document")
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = onSkip) {
            Text("Passer cette étape")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalDialog(
    goalToEdit: ProjectGoal? = null,
    monthlyLivingExpenses: Double = 0.0,
    onDismiss: () -> Unit,
    onSave: (ProjectGoal) -> Unit
) {
    val isCushion = goalToEdit?.let { isSecurityCushionGoal(it) } ?: false
    var name by remember { mutableStateOf(if (isCushion) "Épargne de précaution" else (goalToEdit?.name ?: "")) }
    var amount by remember { mutableStateOf(goalToEdit?.targetAmount?.let { if (it > 0) String.format("%.0f", it) else "" } ?: "") }
    var emoji by remember { mutableStateOf(if (isCushion) "🛡️" else (goalToEdit?.emoji?.ifBlank { "📌" } ?: "📌")) }

    val cal = Calendar.getInstance()
    var selectedMonth by remember {
        val initialMonth = goalToEdit?.targetDate?.split("-")?.getOrNull(1)?.toIntOrNull()
        mutableStateOf(initialMonth ?: (cal.get(Calendar.MONTH) + 1))
    }
    var selectedYear by remember {
        val initialYear = goalToEdit?.targetDate?.split("-")?.getOrNull(0)?.toIntOrNull()
        mutableStateOf(initialYear ?: cal.get(Calendar.YEAR))
    }

    val emojis = listOf(
        "🛡️", "🏝️", "🚗", "🏠", "🎓", "💍", "✈️", "👶",
        "🚴", "💻", "🏥", "⛵", "⛺", "🎨", "🎸", "💰",
        "🎁", "🚀", "💎", "🌴", "🏗️", "📌", "🎉", "🎮"
    )

    var recurrenceCode by remember { mutableStateOf(goalToEdit?.recurrence ?: "NONE") }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = if (isCushion) DialogProperties(usePlatformDefaultWidth = false) else DialogProperties(),
        modifier = if (isCushion) Modifier.fillMaxWidth(0.92f).widthIn(max = 500.dp) else Modifier,
        title = { Text(if (isCushion) "Épargne de précaution" else if (goalToEdit != null) "Modifier le projet / dépense" else "Nouveau projet / dépense") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (!isCushion) {
                    Text("Icône du projet / dépense", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    
                    // Emoji grid
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        emojis.chunked(6).forEach { rowEmojis ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                rowEmojis.forEach { em ->
                                    FilterChip(
                                        selected = (emoji == em),
                                        onClick = { emoji = em },
                                        label = { Text(em, fontSize = 14.sp) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    Column {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Nom du projet / dépense") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text("Exemples : Chauffage, Révision auto, Vacances, Cadeaux Noël...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Text("Récurrence (pour dépenses renouvelables) :", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        com.example.data.GoalRecurrence.values().forEach { rec ->
                            FilterChip(
                                selected = (recurrenceCode == rec.code),
                                onClick = { recurrenceCode = rec.code },
                                label = { Text(rec.label, fontSize = 12.sp) }
                            )
                        }
                    }
                } else {
                    CushionTierQuickPicker(
                        monthlyLivingExpenses = monthlyLivingExpenses,
                        currentAmount = amount.replace(',', '.').toDoubleOrNull(),
                        onSelectAmount = { amount = it.toLong().toString() }
                    )
                }

                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                    label = { Text("Montant cible (€)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    suffix = { Text("€", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                if (!isCushion) {
                    Text("Date d'échéance :", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    MonthYearPicker(
                        selectedMonth = selectedMonth,
                        selectedYear = selectedYear,
                        onMonthSelected = { selectedMonth = it },
                        onYearSelected = { selectedYear = it }
                    )
                } else {
                    Text(
                        text = "🛡️ Prioritaire et sans échéance.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amount.replace(',', '.').toDoubleOrNull() ?: 0.0
                val isValidAmt = if (isCushion) amt >= 0.0 else amt > 0.0
                if (isValidAmt) {
                    val formattedDate = if (!isCushion) "%04d-%02d".format(selectedYear, selectedMonth) else null
                    val item = ProjectGoal(
                        id = goalToEdit?.id ?: 0,
                        name = if (isCushion) "Épargne de précaution" else name.trim(),
                        targetAmount = amt,
                        currentAmount = goalToEdit?.currentAmount ?: 0.0,
                        emoji = if (isCushion) "🛡️" else emoji,
                        targetDate = formattedDate,
                        recurrence = if (isCushion) null else recurrenceCode
                    )
                    onSave(item)
                }
            }) { Text(if (goalToEdit != null) "Mettre à jour" else "Ajouter") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}
