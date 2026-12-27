package com.example.ui

import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.CheckingBalance
import com.example.data.getCategoryType
import com.example.data.isDebitCategory
import com.example.data.isCreditCategory
import com.example.data.isSavingsCategory
import com.example.data.isOutflowCategory
import com.example.data.isLikelySavingsCategoryName

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Description
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CalendarMonth
import android.app.DatePickerDialog
import com.example.data.Account
import com.example.data.AccountTranche
import com.example.data.getTranches
import com.example.data.withTranches
import com.example.data.ProjectGoal
import com.example.data.AccountHistory
import com.example.data.formatAmountValue
import java.util.Locale
import java.text.SimpleDateFormat
import java.util.Date
import android.content.Intent
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BankTransaction
import com.example.data.CardManager
import com.example.data.Category
import com.example.data.CategoryType
import com.example.data.GoalRecurrence
import com.example.data.GeminiDocumentParser
import com.example.data.ParsedStatementResult
import com.example.data.StatementVerification
import com.example.data.TransactionLabelParser
import com.example.data.extractDistinctMonthsFromTransactions
import com.example.data.formatAmount
import com.example.data.getCategoryType
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Receipt
import com.example.data.verify
import kotlinx.coroutines.launch

fun formatMonthLabel(monthKey: String): String {
    val parts = monthKey.split("-")
    if (parts.size != 2) return monthKey
    val year = parts[0]
    val monthNum = parts[1].toIntOrNull() ?: return monthKey
    val monthNames = listOf("", "Janvier", "Février", "Mars", "Avril", "Mai", "Juin", "Juillet", "Août", "Septembre", "Octobre", "Novembre", "Décembre")
    return if (monthNum in 1..12) "${monthNames[monthNum]} $year" else monthKey
}

private fun parseYearMonthParts(monthKey: String): Pair<Int, Int>? {
    val parts = monthKey.split("-")
    if (parts.size != 2) return null
    val y = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    if (m !in 1..12) return null
    return y to m
}

private fun monthKeyToIndex(monthKey: String, minMonthKey: String): Int {
    val (y, m) = parseYearMonthParts(monthKey) ?: return 0
    val (minY, minM) = parseYearMonthParts(minMonthKey) ?: return 0
    return (y - minY) * 12 + (m - minM)
}

private fun indexToMonthKey(index: Int, minMonthKey: String): String {
    val (minY, minM) = parseYearMonthParts(minMonthKey) ?: return minMonthKey
    val totalMonths = (minY * 12 + (minM - 1)) + index.coerceAtLeast(0)
    val y = totalMonths / 12
    val m = (totalMonths % 12) + 1
    return "%04d-%02d".format(Locale.US, y, m)
}

fun getDayOfWeekAbbrev(year: Int, month: Int, day: Int): String {
    return try {
        val cal = java.util.Calendar.getInstance()
        cal.set(year, month - 1, day)
        when (cal.get(java.util.Calendar.DAY_OF_WEEK)) {
            java.util.Calendar.MONDAY -> "lun"
            java.util.Calendar.TUESDAY -> "mar"
            java.util.Calendar.WEDNESDAY -> "mer"
            java.util.Calendar.THURSDAY -> "jeu"
            java.util.Calendar.FRIDAY -> "ven"
            java.util.Calendar.SATURDAY -> "sam"
            java.util.Calendar.SUNDAY -> "dim"
            else -> ""
        }
    } catch (e: Exception) {
        ""
    }
}

fun formatFrenchDate(dateStr: String, referenceDateStr: String? = null): String {
    if (dateStr.isBlank()) return dateStr
    val monthNames = listOf("janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre")

    var refYear = 2026
    if (!referenceDateStr.isNullOrBlank()) {
        val refPartsIso = referenceDateStr.split("-")
        if (refPartsIso.size == 3 && refPartsIso[0].length == 4) {
            refYear = refPartsIso[0].toIntOrNull() ?: 2026
        } else {
            val refPartsFr = referenceDateStr.split("/")
            if (refPartsFr.size == 3) {
                val yRaw = refPartsFr[2]
                refYear = if (yRaw.length == 2) 2000 + (yRaw.toIntOrNull() ?: 0) else yRaw.toIntOrNull() ?: 2026
            }
        }
    }

    val partsIso = dateStr.split("-")
    if (partsIso.size == 3 && partsIso[0].length == 4) {
        val y = partsIso[0].toIntOrNull() ?: refYear
        val m = partsIso[1].toIntOrNull() ?: 1
        val d = partsIso[2].toIntOrNull() ?: 1
        val mName = monthNames.getOrElse(m - 1) { "" }
        val dow = getDayOfWeekAbbrev(y, m, d)
        val dowPrefix = if (dow.isNotBlank()) "$dow " else ""
        return "$dowPrefix$d $mName $y"
    }

    val delimiter = when {
        dateStr.contains("/") -> "/"
        dateStr.contains(".") -> "."
        dateStr.contains("-") -> "-"
        else -> null
    }

    if (delimiter != null) {
        val parts = dateStr.split(delimiter)
        if (parts.size >= 2) {
            val d = parts[0].toIntOrNull() ?: 1
            val m = parts[1].toIntOrNull() ?: 1
            val (y, hasExplicitYear) = if (parts.size >= 3 && parts[2].isNotBlank()) {
                val yRaw = parts[2]
                val parsedY = if (yRaw.length == 2) 2000 + (yRaw.toIntOrNull() ?: 0) else yRaw.toIntOrNull() ?: refYear
                Pair(parsedY, true)
            } else {
                Pair(refYear, false)
            }
            val mName = monthNames.getOrElse(m - 1) { "" }
            val dow = getDayOfWeekAbbrev(y, m, d)
            val dowPrefix = if (dow.isNotBlank()) "$dow " else ""
            return if (hasExplicitYear) "$dowPrefix$d $mName $y" else "$dowPrefix$d $mName"
        }
    }

    return dateStr
}

fun normalizeForSearch(s: String): String {
    val n = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
    return n.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .lowercase(Locale.FRENCH)
        .replace("œ", "oe")
        .replace("æ", "ae")
        .replace("ç", "c")
        .replace(Regex("[^a-z0-9\\s]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}

fun levenshteinDistance(s1: String, s2: String): Int {
    if (s1 == s2) return 0
    if (s1.isEmpty()) return s2.length
    if (s2.isEmpty()) return s1.length

    val d = Array(s1.length + 1) { IntArray(s2.length + 1) }
    for (i in 0..s1.length) d[i][0] = i
    for (j in 0..s2.length) d[0][j] = j

    for (i in 1..s1.length) {
        for (j in 1..s2.length) {
            val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
            d[i][j] = minOf(
                d[i - 1][j] + 1,
                d[i][j - 1] + 1,
                d[i - 1][j - 1] + cost
            )
        }
    }
    return d[s1.length][s2.length]
}

fun tokenMatches(queryToken: String, targetWords: List<String>, rawNormalizedTarget: String): Boolean {
    if (queryToken.isBlank()) return true
    if (rawNormalizedTarget.contains(queryToken)) return true
    
    val noSpaceTarget = rawNormalizedTarget.replace(" ", "")
    val noSpaceToken = queryToken.replace(" ", "")
    if (noSpaceTarget.contains(noSpaceToken)) return true

    if (targetWords.any { it.contains(queryToken) }) return true

    val qLen = queryToken.length
    val maxDist = when {
        qLen <= 2 -> 0
        qLen <= 5 -> 1
        else -> 2
    }

    if (maxDist > 0) {
        for (word in targetWords) {
            if (levenshteinDistance(queryToken, word) <= maxDist) return true
            if (word.length >= qLen) {
                val prefix = word.substring(0, qLen)
                if (levenshteinDistance(queryToken, prefix) <= maxDist) return true
            }
            if (word.length > qLen) {
                val maxStart = minOf(word.length - qLen, 8)
                for (start in 0..maxStart) {
                    val sub = word.substring(start, start + qLen)
                    if (levenshteinDistance(queryToken, sub) <= maxDist) return true
                }
            }
        }
    }
    return false
}

fun matchesSmartSearch(
    query: String,
    tx: BankTransaction,
    categoryName: String?,
    cardName: String?,
    cardDigits: String?
): Boolean {
    val cleanQuery = normalizeForSearch(query)
    if (cleanQuery.isBlank()) return true

    val queryTokens = cleanQuery.split(" ").filter { it.isNotBlank() }
    if (queryTokens.isEmpty()) return true

    val targetParts = mutableListOf<String>()
    targetParts.add(tx.label)
    val parsedLabel = TransactionLabelParser.parse(tx.label)
    if (parsedLabel.cleanLabel.isNotBlank()) targetParts.add(parsedLabel.cleanLabel)
    if (!categoryName.isNullOrBlank()) targetParts.add(categoryName)
    if (!cardName.isNullOrBlank()) targetParts.add(cardName)
    if (!cardDigits.isNullOrBlank()) {
        targetParts.add(cardDigits)
        targetParts.add("carte $cardDigits")
        targetParts.add("cb $cardDigits")
    }
    targetParts.add(tx.date)
    val amountStr = String.format(Locale.US, "%.2f", tx.amount)
    targetParts.add(amountStr)
    targetParts.add(amountStr.replace(".", ","))
    if (tx.amount % 1.0 == 0.0) targetParts.add(tx.amount.toInt().toString())
    targetParts.add(if (tx.isDebit) "debit depense" else "credit revenu salaire")

    val combinedTarget = targetParts.joinToString(" ")
    val normalizedTarget = normalizeForSearch(combinedTarget)
    val targetWords = normalizedTarget.split(" ").filter { it.isNotBlank() }

    return queryTokens.all { token ->
        tokenMatches(token, targetWords, normalizedTarget)
    }
}

data class GroupSplitInfo(
    val groupKey: String,
    val cleanLabel: String,
    val cardDigits: String?,
    val txList: List<BankTransaction>
)

data class CategorySummaryItem(
    val category: Category?,
    val categoryName: String,
    val debitsSum: Double,
    val creditsSum: Double,
    val netAmount: Double,
    val isDebitDominated: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ValidationScreen(
    viewModel: ValidationViewModel,
    profileViewModel: ProfileViewModel? = null,
    driveBackupViewModel: GoogleDriveBackupViewModel? = null,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val rawSelectedMonth by viewModel.selectedMonth.collectAsState()
    val currentMonth = remember(rawSelectedMonth) {
        rawSelectedMonth.ifBlank { getDefaultRoutineMonthKey() }
    }
    val availableMonths by viewModel.availableMonths.collectAsState()
    val lastFilledMonth by viewModel.lastFilledMonth.collectAsState()
    val suggestedNextMonth by viewModel.suggestedNextMonth.collectAsState()
    val currentFilter by viewModel.selectedFilter.collectAsState()
    val transactions by viewModel.monthTransactions.collectAsState()
    val allMonthTx by viewModel.allTransactions.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val checkingBalances by viewModel.checkingBalances.collectAsState()

    val accounts by profileViewModel?.accounts?.collectAsState() ?: remember { mutableStateOf(emptyList()) }
    val goals by profileViewModel?.goals?.collectAsState() ?: remember { mutableStateOf(emptyList()) }
    val activeProfile by profileViewModel?.activeProfile?.collectAsState() ?: remember { mutableStateOf(null) }
    val accountHistory by profileViewModel?.accountHistory?.collectAsState() ?: remember { mutableStateOf(emptyList()) }

    var showMonthValidationWizard by remember { mutableStateOf(false) }
    var showAccountsUpdateDialog by remember { mutableStateOf(false) }
    var searchQuery by remember(currentMonth) { mutableStateOf("") }

    val isMonthValidated = remember(checkingBalances, currentMonth) {
        checkingBalances.firstOrNull { it.monthKey == currentMonth }?.isValidatedMonth == true
    }

    var showAnnualCalendarDialog by remember { mutableStateOf(false) }
    var selectedCategoryForDetail by remember { mutableStateOf<UnifiedCategoryItem?>(null) }
    var showCustomMonthDialog by remember { mutableStateOf(false) }
    var showDeleteMonthConfirm by remember { mutableStateOf(false) }
    var transactionToEdit by remember { mutableStateOf<BankTransaction?>(null) }
    var transactionToDelete by remember { mutableStateOf<BankTransaction?>(null) }
    val vmExpandedGroups by viewModel.expandedGroups.collectAsState()
    val vmExpandedTxIds by viewModel.expandedTxIds.collectAsState()
    var selectedTxForCatEdit by remember { mutableStateOf<BankTransaction?>(null) }
    var groupTxForCatEdit by remember { mutableStateOf<List<BankTransaction>?>(null) }
    var groupToSplit by remember { mutableStateOf<GroupSplitInfo?>(null) }
    var cardToName by remember { mutableStateOf<String?>(null) }
    var cardNameUpdateTrigger by remember { mutableIntStateOf(0) }

    val monthTxAll = remember(allMonthTx, currentMonth) {
        allMonthTx.filter { it.importedAtMonth == currentMonth }
    }
    val pendingCount = monthTxAll.count { !it.isValidated }
    val validatedCount = monthTxAll.count { it.isValidated }
    val isMonthFullyValidated = remember(monthTxAll) { monthTxAll.isNotEmpty() && monthTxAll.all { it.isValidated } }

    // Purely observed month rules (no locking of past months)
    val activeCurrentCalendarMonth = remember { getCurrentCalendarMonthKey() }
    val isMonthUnelapsed = remember(currentMonth, activeCurrentCalendarMonth) {
        currentMonth >= activeCurrentCalendarMonth
    }

    val allImportedMonths = remember(allMonthTx) {
        allMonthTx.map { it.importedAtMonth }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val latestImportedMonth = remember(allImportedMonths, activeCurrentCalendarMonth) {
        allImportedMonths.filter { it < activeCurrentCalendarMonth }.maxOrNull()
    }
    val attentionMonths = remember(allMonthTx, activeCurrentCalendarMonth) {
        computeAttentionMonths(allMonthTx, activeCurrentCalendarMonth)
    }

    fun getImportBlockingReason(targetMonth: String): String? {
        if (targetMonth >= activeCurrentCalendarMonth) {
            return "Le mois de ${formatMonthLabel(targetMonth)} n'est pas encore échu. Seuls les mois révolus (avant ${formatMonthLabel(activeCurrentCalendarMonth)}) peuvent être importés."
        }
        return null
    }

    val canUploadFileOnCurrentMonth = remember(isMonthUnelapsed) {
        !isMonthUnelapsed
    }

    val uploadDisabledReason = remember(isMonthUnelapsed, currentMonth, activeCurrentCalendarMonth) {
        getImportBlockingReason(currentMonth)
    }

    // Auto-select "En attente" tab when arriving on a month with pending transactions
    LaunchedEffect(currentMonth, monthTxAll.isEmpty()) {
        val hasPending = allMonthTx.any { it.importedAtMonth == currentMonth && !it.isValidated }
        if (hasPending) {
            viewModel.setSelectedFilter(TransactionFilter.PENDING)
        }
    }

    // Auto-trigger monthly review wizard ONLY when validating the last pending tx on the latest imported month
    var prevObservedMonth by remember { mutableStateOf(currentMonth) }
    var prevObservedPending by remember { mutableIntStateOf(pendingCount) }
    LaunchedEffect(currentMonth, pendingCount, monthTxAll.size, latestImportedMonth, isMonthValidated) {
        val sameMonth = prevObservedMonth == currentMonth
        val justCompletedLastPending = sameMonth && prevObservedPending > 0 && pendingCount == 0 && monthTxAll.isNotEmpty()
        val isLatest = latestImportedMonth != null && currentMonth == latestImportedMonth
        if (justCompletedLastPending && isLatest && !isMonthValidated) {
            showMonthValidationWizard = true
        }
        prevObservedMonth = currentMonth
        prevObservedPending = pendingCount
    }

    // Allow free calendar month-by-month navigation (swipe & header arrows)
    val minNavigableMonth = "2000-01"
    val maxNavigableMonth = remember(activeCurrentCalendarMonth, availableMonths, currentMonth) {
        listOfNotNull(
            activeCurrentCalendarMonth,
            availableMonths.maxOrNull(),
            currentMonth.takeIf { it.isNotBlank() }
        ).maxOrNull() ?: activeCurrentCalendarMonth
    }
    val prevMonth = remember(currentMonth) {
        val candidate = getPreviousMonthKey(currentMonth)
        if (currentMonth.isNotBlank() && candidate != currentMonth && candidate >= minNavigableMonth) candidate else null
    }
    val nextMonth = remember(currentMonth, maxNavigableMonth) {
        val candidate = getNextMonthKey(currentMonth)
        if (currentMonth.isNotBlank() && candidate != currentMonth && candidate <= maxNavigableMonth) candidate else null
    }
    val hasPrev = prevMonth != null
    val hasNext = nextMonth != null

    val scope = rememberCoroutineScope()
    val activeProfileId by viewModel.activeProfileId.collectAsState()
    var isLoadingDocument by remember { mutableStateOf(false) }
    var parsingJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var selectedImportMonth by remember { mutableStateOf("") }
    var showMonthPickerForImport by remember { mutableStateOf(false) }
    var pendingParsedResult by remember { mutableStateOf<ParsedStatementResult?>(null) }
    var pendingDetectedMonths by remember { mutableStateOf<List<String>>(emptyList()) }
    var showMonthMismatchDialog by remember { mutableStateOf(false) }
    var showDocumentViewer by remember { mutableStateOf(false) }
    var mismatchVerification by remember { mutableStateOf<StatementVerification?>(null) }
    var lastImportResult by remember { mutableStateOf<ParsedStatementResult?>(null) }
    var showImportInfoDialog by remember { mutableStateOf(false) }
    var showEndBalancePrompt by remember { mutableStateOf(false) }
    var promptTargetMonth by remember { mutableStateOf("") }
    var promptStartBalance by remember { mutableStateOf<Double?>(null) }
    var importBlockedMessage by remember { mutableStateOf<String?>(null) }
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

    LaunchedEffect(currentMonth) {
        lastImportResult = null
    }

    val csvLauncher = rememberLauncherForActivityResult(contract = ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { fileUri ->
            isLoadingDocument = true
            loadingStatusMessage = "Recherche des modèles disponibles..."
            loadingAttempts = emptyList()
            parsingJob?.cancel()
            parsingJob = scope.launch {
                try {
                    val pid = activeProfileId ?: 0
                    val parsedResult = kotlinx.coroutines.withTimeoutOrNull(930_000L) {
                        GeminiDocumentParser.parseDocument(
                            context = context,
                            uri = fileUri,
                            targetMonth = currentMonth,
                            profileId = pid,
                            onStatusUpdate = { status -> loadingStatusMessage = status },
                            onAttemptsUpdate = { attempts -> loadingAttempts = attempts }
                        )
                    }
                    isLoadingDocument = false

                    if (parsedResult == null) {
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
                        lastImportResult = parsedResult
                        pendingParsedResult = parsedResult

                        val detectedMonths = extractDistinctMonthsFromTransactions(parsedResult.transactions)
                        pendingDetectedMonths = detectedMonths

                        val inferredMonth = parsedResult.detectedStatementMonth
                            ?: detectedMonths.firstOrNull()
                            ?: (if (currentMonth.isNotBlank()) currentMonth else "2026-06")

                        selectedImportMonth = inferredMonth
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

    if (showEndBalancePrompt && promptTargetMonth.isNotBlank()) {
        EndBalancePromptDialog(
            monthKey = promptTargetMonth,
            onConfirm = { endBal ->
                showEndBalancePrompt = false
                viewModel.saveCheckingBalance(promptTargetMonth, promptStartBalance, endBal, null)
                promptTargetMonth = ""
                promptStartBalance = null
            },
            onCancel = {
                showEndBalancePrompt = false
                promptTargetMonth = ""
                promptStartBalance = null
            }
        )
    }

    if (showMonthMismatchDialog && pendingParsedResult != null) {
        StatementMonthMismatchDialog(
            detectedMonths = pendingDetectedMonths,
            expectedMonth = currentMonth,
            onViewDocument = {
                showDocumentViewer = true
            },
            onForceImport = {
                showMonthMismatchDialog = false
                val res = pendingParsedResult!!
                val targetToUse = if (currentMonth.isNotBlank()) currentMonth else (pendingDetectedMonths.firstOrNull() ?: "2024-07")
                val blockingReason = getImportBlockingReason(targetToUse)

                if (blockingReason != null) {
                    importBlockedMessage = blockingReason
                    pendingParsedResult = null
                    pendingDetectedMonths = emptyList()
                } else {
                    val verification = res.verify()
                    if (verification.hasMismatch) {
                        mismatchVerification = verification
                    } else {
                        viewModel.importParsedTransactions(res.transactions, targetToUse)
                        if (res.endBalance != null) {
                            val lastDate = res.transactions.map { it.date }.maxOrNull()
                            viewModel.saveCheckingBalance(targetToUse, res.startBalance, res.endBalance, lastDate)
                        } else {
                            promptTargetMonth = targetToUse
                            promptStartBalance = res.startBalance
                            showEndBalancePrompt = true
                        }
                        pendingParsedResult = null
                    }
                }
            },
            onAbandon = {
                showMonthMismatchDialog = false
                pendingParsedResult = null
                pendingDetectedMonths = emptyList()
            }
        )
    }

    val documentContentToView = pendingParsedResult?.documentRawContent ?: lastImportResult?.documentRawContent ?: ""
    val parsedResultToView = pendingParsedResult ?: lastImportResult
    if (showDocumentViewer) {
        DocumentContentViewerDialog(
            content = documentContentToView,
            parsedResult = parsedResultToView,
            onUpdateTransactions = { updatedList ->
                val updatedRes = (pendingParsedResult ?: lastImportResult)?.copy(transactions = updatedList)
                if (updatedRes != null) {
                    if (pendingParsedResult != null) pendingParsedResult = updatedRes
                    if (lastImportResult != null) lastImportResult = updatedRes
                    val newVerif = updatedRes.verify()
                    mismatchVerification = if (newVerif.hasMismatch) newVerif else null
                }
            },
            onDismiss = { showDocumentViewer = false }
        )
    }

    if (mismatchVerification != null && pendingParsedResult != null) {
        StatementMismatchDialog(
            verification = mismatchVerification!!,
            parsedResult = pendingParsedResult,
            onApplyCorrection = { updatedParsedResult ->
                pendingParsedResult = updatedParsedResult
                lastImportResult = updatedParsedResult
                val newVerif = updatedParsedResult.verify()
                mismatchVerification = if (newVerif.hasMismatch) newVerif else null
            },
            onSuccessContinue = { finalParsedResult ->
                val targetToUse = if (selectedImportMonth.isNotBlank()) selectedImportMonth else (if (currentMonth.isNotBlank()) currentMonth else "2026-06")
                val blockingReason = getImportBlockingReason(targetToUse)

                if (blockingReason != null) {
                    importBlockedMessage = blockingReason
                    mismatchVerification = null
                    pendingParsedResult = null
                } else {
                    val alignedTxs = com.example.data.alignTransactionsToMonth(finalParsedResult.transactions, targetToUse)
                    viewModel.importParsedTransactions(alignedTxs, targetToUse)
                    if (finalParsedResult.endBalance != null) {
                        val lastDate = alignedTxs.map { it.date }.maxOrNull()
                        viewModel.saveCheckingBalance(targetToUse, finalParsedResult.startBalance, finalParsedResult.endBalance, lastDate)
                    } else {
                        promptTargetMonth = targetToUse
                        promptStartBalance = finalParsedResult.startBalance
                        showEndBalancePrompt = true
                    }
                    mismatchVerification = null
                    pendingParsedResult = null
                }
            },
            onViewDocument = { showDocumentViewer = true },
            onPickNewDocument = {
                mismatchVerification = null
                pendingParsedResult = null
                csvLauncher.launch("*/*")
            },
            onBypassAndForceContinue = {
                val res = pendingParsedResult!!
                val targetToUse = if (selectedImportMonth.isNotBlank()) selectedImportMonth else (if (currentMonth.isNotBlank()) currentMonth else "2026-06")
                val blockingReason = getImportBlockingReason(targetToUse)

                if (blockingReason != null) {
                    importBlockedMessage = blockingReason
                    mismatchVerification = null
                    pendingParsedResult = null
                } else {
                    val alignedTxs = com.example.data.alignTransactionsToMonth(res.transactions, targetToUse)
                    viewModel.importParsedTransactions(alignedTxs, targetToUse)
                    if (res.endBalance != null) {
                        val lastDate = alignedTxs.map { it.date }.maxOrNull()
                        viewModel.saveCheckingBalance(targetToUse, res.startBalance, res.endBalance, lastDate)
                    } else {
                        promptTargetMonth = targetToUse
                        promptStartBalance = res.startBalance
                        showEndBalancePrompt = true
                    }
                    mismatchVerification = null
                    pendingParsedResult = null
                }
            }
        )
    }

    if (showMonthPickerForImport) {
        val currentParts = selectedImportMonth.split("-")
        val cal = java.util.Calendar.getInstance()
        var tempYear by remember(selectedImportMonth) {
            mutableStateOf(currentParts.getOrNull(0)?.toIntOrNull() ?: cal.get(java.util.Calendar.YEAR))
        }
        var tempMonth by remember(selectedImportMonth) {
            mutableStateOf(currentParts.getOrNull(1)?.toIntOrNull() ?: (cal.get(java.util.Calendar.MONTH) + 1))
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

    if (importBlockedMessage != null) {
        AlertDialog(
            onDismissRequest = { importBlockedMessage = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text("Chargement du fichier impossible", fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = importBlockedMessage!!,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = { importBlockedMessage = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Compris")
                }
            }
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
                    else "Résultat de l'analyse du fichier"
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
                    val res = lastImportResult
                    if (res != null && res.transactions.isNotEmpty()) {
                        val finalTarget = if (selectedImportMonth.isNotBlank()) selectedImportMonth else (if (currentMonth.isNotBlank()) currentMonth else "2026-06")
                        val blockingReason = getImportBlockingReason(finalTarget)

                        if (blockingReason != null) {
                            importBlockedMessage = blockingReason
                            pendingParsedResult = null
                        } else {
                            val alignedTxs = com.example.data.alignTransactionsToMonth(res.transactions, finalTarget)
                            val updatedRes = res.copy(transactions = alignedTxs, detectedStatementMonth = finalTarget)
                            val verification = updatedRes.verify()

                            if (verification.hasMismatch) {
                                pendingParsedResult = updatedRes
                                mismatchVerification = verification
                            } else {
                                viewModel.importParsedTransactions(alignedTxs, finalTarget)
                                if (updatedRes.endBalance != null) {
                                    val lastDate = alignedTxs.map { it.date }.maxOrNull()
                                    viewModel.saveCheckingBalance(finalTarget, updatedRes.startBalance, updatedRes.endBalance, lastDate)
                                } else {
                                    promptTargetMonth = finalTarget
                                    promptStartBalance = updatedRes.startBalance
                                    showEndBalancePrompt = true
                                }
                                pendingParsedResult = null
                            }
                        }
                    }
                }) {
                    Text(if (lastImportResult?.transactions?.isNotEmpty() == true) "Confirmer pour ${formatMonthLabel(selectedImportMonth)}" else "Fermer")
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

    if (showAnnualCalendarDialog) {
        val currentYearInt = currentMonth.split("-").firstOrNull()?.toIntOrNull() ?: 2026
        AnnualCalendarDialog(
            initialYear = currentYearInt,
            currentMonth = currentMonth,
            activeCurrentCalendarMonth = activeCurrentCalendarMonth,
            attentionMonths = attentionMonths,
            allTransactions = allMonthTx,
            onMonthSelected = { selectedKey ->
                viewModel.setSelectedMonth(selectedKey)
                showAnnualCalendarDialog = false
            },
            onCustomMonthClick = {
                showAnnualCalendarDialog = false
                showCustomMonthDialog = true
            },
            onDismiss = { showAnnualCalendarDialog = false }
        )
    }

    val activeMonthKey = currentMonth
    val pagerPageCount = remember(maxNavigableMonth) {
        (monthKeyToIndex(maxNavigableMonth, minNavigableMonth) + 1).coerceAtLeast(1)
    }
    val initialPagerPage = remember(pagerPageCount) {
        monthKeyToIndex(activeMonthKey, minNavigableMonth).coerceIn(0, pagerPageCount - 1)
    }
    val pagerState = rememberPagerState(
        initialPage = initialPagerPage,
        pageCount = { pagerPageCount }
    )

    val latestActiveMonth by rememberUpdatedState(activeMonthKey)

    // Sync user swipe -> ViewModel (free navigation across all months)
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { settledPage ->
            val settledMonthKey = indexToMonthKey(settledPage, minNavigableMonth)
            if (settledMonthKey != latestActiveMonth) {
                viewModel.setSelectedMonth(settledMonthKey)
            }
        }
    }

    // Sync external month selection (calendar picker, profile switch, etc.) -> Pager
    LaunchedEffect(activeMonthKey, pagerPageCount) {
        if (activeMonthKey.isNotBlank()) {
            val targetPage = monthKeyToIndex(activeMonthKey, minNavigableMonth)
                .coerceIn(0, pagerPageCount - 1)
            if (pagerState.currentPage != targetPage && !pagerState.isScrollInProgress) {
                if (kotlin.math.abs(pagerState.currentPage - targetPage) == 1) {
                    pagerState.animateScrollToPage(targetPage)
                } else {
                    pagerState.scrollToPage(targetPage)
                }
            }
        }
    }

    val visibleHeaderMonth = remember(pagerState.currentPage) {
        indexToMonthKey(pagerState.currentPage, minNavigableMonth)
    }
    val pagerHasPrev = pagerState.currentPage > 0
    val pagerHasNext = pagerState.currentPage < pagerPageCount - 1
    val hasAttentionBefore = remember(attentionMonths, visibleHeaderMonth) {
        attentionMonths.any { it < visibleHeaderMonth }
    }
    val hasAttentionAfter = remember(attentionMonths, visibleHeaderMonth) {
        attentionMonths.any { it > visibleHeaderMonth }
    }

    fun navigateToPrevMonth() {
        val targetPage = (pagerState.targetPage - 1).coerceAtLeast(0)
        if (targetPage != pagerState.targetPage || targetPage != pagerState.currentPage) {
            scope.launch {
                pagerState.animateScrollToPage(
                    page = targetPage,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
        }
    }

    fun navigateToNextMonth() {
        val targetPage = (pagerState.targetPage + 1).coerceAtMost(pagerPageCount - 1)
        if (targetPage == pagerState.targetPage && targetPage == pagerState.currentPage) return
        scope.launch {
            pagerState.animateScrollToPage(
                page = targetPage,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Month Navigation Banner with Arrows (< Month >) and red attention dots
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth()
        ) {
            val headerBg = MaterialTheme.colorScheme.surfaceContainerHigh
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { navigateToPrevMonth() },
                    enabled = pagerHasPrev,
                    modifier = Modifier.testTag("routine_prev_month_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (hasAttentionBefore) "Mois précédent (mois à compléter)" else "Mois précédent",
                            tint = if (pagerHasPrev) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                        )
                        androidx.compose.animation.AnimatedVisibility(
                            visible = pagerHasPrev && hasAttentionBefore,
                            enter = fadeIn() + scaleIn(),
                            exit = fadeOut() + scaleOut(),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 3.dp, y = (-3).dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFEF4444))
                                    .border(1.5.dp, headerBg, CircleShape)
                                    .testTag("routine_prev_attention_dot")
                            )
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .clickable { showAnnualCalendarDialog = true }
                        .testTag("routine_month_picker_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        AnimatedContent(
                            targetState = visibleHeaderMonth,
                            transitionSpec = {
                                val movingForward = targetState > initialState
                                val slideDir = if (movingForward) 1 else -1
                                (slideInHorizontally(animationSpec = tween(180)) { width -> slideDir * (width / 3) } + fadeIn(tween(180)))
                                    .togetherWith(
                                        slideOutHorizontally(animationSpec = tween(180)) { width -> -slideDir * (width / 3) } + fadeOut(tween(140))
                                    )
                            },
                            label = "routineHeaderMonthLabel"
                        ) { monthKey ->
                            Text(
                                formatMonthLabel(monthKey),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontSize = 15.sp,
                                maxLines = 1
                            )
                        }
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }

                IconButton(
                    onClick = { navigateToNextMonth() },
                    enabled = pagerHasNext,
                    modifier = Modifier.testTag("routine_next_month_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = if (hasAttentionAfter) "Mois suivant (mois à compléter)" else "Mois suivant",
                            tint = if (pagerHasNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                        )
                        androidx.compose.animation.AnimatedVisibility(
                            visible = pagerHasNext && hasAttentionAfter,
                            enter = fadeIn() + scaleIn(),
                            exit = fadeOut() + scaleOut(),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 3.dp, y = (-3).dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFEF4444))
                                    .border(1.5.dp, headerBg, CircleShape)
                                    .testTag("routine_next_attention_dot")
                            )
                        }
                    }
                }
            }
        }

        // Native HorizontalPager rendering real adjacent months seamlessly side-by-side
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("routine_month_pager"),
            beyondViewportPageCount = 1,
            userScrollEnabled = !isLoadingDocument,
            flingBehavior = PagerDefaults.flingBehavior(
                state = pagerState,
                pagerSnapDistance = PagerSnapDistance.atMost(1),
                snapAnimationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                snapPositionalThreshold = 0.25f
            ),
            key = { page -> indexToMonthKey(page, minNavigableMonth) }
        ) { page ->
            val currentMonth = remember(page) { indexToMonthKey(page, minNavigableMonth) }
            val monthTxAll = remember(allMonthTx, currentMonth) {
                allMonthTx.filter { it.importedAtMonth == currentMonth }
            }
            val transactions = remember(monthTxAll, currentFilter) {
                monthTxAll.filter { tx ->
                    when (currentFilter) {
                        TransactionFilter.ALL -> true
                        TransactionFilter.PENDING -> !tx.isValidated
                        TransactionFilter.VALIDATED -> tx.isValidated
                    }
                }
            }
            val isMonthReviewDone = remember(checkingBalances, currentMonth) {
                checkingBalances.firstOrNull { it.monthKey == currentMonth }?.isValidatedMonth == true
            }
            val pendingCount = remember(monthTxAll) { monthTxAll.count { !it.isValidated } }
            val validatedCount = remember(monthTxAll) { monthTxAll.count { it.isValidated } }
            val isMonthUnelapsed = remember(currentMonth, activeCurrentCalendarMonth) {
                currentMonth >= activeCurrentCalendarMonth
            }
            val isLatestImported = remember(latestImportedMonth, currentMonth) {
                latestImportedMonth != null && currentMonth == latestImportedMonth
            }
            val canUploadFileOnCurrentMonth = remember(isMonthUnelapsed) { !isMonthUnelapsed }
            val uploadDisabledReason = remember(isMonthUnelapsed, currentMonth, activeCurrentCalendarMonth) {
                getImportBlockingReason(currentMonth)
            }
            val unifiedSections = remember(monthTxAll, categories) {
                buildUnifiedMonthSections(monthTxAll, categories)
            }

            Column(
                modifier = Modifier.fillMaxSize()
            ) {
        // Purely observed state:
        // - Empty -> Import card
        // - Pending > 0 -> Categorization list (defaults to "En attente")
        // - Pending == 0 & non-empty -> Unified vertical summary (Revenus -> Épargne -> Dépenses)
        val showUnifiedSummary = monthTxAll.isNotEmpty() && pendingCount == 0

        if (showUnifiedSummary) {
            UnifiedMonthSummaryView(
                sections = unifiedSections,
                isLatestImportedMonth = isLatestImported,
                isMonthlyReviewDone = isMonthReviewDone,
                isMonthUnelapsed = isMonthUnelapsed,
                canUploadFile = canUploadFileOnCurrentMonth,
                isLoadingDocument = isLoadingDocument,
                onCategoryClick = { item -> selectedCategoryForDetail = item },
                onOpenMonthlyReview = { showMonthValidationWizard = true },
                onReloadStatement = { csvLauncher.launch("*/*") },
                onImportDemo = { viewModel.importMockFile(currentMonth) },
                onDeleteMonth = { showDeleteMonthConfirm = true },
                modifier = Modifier.weight(1f)
            )

            if (selectedCategoryForDetail != null && currentMonth == activeMonthKey) {
                val catDetail = selectedCategoryForDetail!!
                val validCategoryIds = remember(categories) { categories.map { it.id }.toSet() }
                val catTxs = monthTxAll.filter { tx ->
                    if (catDetail.category != null) tx.categoryId == catDetail.category.id
                    else tx.categoryId == null || tx.categoryId !in validCategoryIds
                }
                val sectionPalette = routineSectionPalette(catDetail.section)
                CategoryTransactionsDialog(
                    categoryName = catDetail.categoryName,
                    netAmount = catDetail.netAmount,
                    isDebit = catDetail.isDebitDominated,
                    accentColor = sectionPalette.accent,
                    transactions = catTxs,
                    isReadOnly = false,
                    onEditTransaction = { tx -> transactionToEdit = tx },
                    onChangeCategoryTransaction = { tx -> selectedTxForCatEdit = tx },
                    onDeleteTransaction = { tx -> transactionToDelete = tx },
                    onDismiss = { selectedCategoryForDetail = null }
                )
            }
        } else {
            if (monthTxAll.isEmpty()) {
                // SOBRE & EFFICACE EMPTY MONTH VIEW FOR ROUTINE
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(0.9f),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.FileUpload,
                                        contentDescription = null,
                                        modifier = Modifier.size(32.dp),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    "Routine du mois : ${formatMonthLabel(currentMonth)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    "Aucun relevé chargé pour ce mois.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (uploadDisabledReason != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                        Text(
                                            text = uploadDisabledReason!!,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = { csvLauncher.launch("*/*") },
                                enabled = !isLoadingDocument && canUploadFileOnCurrentMonth,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(vertical = 12.dp)
                            ) {
                                if (isLoadingDocument) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Analyse du fichier...", fontWeight = FontWeight.Bold)
                                } else {
                                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Importer un fichier de relevé", fontWeight = FontWeight.Bold)
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedButton(
                                onClick = { viewModel.importMockFile(currentMonth) },
                                enabled = !isLoadingDocument && canUploadFileOnCurrentMonth,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(vertical = 12.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Charger un fichier fictif de démo (50 ops)", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                val pageSearchQuery = if (currentMonth == activeMonthKey) searchQuery else ""
                val displayedTransactions = remember(transactions, pageSearchQuery, categories, cardNameUpdateTrigger, activeProfile?.id, currentFilter, monthTxAll) {
                    val baseList = if (pageSearchQuery.isNotBlank()) {
                        monthTxAll
                    } else {
                        transactions
                    }
                    if (pageSearchQuery.isBlank()) {
                        baseList
                    } else {
                        baseList.filter { tx ->
                            val catName = categories.firstOrNull { it.id == tx.categoryId }?.name
                            val parsed = TransactionLabelParser.parse(tx.label)
                            val digits = parsed.cardDigits
                            val cardCustomName = if (!digits.isNullOrBlank()) CardManager.getCardName(context, activeProfile?.id ?: 0, digits) else null
                            matchesSmartSearch(
                                query = pageSearchQuery,
                                tx = tx,
                                categoryName = catName,
                                cardName = cardCustomName,
                                cardDigits = digits
                            )
                        }
                    }
                }

                if (pendingCount > 0) {
                    // Month Overview Card (Compact & Harmonious)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f, fill = false),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "$pendingCount en attente",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (lastImportResult != null) {
                                    val res = lastImportResult!!
                                    val modelText = res.usedModel ?: "Erreur IA"
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .clickable { showImportInfoDialog = true }
                                            .padding(top = 1.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (res.usedModel != null) Icons.Default.AutoAwesome else Icons.Default.Info,
                                            contentDescription = null,
                                            modifier = Modifier.size(13.dp),
                                            tint = if (res.usedModel != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Modèle : $modelText",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = "Détails",
                                            modifier = Modifier.size(11.dp),
                                            tint = MaterialTheme.colorScheme.outline
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (monthTxAll.isNotEmpty()) {
                                    IconButton(
                                        onClick = { showDeleteMonthConfirm = true },
                                        modifier = Modifier.testTag("routine_delete_month_button")
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Supprimer ce mois",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = { viewModel.importMockFile(currentMonth) },
                                    enabled = !isLoadingDocument && canUploadFileOnCurrentMonth,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Fictif", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }

                                FilledTonalButton(
                                    onClick = { csvLauncher.launch("*/*") },
                                    enabled = !isLoadingDocument && canUploadFileOnCurrentMonth,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    if (isLoadingDocument) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Analyse...", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    } else {
                                        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Importer", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Filter Chips Row (En attente / Validées) & Barre de recherche intelligente
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = currentFilter == TransactionFilter.PENDING || currentFilter == TransactionFilter.ALL,
                        onClick = { viewModel.setSelectedFilter(TransactionFilter.PENDING) },
                        label = { Text("En attente ($pendingCount)", fontWeight = FontWeight.SemiBold, fontSize = 12.sp) },
                        leadingIcon = if (currentFilter == TransactionFilter.PENDING || currentFilter == TransactionFilter.ALL) {
                            { Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        } else null,
                        shape = RoundedCornerShape(10.dp)
                    )
                    FilterChip(
                        selected = currentFilter == TransactionFilter.VALIDATED,
                        onClick = { viewModel.setSelectedFilter(TransactionFilter.VALIDATED) },
                        label = { Text("Validées ($validatedCount)", fontWeight = FontWeight.SemiBold, fontSize = 12.sp) },
                        leadingIcon = if (currentFilter == TransactionFilter.VALIDATED) {
                            { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        } else null,
                        shape = RoundedCornerShape(10.dp)
                    )

                    // Petite barre de recherche textuelle intelligente
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = "Rechercher",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface),
                                modifier = Modifier.weight(1f),
                                decorationBox = { innerTextField ->
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            "Rechercher...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                            maxLines = 1
                                        )
                                    }
                                    innerTextField()
                                }
                            )
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.size(20.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Effacer",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                if (displayedTransactions.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (searchQuery.isNotBlank()) {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "Aucune opération trouvée pour « $searchQuery »",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(onClick = { searchQuery = "" }) {
                                    Text("Effacer la recherche")
                                }
                            } else if (currentFilter == TransactionFilter.VALIDATED && validatedCount == 0) {
                                Text(
                                    "Aucune opération validée pour ce mois.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Text("🎉", fontSize = 48.sp)
                                Text(
                                    "Toutes les transactions sont validées !",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                } else {
                val groupedTransactions = remember(displayedTransactions, cardNameUpdateTrigger) {
                    displayedTransactions.groupBy { tx ->
                        val parsed = TransactionLabelParser.parse(tx.label)
                        val cardKey = parsed.cardDigits ?: ""
                        val debitKey = if (tx.isDebit) "DEBIT" else "CREDIT"
                        "${parsed.cleanLabel}___${cardKey}___$debitKey"
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    groupedTransactions.forEach { (groupKey, txList) ->
                        val parsedFirst = TransactionLabelParser.parse(txList.first().label)
                        val cleanLabel = parsedFirst.cleanLabel
                        val cardDigitsInGroup = parsedFirst.cardDigits

                        val isGroupExpanded = txList.size <= 1 ||
                            vmExpandedGroups.contains(groupKey) ||
                            vmExpandedGroups.contains(cleanLabel) ||
                            txList.any { vmExpandedTxIds.contains(it.id) }

                        if (isGroupExpanded) {
                            if (txList.size > 1) {
                                item(key = "header_expanded_$groupKey") {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.weight(1f, fill = false)
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.CallSplit,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = "Opérations détaillées : $cleanLabel (${txList.size})",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            TextButton(
                                                onClick = {
                                                    viewModel.collapseGroup(groupKey, cleanLabel, txList.map { it.id })
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Regrouper", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                            items(txList, key = { it.id }) { transaction ->
                                TransactionCard(
                                    transaction = transaction,
                                    suggestedCategory = categories.firstOrNull { it.id == transaction.categoryId },
                                    isReadOnly = false,
                                    activeProfileId = activeProfileId,
                                    onValidate = {
                                        if (transaction.categoryId != null) {
                                            viewModel.validateTransaction(transaction, transaction.categoryId!!)
                                        } else {
                                            selectedTxForCatEdit = transaction
                                        }
                                    },
                                    onToggleValidation = {
                                        if (transaction.categoryId == null && !transaction.isValidated) {
                                            selectedTxForCatEdit = transaction
                                        } else {
                                            viewModel.toggleValidationStatus(transaction)
                                        }
                                    },
                                    onChangeCategoryClicked = { selectedTxForCatEdit = transaction },
                                    onEditClicked = { transactionToEdit = transaction },
                                    onDeleteClicked = { transactionToDelete = transaction },
                                    onCardClicked = { digits ->
                                        cardToName = digits
                                    }
                                )
                            }
                        } else {
                            item(key = "group_$groupKey") {
                                GroupTransactionCard(
                                    label = cleanLabel,
                                    cardDigits = cardDigitsInGroup,
                                    transactions = txList,
                                    suggestedCategory = categories.firstOrNull { it.id == txList.firstOrNull { t -> t.categoryId != null }?.categoryId },
                                    isReadOnly = false,
                                    activeProfileId = activeProfileId,
                                    onChangeCategory = {
                                        groupTxForCatEdit = txList
                                    },
                                    onToggleValidationGroup = {
                                        val isAllVal = txList.all { it.isValidated }
                                        if (isAllVal) {
                                            txList.forEach { viewModel.toggleValidationStatus(it) }
                                        } else {
                                            val catId = txList.mapNotNull { it.categoryId }.firstOrNull()
                                            if (catId != null) {
                                                txList.forEach { viewModel.validateTransaction(it, catId) }
                                            } else {
                                                groupTxForCatEdit = txList
                                            }
                                        }
                                    },
                                    onExpand = {
                                        viewModel.expandGroup(groupKey, cleanLabel, txList.map { it.id })
                                    },
                                    onCardClicked = { digits ->
                                        cardToName = digits
                                    }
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

    selectedTxForCatEdit?.let { tx ->
        var showAddForm by remember(tx.id) { mutableStateOf(categories.isEmpty()) }
        var newCategoryName by remember(tx.id) { mutableStateOf("") }
        var estimatedBudgetStr by remember(tx.id) { mutableStateOf("") }
        var selectedCatType by remember(tx.id) {
            mutableStateOf(if (tx.isDebit) CategoryType.DEBIT else CategoryType.CREDIT)
        }
        var hasUserPickedType by remember(tx.id) { mutableStateOf(false) }
        val parsedTx = remember(tx.id) { TransactionLabelParser.parse(tx.label) }

        val cleanCatName = newCategoryName.trim()
        val parsedBudget = estimatedBudgetStr.replace(',', '.').toDoubleOrNull()
        val isBudgetValid = parsedBudget != null && parsedBudget > 0.0
        val isDuplicateCatName = categories.any { it.name.trim().equals(cleanCatName, ignoreCase = true) }
        val canCreateCat = cleanCatName.isNotBlank() && isBudgetValid && !isDuplicateCatName

        val sortedCategories = remember(categories) {
            categories.sortedWith(
                compareBy<Category> {
                    when (it.getCategoryType()) {
                        CategoryType.DEBIT -> 1
                        CategoryType.SAVINGS -> 2
                        CategoryType.CREDIT -> 3
                    }
                }.thenBy { it.name.lowercase().trim() }
            )
        }

        AlertDialog(
            onDismissRequest = { selectedTxForCatEdit = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Tag, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Choisir une catégorie")
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = parsedTx.cleanLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = formatFrenchDate(tx.date),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (tx.isDebit) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${if (tx.isDebit) "-" else "+"}${formatAmount(tx.amount)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (tx.isDebit) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    HorizontalDivider()

                    if (showAddForm) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Nouvelle catégorie :", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = newCategoryName,
                                    onValueChange = { typed ->
                                        newCategoryName = typed
                                        if (!hasUserPickedType && isLikelySavingsCategoryName(typed)) {
                                            selectedCatType = CategoryType.SAVINGS
                                        }
                                    },
                                    label = { Text("Nom (ex: Alimentation, Loyer, Épargne)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                    isError = isDuplicateCatName,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (isDuplicateCatName) {
                                    Text("Une catégorie avec ce nom existe déjà.", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = selectedCatType == CategoryType.DEBIT,
                                        onClick = {
                                            selectedCatType = CategoryType.DEBIT
                                            hasUserPickedType = true
                                        },
                                        label = { Text("Dépense", fontSize = 11.sp, maxLines = 1) }
                                    )
                                    FilterChip(
                                        selected = selectedCatType == CategoryType.SAVINGS,
                                        onClick = {
                                            selectedCatType = CategoryType.SAVINGS
                                            hasUserPickedType = true
                                        },
                                        label = { Text("Épargne", fontSize = 11.sp, maxLines = 1) }
                                    )
                                    FilterChip(
                                        selected = selectedCatType == CategoryType.CREDIT,
                                        onClick = {
                                            selectedCatType = CategoryType.CREDIT
                                            hasUserPickedType = true
                                        },
                                        label = { Text("Revenu", fontSize = 11.sp, maxLines = 1) }
                                    )
                                }

                                OutlinedTextField(
                                    value = estimatedBudgetStr,
                                    onValueChange = { estimatedBudgetStr = it },
                                    label = { Text("Budget estimé (€)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    isError = estimatedBudgetStr.isNotBlank() && !isBudgetValid,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (estimatedBudgetStr.isBlank() || !isBudgetValid) {
                                    Text("Le montant budgétisé est obligatoire (ex: 150).", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                                }

                                Button(
                                    onClick = {
                                        if (canCreateCat) {
                                            viewModel.addCategory(
                                                name = cleanCatName,
                                                estimatedBudget = parsedBudget!!,
                                                isDebitBudget = selectedCatType != CategoryType.CREDIT,
                                                categoryType = selectedCatType
                                            ) { created ->
                                                viewModel.validateTransaction(tx, created.id)
                                                selectedTxForCatEdit = null
                                            }
                                        }
                                    },
                                    enabled = canCreateCat,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Créer et valider")
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(sortedCategories, key = { it.id }) { cat ->
                                val isSelected = tx.categoryId == cat.id
                                val (badgeBg, badgeFg, catLabel) = when (cat.getCategoryType()) {
                                    CategoryType.DEBIT -> Triple(Color(0xFFFFEBEE), Color(0xFFC62828), "Dépense")
                                    CategoryType.SAVINGS -> Triple(Color(0xFFE3F2FD), Color(0xFF1565C0), "Épargne")
                                    CategoryType.CREDIT -> Triple(Color(0xFFE8F5E9), Color(0xFF2E7D32), "Revenu")
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.validateTransaction(tx, cat.id)
                                            selectedTxForCatEdit = null
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                cat.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                            )
                                            Surface(shape = RoundedCornerShape(6.dp), color = badgeBg) {
                                                Text(catLabel, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = badgeFg, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                            }
                                        }
                                        if (isSelected) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { showAddForm = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ajouter une catégorie")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedTxForCatEdit = null }) {
                    Text("Fermer")
                }
            }
        )
    }

    groupTxForCatEdit?.let { groupList ->
        val firstLabel = groupList.firstOrNull()?.label ?: ""
        val firstTx = groupList.firstOrNull()
        val cleanName = TransactionLabelParser.parse(firstLabel).cleanLabel
        val totalGroupAmount = groupList.sumOf { if (it.isDebit) -it.amount else it.amount }
        var showGroupAddForm by remember(cleanName) { mutableStateOf(categories.isEmpty()) }
        var newCategoryName by remember(cleanName) { mutableStateOf("") }
        var estimatedBudgetStr by remember(cleanName) { mutableStateOf("") }
        var selectedCatType by remember(cleanName) {
            mutableStateOf(if (firstTx == null || firstTx.isDebit) CategoryType.DEBIT else CategoryType.CREDIT)
        }
        var hasUserPickedType by remember(cleanName) { mutableStateOf(false) }

        val cleanCatName = newCategoryName.trim()
        val parsedBudget = estimatedBudgetStr.replace(',', '.').toDoubleOrNull()
        val isBudgetValid = parsedBudget != null && parsedBudget > 0.0
        val isDuplicateCatName = categories.any { it.name.trim().equals(cleanCatName, ignoreCase = true) }
        val canCreateCat = cleanCatName.isNotBlank() && isBudgetValid && !isDuplicateCatName

        val sortedCategories = remember(categories) {
            categories.sortedWith(
                compareBy<Category> {
                    when (it.getCategoryType()) {
                        CategoryType.DEBIT -> 1
                        CategoryType.SAVINGS -> 2
                        CategoryType.CREDIT -> 3
                    }
                }.thenBy { it.name.lowercase().trim() }
            )
        }

        AlertDialog(
            onDismissRequest = { groupTxForCatEdit = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Tag, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Catégoriser le groupe")
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = cleanName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${groupList.size} transactions regroupées",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (totalGroupAmount < 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${if (totalGroupAmount < 0) "" else "+"}${formatAmount(kotlin.math.abs(totalGroupAmount))}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (totalGroupAmount < 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    HorizontalDivider()

                    if (showGroupAddForm) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Nouvelle catégorie :", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = newCategoryName,
                                    onValueChange = { typed ->
                                        newCategoryName = typed
                                        if (!hasUserPickedType && isLikelySavingsCategoryName(typed)) {
                                            selectedCatType = CategoryType.SAVINGS
                                        }
                                    },
                                    label = { Text("Nom (ex: Alimentation, Loyer, Épargne)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                    isError = isDuplicateCatName,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (isDuplicateCatName) {
                                    Text("Une catégorie avec ce nom existe déjà.", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = selectedCatType == CategoryType.DEBIT,
                                        onClick = {
                                            selectedCatType = CategoryType.DEBIT
                                            hasUserPickedType = true
                                        },
                                        label = { Text("Dépense", fontSize = 11.sp, maxLines = 1) }
                                    )
                                    FilterChip(
                                        selected = selectedCatType == CategoryType.SAVINGS,
                                        onClick = {
                                            selectedCatType = CategoryType.SAVINGS
                                            hasUserPickedType = true
                                        },
                                        label = { Text("Épargne", fontSize = 11.sp, maxLines = 1) }
                                    )
                                    FilterChip(
                                        selected = selectedCatType == CategoryType.CREDIT,
                                        onClick = {
                                            selectedCatType = CategoryType.CREDIT
                                            hasUserPickedType = true
                                        },
                                        label = { Text("Revenu", fontSize = 11.sp, maxLines = 1) }
                                    )
                                }

                                OutlinedTextField(
                                    value = estimatedBudgetStr,
                                    onValueChange = { estimatedBudgetStr = it },
                                    label = { Text("Budget estimé (€)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    isError = estimatedBudgetStr.isNotBlank() && !isBudgetValid,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (estimatedBudgetStr.isBlank() || !isBudgetValid) {
                                    Text("Le montant budgétisé est obligatoire (ex: 150).", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                                }

                                Button(
                                    onClick = {
                                        if (canCreateCat) {
                                            viewModel.addCategory(
                                                name = cleanCatName,
                                                estimatedBudget = parsedBudget!!,
                                                isDebitBudget = selectedCatType != CategoryType.CREDIT,
                                                categoryType = selectedCatType
                                            ) { created ->
                                                groupList.forEach { tx ->
                                                    viewModel.validateTransaction(tx, created.id)
                                                }
                                                groupTxForCatEdit = null
                                            }
                                        }
                                    },
                                    enabled = canCreateCat,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Créer et valider le groupe")
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(sortedCategories, key = { it.id }) { cat ->
                                val isSelected = groupList.isNotEmpty() && groupList.all { it.categoryId == cat.id }
                                val (badgeBg, badgeFg, catLabel) = when (cat.getCategoryType()) {
                                    CategoryType.DEBIT -> Triple(Color(0xFFFFEBEE), Color(0xFFC62828), "Dépense")
                                    CategoryType.SAVINGS -> Triple(Color(0xFFE3F2FD), Color(0xFF1565C0), "Épargne")
                                    CategoryType.CREDIT -> Triple(Color(0xFFE8F5E9), Color(0xFF2E7D32), "Revenu")
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            groupList.forEach { tx ->
                                                viewModel.validateTransaction(tx, cat.id)
                                            }
                                            groupTxForCatEdit = null
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                cat.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                            )
                                            Surface(shape = RoundedCornerShape(6.dp), color = badgeBg) {
                                                Text(catLabel, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = badgeFg, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                            }
                                        }
                                        if (isSelected) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { showGroupAddForm = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ajouter une catégorie")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { groupTxForCatEdit = null }) {
                    Text("Annuler")
                }
            }
        )
    }

    groupToSplit?.let { info ->
        AlertDialog(
            onDismissRequest = { groupToSplit = null },
            icon = { Icon(Icons.AutoMirrored.Filled.CallSplit, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Détailler les opérations ?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Vous allez séparer les ${info.txList.size} opérations de « ${info.cleanLabel} » pour pouvoir les traiter et les catégoriser individuellement.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider()
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(info.txList, key = { it.id }) { tx ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Prélevé : ${formatFrenchDate(tx.date)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    val amountColor = if (tx.isDebit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    Text("${if (tx.isDebit) "-" else "+"}${formatAmount(tx.amount)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = amountColor)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.expandGroup(info.groupKey, info.cleanLabel, info.txList.map { it.id })
                        groupToSplit = null
                    }
                ) {
                    Text("Confirmer le dégroupage")
                }
            },
            dismissButton = {
                TextButton(onClick = { groupToSplit = null }) {
                    Text("Retour / Annuler")
                }
            }
        )
    }

    if (cardToName != null) {
        val digits = cardToName!!
        val context = LocalContext.current
        var customName by remember(digits) { mutableStateOf(CardManager.getCardName(context, activeProfileId ?: 0, digits) ?: "") }

        AlertDialog(
            onDismissRequest = { cardToName = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.CreditCard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Nommer la carte (CB *${digits})")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Donnez un nom court à cette carte bancaire pour la reconnaître facilement dans vos transactions :",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("Nom de la carte (ex: Carte Perso, Carte Boursorama)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        CardManager.setCardName(context, activeProfileId ?: 0, digits, customName)
                        cardNameUpdateTrigger++
                        cardToName = null
                    }
                ) {
                    Text("Enregistrer")
                }
            },
            dismissButton = {
                TextButton(onClick = { cardToName = null }) {
                    Text("Annuler")
                }
            }
        )
    }

    if (showCustomMonthDialog) {
        val cal = java.util.Calendar.getInstance()
        var selMonth by remember { mutableStateOf(cal.get(java.util.Calendar.MONTH) + 1) }
        var selYear by remember { mutableStateOf(cal.get(java.util.Calendar.YEAR)) }

        AlertDialog(
            onDismissRequest = { showCustomMonthDialog = false },
            title = { Text("Sélectionner une période") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Choisissez le mois et l'année pour consulter un historique.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    MonthYearPicker(
                        selectedMonth = selMonth,
                        selectedYear = selYear,
                        onMonthSelected = { selMonth = it },
                        onYearSelected = { selYear = it }
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val chosenKey = "%04d-%02d".format(selYear, selMonth)
                    viewModel.setSelectedMonth(chosenKey)
                    showCustomMonthDialog = false
                }) {
                    Text("Valider")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomMonthDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }

    if (showMonthValidationWizard) {
        MonthValidationWizardDialog(
            monthKey = currentMonth,
            categories = categories,
            monthTransactions = monthTxAll,
            accounts = accounts,
            goals = goals,
            safetyMargin = activeProfile?.safetyMargin ?: 0.0,
            profileName = activeProfile?.name,
            enableSavings = activeProfile?.enableSavings ?: true,
            enableGoals = activeProfile?.isGoalsEnabled ?: true,
            profileViewModel = profileViewModel,
            driveBackupViewModel = driveBackupViewModel,
            activeProfileId = activeProfileId ?: 0,
            onUpdateTransactionCategory = { tx, catId ->
                viewModel.updateTransactionCategory(tx, catId)
            },
            onValidateMonth = {
                viewModel.validateMonth(currentMonth)
                driveBackupViewModel?.triggerPostValidationBackup(activeProfileId ?: 0, currentMonth)
                showMonthValidationWizard = false
            },
            onDismiss = { showMonthValidationWizard = false }
        )
    }

    if (showAccountsUpdateDialog) {
        QuickUpdateAccountsDialog(
            accounts = accounts,
            profileViewModel = profileViewModel,
            onDismiss = { showAccountsUpdateDialog = false }
        )
    }

    if (showDeleteMonthConfirm && monthTxAll.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showDeleteMonthConfirm = false },
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Supprimer ${formatMonthLabel(currentMonth)} ?") },
            text = {
                Text("Les ${monthTxAll.size} opération(s) de ${formatMonthLabel(currentMonth)} seront définitivement supprimées. Vous pourrez réimporter un relevé librement.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val monthToDelete = currentMonth
                        showDeleteMonthConfirm = false
                        viewModel.deleteMostRecentMonthTransactions(monthToDelete)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Supprimer", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteMonthConfirm = false }) {
                    Text("Annuler")
                }
            }
        )
    }

    transactionToEdit?.let { tx ->
        val originMonth = remember(tx.id) { tx.importedAtMonth.ifBlank { currentMonth } }
        val prevOriginMonth = remember(originMonth) { getPreviousMonthKey(originMonth) }
        val nextOriginMonth = remember(originMonth) { getNextMonthKey(originMonth) }
        var editLabel by remember(tx.id) { mutableStateOf(tx.label) }
        var editDate by remember(tx.id) { mutableStateOf(tx.date) }
        var editBudgetMonth by remember(tx.id) { mutableStateOf(originMonth) }
        var editAmountStr by remember(tx.id) { mutableStateOf(tx.amount.toString()) }
        var editIsDebit by remember(tx.id) { mutableStateOf(tx.isDebit) }

        AlertDialog(
            onDismissRequest = { transactionToEdit = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Modifier l'opération")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = editLabel,
                        onValueChange = { editLabel = it },
                        label = { Text("Libellé") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editDate,
                        onValueChange = { newValue ->
                            editDate = newValue
                            val parsedMonth = extractYearMonthFromDate(newValue)
                            if (parsedMonth != null) {
                                editBudgetMonth = parsedMonth
                            }
                        },
                        label = { Text("Date (ex: 2026-03-30)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Mois budgétaire",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            formatMonthLabel(editBudgetMonth),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(prevOriginMonth, originMonth, nextOriginMonth).forEach { mKey ->
                            val selected = editBudgetMonth == mKey
                            FilterChip(
                                selected = selected,
                                onClick = { editBudgetMonth = mKey },
                                label = {
                                    Text(
                                        formatShortMonthLabel(mKey, includeYear = true),
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("edit_tx_month_chip_$mKey")
                            )
                        }
                    }
                    OutlinedTextField(
                        value = editAmountStr,
                        onValueChange = { editAmountStr = it },
                        label = { Text("Montant (€)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = editIsDebit,
                            onClick = { editIsDebit = true },
                            label = { Text("Débit (-)", color = if (editIsDebit) MaterialTheme.colorScheme.error else Color.Unspecified) }
                        )
                        FilterChip(
                            selected = !editIsDebit,
                            onClick = { editIsDebit = false },
                            label = { Text("Crédit (+)", color = if (!editIsDebit) MaterialTheme.colorScheme.primary else Color.Unspecified) }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = editAmountStr.replace(',', '.').toDoubleOrNull() ?: 0.0
                        if (editLabel.isNotBlank()) {
                            viewModel.updateTransactionDetails(
                                transaction = tx,
                                newLabel = editLabel.trim(),
                                newDate = editDate.trim(),
                                newAmount = amt,
                                isDebit = editIsDebit,
                                newBudgetMonth = editBudgetMonth
                            )
                            transactionToEdit = null
                        }
                    },
                    enabled = editLabel.isNotBlank(),
                    modifier = Modifier.testTag("edit_tx_save_button")
                ) {
                    Text("Enregistrer")
                }
            },
            dismissButton = {
                TextButton(onClick = { transactionToEdit = null }) {
                    Text("Annuler")
                }
            }
        )
    }

    transactionToDelete?.let { tx ->
        AlertDialog(
            onDismissRequest = { transactionToDelete = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Supprimer la transaction ?") },
            text = { Text("Voulez-vous supprimer définitivement la transaction '${tx.label}' du ${tx.date} (${formatAmount(tx.amount)}) ?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSingleTransaction(tx.id)
                        transactionToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Supprimer", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { transactionToDelete = null }) {
                    Text("Annuler")
                }
            }
        )
    }
}
}

@Composable
fun CategoryGaugeCard(
    categoryName: String,
    netAmount: Double,
    maxAmount: Double,
    debitsSum: Double,
    creditsSum: Double,
    isDebit: Boolean,
    onClick: (() -> Unit)? = null
) {
    val progress = if (maxAmount > 0) (netAmount / maxAmount).toFloat().coerceIn(0.02f, 1f) else 0f
    val barColor = if (isDebit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val trackColor = if (isDebit) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = categoryName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (onClick != null) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = formatAmount(netAmount),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = barColor
                )
            }

            if (debitsSum > 0 && creditsSum > 0) {
                Text(
                    text = "Débits: ${formatAmount(debitsSum)}  •  Crédits: ${formatAmount(creditsSum)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Proportional Gauge Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(trackColor)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction = progress)
                        .clip(CircleShape)
                        .background(barColor)
                )
            }
        }
    }
}

@Composable
fun AnnualCalendarDialog(
    initialYear: Int,
    currentMonth: String,
    activeCurrentCalendarMonth: String,
    attentionMonths: Set<String>,
    allTransactions: List<BankTransaction>,
    onMonthSelected: (String) -> Unit,
    onCustomMonthClick: () -> Unit,
    onDismiss: () -> Unit
) {
    var displayedYear by remember { mutableIntStateOf(initialYear) }
    val monthNames = listOf("Janvier", "Février", "Mars", "Avril", "Mai", "Juin", "Juillet", "Août", "Septembre", "Octobre", "Novembre", "Décembre")
    val incomePalette = routineSectionPalette(RoutineSectionKind.INCOME)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { displayedYear-- }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Année précédente")
                }
                Text("Année $displayedYear", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                IconButton(onClick = { displayedYear++ }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Année suivante")
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (row in 0..3) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (col in 0..2) {
                                val monthIndex = row * 3 + col + 1
                                val monthKey = "%04d-%02d".format(displayedYear, monthIndex)
                                val monthName = monthNames[monthIndex - 1]

                                val monthTxs = allTransactions.filter { it.importedAtMonth == monthKey }
                                val txCount = monthTxs.size
                                val pendingInMonth = monthTxs.count { !it.isValidated }
                                val isSelected = (monthKey == currentMonth)
                                val isUnelapsed = monthKey >= activeCurrentCalendarMonth
                                val isUpToDate = !isUnelapsed && txCount > 0 && pendingInMonth == 0
                                val isPending = !isUnelapsed && txCount > 0 && pendingInMonth > 0
                                val needsAttention = monthKey in attentionMonths

                                val containerColor = when {
                                    isSelected -> MaterialTheme.colorScheme.primaryContainer
                                    isUpToDate -> incomePalette.chipBackground
                                    isPending -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                                    needsAttention -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                                    isUnelapsed && txCount > 0 -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                }

                                val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent

                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(72.dp)
                                        .clickable { onMonthSelected(monthKey) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = containerColor,
                                    border = if (isSelected) BorderStroke(2.dp, borderColor) else null
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        if (needsAttention) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(6.dp)
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFEF4444))
                                            )
                                        }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = monthName,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                                                maxLines = 1,
                                                fontSize = 11.sp,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            when {
                                                isUpToDate -> {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        Icon(
                                                            Icons.Default.CheckCircle,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(12.dp),
                                                            tint = incomePalette.accent
                                                        )
                                                        Text(
                                                            "À jour",
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = incomePalette.accent
                                                        )
                                                    }
                                                }
                                                isPending -> {
                                                    Text(
                                                        "$pendingInMonth en att.",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFFE65100)
                                                    )
                                                }
                                                needsAttention -> {
                                                    Text(
                                                        "À importer",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.error
                                                    )
                                                }
                                                isUnelapsed && txCount > 0 -> {
                                                    Text(
                                                        "$txCount op.",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.secondary
                                                    )
                                                }
                                                isUnelapsed -> {
                                                    Text(
                                                        "En cours",
                                                        fontSize = 10.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                                    )
                                                }
                                                else -> {
                                                    Text(
                                                        "Vide",
                                                        fontSize = 10.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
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

                TextButton(
                    onClick = onCustomMonthClick,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Saisir un autre mois...", fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fermer")
            }
        }
    )
}

@Composable
fun CategoryTransactionsDialog(
    categoryName: String,
    netAmount: Double,
    isDebit: Boolean,
    accentColor: Color? = null,
    transactions: List<BankTransaction>,
    isReadOnly: Boolean = false,
    onEditTransaction: (BankTransaction) -> Unit = {},
    onChangeCategoryTransaction: (BankTransaction) -> Unit = {},
    onDeleteTransaction: ((BankTransaction) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(categoryName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                val sign = if (isDebit) "-" else "+"
                val color = accentColor ?: if (isDebit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                Text("Total : $sign${formatAmount(netAmount)} (${transactions.size} op)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = color)
            }
        },
        text = {
            if (transactions.isEmpty()) {
                Text("Aucune transaction trouvée pour cette catégorie.", style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(transactions, key = { it.id }) { tx ->
                        val parsed = remember(tx.label) { TransactionLabelParser.parse(tx.label) }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = parsed.cleanLabel,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            if (parsed.paymentType != null) {
                                                val pTypeLabel = when (parsed.paymentType) {
                                                    "Virement instantané" -> "⚡ Vir. Inst."
                                                    "Virement" -> "🏦 Vir."
                                                    "Prélèvement" -> "🧾 Prlev."
                                                    "Carte" -> "💳 Carte"
                                                    else -> parsed.paymentType
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                                ) {
                                                    Text(pTypeLabel!!, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                                }
                                            }
                                            val dateMonth = extractYearMonthFromDate(tx.date)
                                            val isShiftedMonth = dateMonth != null && tx.importedAtMonth.isNotBlank() && dateMonth != tx.importedAtMonth
                                            val dateText = if (parsed.purchaseDate != null) {
                                                "Dépense : ${formatFrenchDate(parsed.purchaseDate!!, tx.date)} (Prélevé : ${formatFrenchDate(tx.date)})"
                                            } else {
                                                "Prélevé : ${formatFrenchDate(tx.date)}"
                                            }
                                            Text(dateText, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            if (isShiftedMonth) {
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = MaterialTheme.colorScheme.secondaryContainer
                                                ) {
                                                    Text(
                                                        "Décalé",
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    val amountColor = if (tx.isDebit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    Text(
                                        "${if (tx.isDebit) "-" else "+"}${formatAmount(tx.amount)}",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                        color = amountColor
                                    )
                                }

                                if (!isReadOnly) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = {
                                                onDismiss()
                                                onChangeCategoryTransaction(tx)
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Icon(Icons.Default.Tag, contentDescription = null, modifier = Modifier.size(12.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Catégorie", fontSize = 11.sp)
                                        }
                                        TextButton(
                                            onClick = {
                                                onDismiss()
                                                onEditTransaction(tx)
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(12.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Modifier", fontSize = 11.sp)
                                        }
                                        if (onDeleteTransaction != null) {
                                            IconButton(
                                                onClick = {
                                                    onDismiss()
                                                    onDeleteTransaction(tx)
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = "Supprimer l'opération",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(16.dp)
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
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Fermer")
            }
        }
    )
}

@Composable
fun TransactionCard(
    transaction: BankTransaction,
    suggestedCategory: Category?,
    isReadOnly: Boolean = false,
    activeProfileId: Int? = null,
    onValidate: () -> Unit,
    onToggleValidation: () -> Unit,
    onChangeCategoryClicked: () -> Unit,
    onEditClicked: () -> Unit = {},
    onDeleteClicked: () -> Unit = {},
    onCardClicked: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val parsedInfo = remember(transaction.label) { TransactionLabelParser.parse(transaction.label) }

    val cardBgColor by animateColorAsState(
        targetValue = if (transaction.isValidated) {
            Color(0xFFE8F5E9)
        } else {
            MaterialTheme.colorScheme.surface
        },
        label = "cardBgColor"
    )

    val cardBorderColor by animateColorAsState(
        targetValue = if (transaction.isValidated) {
            Color(0xAAB2DFDB)
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        label = "cardBorderColor"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardBgColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (transaction.isValidated) 0.dp else 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, cardBorderColor, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.clickable(enabled = !isReadOnly) { onChangeCategoryClicked() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Tag,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = suggestedCategory?.name ?: "Non catégorisé",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        if (!isReadOnly) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
                            )
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = if (transaction.isValidated) Color(0xFFC8E6C9) else MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            if (transaction.isValidated) Icons.Default.CheckCircle else Icons.Default.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = if (transaction.isValidated) Color(0xFF1B5E20) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (transaction.isValidated) "Validée" else "En attente",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (transaction.isValidated) Color(0xFF1B5E20) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = parsedInfo.cleanLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val amountColor = if (transaction.isDebit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                val sign = if (transaction.isDebit) "-" else "+"
                Text(
                    text = "$sign${formatAmount(transaction.amount)}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = amountColor
                )
            }

            // All Metadata Tiles (Uniform color & expressive emojis)
            val tileBgColor = MaterialTheme.colorScheme.surfaceContainerHigh
            val tileTextColor = MaterialTheme.colorScheme.onSurfaceVariant

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val txDateMonth = extractYearMonthFromDate(transaction.date)
                if (txDateMonth != null && transaction.importedAtMonth.isNotBlank() && txDateMonth != transaction.importedAtMonth) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "Décalé",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if (parsedInfo.paymentType != null && !(parsedInfo.paymentType == "Carte" && parsedInfo.cardDigits != null)) {
                    val pText = when (parsedInfo.paymentType) {
                        "Virement instantané" -> "⚡ Vir. Instant"
                        "Virement" -> "🏦 Virement"
                        "Prélèvement" -> "🧾 Prélèvement"
                        "Carte" -> "💳 Carte"
                        "Chèque" -> "📄 Chèque"
                        else -> parsedInfo.paymentType!!
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = tileBgColor
                    ) {
                        Text(
                            text = pText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = tileTextColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if (parsedInfo.cardDigits != null) {
                    val customCardName = CardManager.getCardName(context, activeProfileId ?: 0, parsedInfo.cardDigits!!)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = tileBgColor,
                        modifier = Modifier.clickable(enabled = !isReadOnly) { onCardClicked(parsedInfo.cardDigits!!) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (customCardName != null) "💳 $customCardName" else "💳 CB *${parsedInfo.cardDigits}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = tileTextColor
                            )
                            if (!isReadOnly && customCardName == null) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(10.dp), tint = tileTextColor)
                            }
                        }
                    }
                }

                if (parsedInfo.purchaseDate != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = tileBgColor
                    ) {
                        Text(
                            text = "🛒 ${formatFrenchDate(parsedInfo.purchaseDate!!, transaction.date)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = tileTextColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = tileBgColor
                ) {
                    Text(
                        text = "🏦 ${formatFrenchDate(transaction.date)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = tileTextColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (!isReadOnly) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDeleteClicked,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Supprimer la transaction",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }

                    OutlinedButton(
                        onClick = onEditClicked,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Modifier", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1)
                    }

                    val isCategorized = suggestedCategory != null
                    val btnLabel = when {
                        transaction.isValidated -> "Validée"
                        !isCategorized -> "Catégoriser"
                        else -> "Valider"
                    }
                    val btnIcon = when {
                        transaction.isValidated -> Icons.Default.CheckCircle
                        !isCategorized -> Icons.Default.Tag
                        else -> Icons.Default.Check
                    }

                    Button(
                        onClick = {
                            if (transaction.isValidated || isCategorized) {
                                onToggleValidation()
                            } else {
                                onChangeCategoryClicked()
                            }
                        },
                        modifier = Modifier
                            .weight(1.3f)
                            .height(42.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (transaction.isValidated) Color(0xFF2E7D32) else MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            btnIcon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = btnLabel,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GroupTransactionCard(
    label: String,
    cardDigits: String? = null,
    transactions: List<BankTransaction>,
    suggestedCategory: Category?,
    isReadOnly: Boolean = false,
    activeProfileId: Int? = null,
    onChangeCategory: () -> Unit,
    onToggleValidationGroup: () -> Unit,
    onExpand: () -> Unit,
    onCardClicked: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val customCardName = remember(cardDigits) {
        if (cardDigits != null) CardManager.getCardName(context, activeProfileId ?: 0, cardDigits) else null
    }

    val isAllValidated = transactions.all { it.isValidated }
    val cardBgColor by animateColorAsState(
        targetValue = if (isAllValidated) Color(0xFFE8F5E9) else MaterialTheme.colorScheme.surface,
        label = "groupBgColor"
    )

    val cardBorderColor by animateColorAsState(
        targetValue = if (isAllValidated) Color(0xAAB2DFDB) else MaterialTheme.colorScheme.outlineVariant,
        label = "groupBorderColor"
    )

    val parsedGroup = remember(transactions) { transactions.map { TransactionLabelParser.parse(it.label) } }
    val paymentTypesInGroup = remember(parsedGroup) { parsedGroup.mapNotNull { it.paymentType }.distinct() }
    val effectivePaymentTypes = remember(paymentTypesInGroup, cardDigits) {
        if (cardDigits != null) paymentTypesInGroup.filter { it != "Carte" } else paymentTypesInGroup
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardBgColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isAllValidated) 0.dp else 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, cardBorderColor, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: Category (top left) + Status (top right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.clickable(enabled = !isReadOnly) { onChangeCategory() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Tag,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = suggestedCategory?.name ?: "Non catégorisé",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        if (!isReadOnly) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
                            )
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = if (isAllValidated) Color(0xFFC8E6C9) else MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            if (isAllValidated) Icons.Default.CheckCircle else Icons.Default.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = if (isAllValidated) Color(0xFF1B5E20) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (isAllValidated) "Validée" else "En attente",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isAllValidated) Color(0xFF1B5E20) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Middle: Name + Count (left) & Total Amount (right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "${transactions.size}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                val totalAmount = transactions.sumOf { if (it.isDebit) -it.amount else it.amount }
                val amountColor = if (totalAmount < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                Text(
                    text = "${if (totalAmount < 0) "-" else "+"}${formatAmount(kotlin.math.abs(totalAmount))}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = amountColor
                )
            }

            // Payment types & Card badges if present (Uniform color)
            val groupTileBgColor = MaterialTheme.colorScheme.surfaceContainerHigh
            val groupTileTextColor = MaterialTheme.colorScheme.onSurfaceVariant
            if (effectivePaymentTypes.isNotEmpty() || cardDigits != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    effectivePaymentTypes.forEach { pType ->
                        val pText = when (pType) {
                            "Virement instantané" -> "⚡ Vir. Instant"
                            "Virement" -> "🏦 Virement"
                            "Prélèvement" -> "🧾 Prélèvement"
                            "Carte" -> "💳 Carte"
                            "Chèque" -> "📄 Chèque"
                            else -> pType
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = groupTileBgColor
                        ) {
                            Text(
                                text = pText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = groupTileTextColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (cardDigits != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = groupTileBgColor,
                            modifier = Modifier.clickable(enabled = !isReadOnly && onCardClicked != null) { onCardClicked?.invoke(cardDigits) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (customCardName != null) "💳 $customCardName" else "💳 CB *$cardDigits",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = groupTileTextColor
                                )
                                if (!isReadOnly && customCardName == null) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(10.dp), tint = groupTileTextColor)
                                }
                            }
                        }
                    }
                }
            }

            // Transaction Dates & Sum Breakdown
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onExpand() }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    transactions.take(5).forEach { tx ->
                        val txParsed = TransactionLabelParser.parse(tx.label)
                        val displayDate = txParsed.purchaseDate ?: tx.date
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val dateEmoji = if (txParsed.purchaseDate != null) "🛒" else "🏦"
                            Text(
                                text = "$dateEmoji ${formatFrenchDate(displayDate, tx.date)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                            val txAmountColor = if (tx.isDebit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            Text(
                                text = "${if (tx.isDebit) "-" else "+"}${formatAmount(tx.amount)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = txAmountColor
                            )
                        }
                    }
                    if (transactions.size > 5) {
                        Text(
                            text = "+ ${transactions.size - 5} autres opérations...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!isReadOnly) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onExpand,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.CallSplit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Détailler", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1)
                    }

                    val isCategorized = suggestedCategory != null
                    val btnLabel = when {
                        isAllValidated -> "Validée"
                        !isCategorized -> "Catégoriser"
                        else -> "Valider"
                    }
                    val btnIcon = when {
                        isAllValidated -> Icons.Default.CheckCircle
                        !isCategorized -> Icons.Default.Tag
                        else -> Icons.Default.Check
                    }

                    Button(
                        onClick = {
                            if (isAllValidated || isCategorized) {
                                onToggleValidationGroup()
                            } else {
                                onChangeCategory()
                            }
                        },
                        modifier = Modifier
                            .weight(1.3f)
                            .height(42.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isAllValidated) Color(0xFF2E7D32) else MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            btnIcon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = btnLabel,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                }
            } else {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                OutlinedButton(
                    onClick = onExpand,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.CallSplit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Détailler les ${transactions.size} opérations", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
            }
        }
    }
}

fun getNextMonthStartDate(monthKey: String): String {
    val parts = monthKey.split("-")
    if (parts.size != 2) return ""
    var year = parts[0].toIntOrNull() ?: return ""
    var month = parts[1].toIntOrNull() ?: return ""
    if (month == 12) {
        year += 1
        month = 1
    } else {
        month += 1
    }
    return "%04d-%02d-01".format(year, month)
}

fun formatDisplayDate(dateStr: String): String {
    return try {
        val parts = dateStr.split("-")
        if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else dateStr
    } catch (e: Exception) {
        dateStr
    }
}

@Composable
fun SavingsAccountsMonthStatusCard(
    monthKey: String,
    accounts: List<Account>,
    accountHistory: List<AccountHistory>,
    isReadOnly: Boolean = false,
    onUpdateAccountsClicked: () -> Unit
) {
    val nextMonthStartIso = remember(monthKey) { getNextMonthStartDate(monthKey) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.AccountBalance,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Mise à jour des comptes épargne",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (!isReadOnly) {
                    TextButton(
                        onClick = onUpdateAccountsClicked,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Mettre à jour", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (accounts.isEmpty()) {
                Text(
                    text = "Aucun compte épargne enregistré.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    accounts.forEach { acc ->
                        val historyForAcc = accountHistory.filter { it.accountId == acc.id }
                        val latestHistoryDate = historyForAcc.map { it.date }.maxOrNull()
                        val isUpdatedAfterMonth = latestHistoryDate != null && latestHistoryDate >= nextMonthStartIso

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = acc.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (latestHistoryDate != null) "Dernière MAJ : ${formatDisplayDate(latestHistoryDate)}" else "Pas encore mis à jour",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = if (isUpdatedAfterMonth) Color(0xFFE8F5E9) else Color(0xFFFFF3E0),
                                border = BorderStroke(1.dp, if (isUpdatedAfterMonth) Color(0xFF2E7D32) else Color(0xFFE65100))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isUpdatedAfterMonth) Icons.Default.CheckCircle else Icons.Default.Warning,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp),
                                        tint = if (isUpdatedAfterMonth) Color(0xFF2E7D32) else Color(0xFFE65100)
                                    )
                                    Text(
                                        text = if (isUpdatedAfterMonth) "À jour ✓" else "À mettre à jour ⚠️",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isUpdatedAfterMonth) Color(0xFF2E7D32) else Color(0xFFE65100)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickUpdateAccountsDialog(
    accounts: List<Account>,
    profileViewModel: ProfileViewModel?,
    onDismiss: () -> Unit
) {
    var accountBalances by remember(accounts) {
        mutableStateOf(accounts.associate { it.id to (it.balance.let { b -> if (b % 1.0 == 0.0) b.toInt().toString() else "%.2f".format(Locale.US, b) }) })
    }
    var isCreatingAccount by remember { mutableStateOf(false) }
    var accountBeingEdited by remember { mutableStateOf<Account?>(null) }
    var accountPendingDelete by remember { mutableStateOf<Account?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Mise à jour des soldes d'épargne",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { isCreatingAccount = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "Ajouter un compte",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Mettez à jour les soldes actuels de vos comptes, ajoutez ou modifiez-les. La date de mise à jour sera enregistrée à aujourd'hui.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (accounts.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Aucun compte épargne enregistré.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { isCreatingAccount = true },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Ajouter un compte")
                        }
                    }
                } else {
                    accounts.forEach { acc ->
                        val currentVal = accountBalances[acc.id] ?: ""
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            OutlinedTextField(
                                value = currentVal,
                                onValueChange = { newVal -> accountBalances = accountBalances.toMutableMap().apply { put(acc.id, newVal) } },
                                label = { Text(acc.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                suffix = { Text("€") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { accountBeingEdited = acc },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Modifier",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { accountPendingDelete = acc },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Supprimer",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                accounts.forEach { acc ->
                    val strVal = accountBalances[acc.id]
                    val newBal = strVal?.replace(",", ".")?.toDoubleOrNull()
                    if (newBal != null) {
                        profileViewModel?.upsertAccount(acc.copy(balance = newBal), todayStr)
                    }
                }
                onDismiss()
            }) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )

    if (isCreatingAccount) {
        AccountEditorDialog(
            accountToEdit = null,
            showRecordDate = true,
            onDismiss = { isCreatingAccount = false },
            onSave = { newAcc, dateIso ->
                profileViewModel?.upsertAccount(newAcc, dateIso)
                isCreatingAccount = false
            }
        )
    }

    if (accountBeingEdited != null) {
        AccountEditorDialog(
            accountToEdit = accountBeingEdited,
            showRecordDate = true,
            onDismiss = { accountBeingEdited = null },
            onSave = { updatedAcc, dateIso ->
                profileViewModel?.upsertAccount(updatedAcc, dateIso)
                accountBeingEdited = null
            },
            onDelete = {
                val toDelete = accountBeingEdited
                accountBeingEdited = null
                if (toDelete != null) {
                    profileViewModel?.deleteAccount(toDelete.id)
                }
            }
        )
    }

    if (accountPendingDelete != null) {
        AlertDialog(
            onDismissRequest = { accountPendingDelete = null },
            title = { Text("Supprimer le compte d'épargne ?") },
            text = { Text("Voulez-vous vraiment supprimer « ${accountPendingDelete?.name} » et tout son historique ?") },
            confirmButton = {
                Button(
                    onClick = {
                        accountPendingDelete?.let { profileViewModel?.deleteAccount(it.id) }
                        accountPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Supprimer")
                }
            },
            dismissButton = {
                TextButton(onClick = { accountPendingDelete = null }) {
                    Text("Annuler")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthValidationWizardDialog(
    monthKey: String,
    categories: List<Category>,
    monthTransactions: List<BankTransaction>,
    accounts: List<Account>,
    goals: List<ProjectGoal>,
    safetyMargin: Double,
    profileName: String? = null,
    enableSavings: Boolean = true,
    enableGoals: Boolean = true,
    profileViewModel: ProfileViewModel?,
    driveBackupViewModel: GoogleDriveBackupViewModel? = null,
    activeProfileId: Int = 0,
    onUpdateTransactionCategory: ((BankTransaction, Int) -> Unit)? = null,
    onValidateMonth: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val useSavings = enableSavings
    val useGoals = enableSavings && enableGoals
    val activeSteps = remember(useSavings, useGoals) {
        buildList {
            add(1)
            if (useSavings) add(2)
            if (useGoals) add(3)
            add(4)
        }
    }
    var stepIndex by remember(activeSteps) { mutableIntStateOf(0) }
    val safeStepIndex = stepIndex.coerceIn(0, activeSteps.lastIndex)
    val currentStep = activeSteps[safeStepIndex]
    val totalSteps = activeSteps.size
    val displayStepNumber = safeStepIndex + 1
    var selectedCategoryForDetail by remember { mutableStateOf<Category?>(null) }

    var accountTranchesMap by remember(accounts) {
        mutableStateOf(accounts.associate { it.id to it.getTranches() })
    }

    var trancheInputMap by remember(accounts) {
        val initialInputs = mutableMapOf<Pair<Int, String>, String>()
        accounts.forEach { acc ->
            acc.getTranches().forEach { tr ->
                initialInputs[acc.id to tr.id] = if (tr.amount > 0) {
                    if (tr.amount % 1.0 == 0.0) tr.amount.toInt().toString() else "%.2f".format(Locale.US, tr.amount)
                } else ""
            }
        }
        mutableStateOf<Map<Pair<Int, String>, String>>(initialInputs)
    }

    var editingGoalForDate by remember { mutableStateOf<ProjectGoal?>(null) }
    var editingGoalForAmount by remember { mutableStateOf<ProjectGoal?>(null) }
    val monthlyLivingExpenses = remember(categories) {
        categories.filter { it.isDebitCategory() }.sumOf { it.estimatedBudget }
    }

    var isCreatingAccount by remember { mutableStateOf(false) }
    var accountBeingEdited by remember { mutableStateOf<Account?>(null) }
    var accountPendingDelete by remember { mutableStateOf<Account?>(null) }
    var manuallySavedAccountIds by remember { mutableStateOf<Set<Int>>(emptySet()) }

    var isCreatingGoal by remember { mutableStateOf(false) }
    var editingGoalInDialog by remember { mutableStateOf<ProjectGoal?>(null) }
    var goalPendingDelete by remember { mutableStateOf<ProjectGoal?>(null) }

    val sortedGoals = remember(goals) {
        goals.sortedWith(Comparator { g1, g2 ->
            val isCushion1 = isSecurityCushionGoal(g1)
            val isCushion2 = isSecurityCushionGoal(g2)
            if (isCushion1 && !isCushion2) -1
            else if (!isCushion1 && isCushion2) 1
            else {
                val d1 = g1.targetDate ?: "9999-12"
                val d2 = g2.targetDate ?: "9999-12"
                d1.compareTo(d2)
            }
        })
    }

    var exportedJsonString by remember { mutableStateOf<String?>(null) }
    var exportStatusMessage by remember { mutableStateOf<String?>(null) }

    val suggestedBackupDisplayName = remember(profileName, currentStep) {
        buildBackupFileName(profileName = profileName, isParametersOnly = false, includeExtension = false)
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE)
    ) { uri ->
        if (uri != null && exportedJsonString != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    os.write(exportedJsonString!!.toByteArray(Charsets.UTF_8))
                }
                exportStatusMessage = "Fichier de sauvegarde enregistré avec succès ! ✓"
            }.onFailure {
                exportStatusMessage = "Erreur lors de l'enregistrement du fichier."
            }
        }
    }

    LaunchedEffect(currentStep, accounts, goals) {
        if (currentStep == 4) {
            profileViewModel?.exportBackupJson(markValidatedMonthKey = monthKey) { json ->
                exportedJsonString = json
            }
        }
    }

    val categorySummaries = remember(monthTransactions, categories) {
        val txsByCategory = monthTransactions.groupBy { it.categoryId }
        categories.map { cat ->
            val catTxs = txsByCategory[cat.id] ?: emptyList()
            val debits = catTxs.filter { it.isDebit }.sumOf { it.amount }
            val credits = catTxs.filter { !it.isDebit }.sumOf { it.amount }
            val realNet = if (cat.isOutflowCategory()) debits - credits else credits - debits
            val budget = cat.estimatedBudget
            Triple(cat, realNet, budget)
        }.filter { (cat, realNet, budget) -> realNet != 0.0 || budget > 0.0 }
    }

    val sortedCategorySummaries = remember(categorySummaries) {
        categorySummaries.sortedWith(
            compareByDescending<Triple<Category, Double, Double>> { (_, realNet, budget) ->
                kotlin.math.abs(realNet - budget)
            }.thenBy { it.first.name.lowercase() }
        )
    }

    val goalFundings = remember(accounts, goals, safetyMargin) {
        calculateGoalFundings(accounts, goals, safetyMargin)
    }
    val monthlyEfforts = remember(goalFundings) {
        calculateMonthlySavingsEffort(goalFundings)
    }
    val totalMonthlySavingsEffort = monthlyEfforts.sumOf { it.monthlyAmount }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .systemBarsPadding()
            .imePadding()
            .fillMaxWidth(0.95f)
            .fillMaxHeight(0.88f),
        confirmButton = {},
        title = {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Validation (${formatMonthLabel(monthKey)})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Fermer")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (idx in activeSteps.indices) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (idx <= safeStepIndex) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    when (currentStep) {
                        1 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Text(
                                    text = "Étape $displayStepNumber/$totalSteps : Compte-rendu des catégories & budgets",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Voici le bilan de vos catégories par écart au budget. Cliquez sur une catégorie pour voir ses opérations et les récatégoriser en direct.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (sortedCategorySummaries.isEmpty()) {
                                    Text(
                                        text = "Aucune catégorie renseignée pour ce mois.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        sortedCategorySummaries.forEach { (cat, realNet, budget) ->
                                            val isLivingExpense = cat.isDebitCategory()
                                            val isSavings = cat.isSavingsCategory()
                                            val gap = realNet - budget
                                            val isGood = if (isLivingExpense) gap <= 0.001 else gap >= -0.001
                                            val gapColor = if (isGood) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error
                                            val formattedGap = if (gap > 0) "+${formatAmount(gap)}" else formatAmount(gap)

                                            Surface(
                                                onClick = { selectedCategoryForDetail = cat },
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Text(
                                                                text = cat.name,
                                                                style = MaterialTheme.typography.titleMedium,
                                                                fontWeight = FontWeight.Bold,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            if (isSavings) {
                                                                Text(
                                                                    text = "(Épargne)",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = Color(0xFF1565C0),
                                                                    fontWeight = FontWeight.Bold
                                                                )
                                                            } else if (!isLivingExpense) {
                                                                Text(
                                                                    text = "(Revenu)",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = Color(0xFF2E7D32),
                                                                    fontWeight = FontWeight.Bold
                                                                )
                                                            }
                                                        }
                                                        Spacer(modifier = Modifier.height(3.dp))
                                                        Text(
                                                            text = "${formatAmount(realNet)} / ${formatAmount(budget)}",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1
                                                        )
                                                    }

                                                    Column(horizontalAlignment = Alignment.End) {
                                                        Text(
                                                            text = formattedGap,
                                                            style = MaterialTheme.typography.titleMedium,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = gapColor,
                                                            maxLines = 1
                                                        )
                                                        Text(
                                                            text = "Écart",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        val totalRealIncome = sortedCategorySummaries
                                            .filter { it.first.isCreditCategory() }
                                            .sumOf { it.second }
                                        val totalBudgetIncome = sortedCategorySummaries
                                            .filter { it.first.isCreditCategory() }
                                            .sumOf { it.third }
                                        val totalRealExpense = sortedCategorySummaries
                                            .filter { it.first.isOutflowCategory() }
                                            .sumOf { it.second }
                                        val totalBudgetExpense = sortedCategorySummaries
                                            .filter { it.first.isOutflowCategory() }
                                            .sumOf { it.third }
                                        val totalRealNet = totalRealIncome - totalRealExpense
                                        val totalBudgetNet = totalBudgetIncome - totalBudgetExpense
                                        val totalDiff = totalRealNet - totalBudgetNet
                                        val isTotalGood = totalDiff >= -0.001
                                        val totalDiffColor = if (isTotalGood) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error
                                        val formattedTotalDiff = if (totalDiff > 0) "+${formatAmount(totalDiff)}" else formatAmount(totalDiff)

                                        HorizontalDivider(
                                            modifier = Modifier.padding(vertical = 2.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                        )

                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = totalDiffColor.copy(alpha = 0.10f),
                                            border = BorderStroke(1.dp, totalDiffColor.copy(alpha = 0.35f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("step1_total_differential")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                                    Text(
                                                        text = "Différentiel total",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1
                                                    )
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = "Net : ${formatAmount(totalRealNet)} / ${formatAmount(totalBudgetNet)}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(
                                                        text = formattedTotalDiff,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = totalDiffColor,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                    Text(
                                                        text = "vs budgété",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = totalDiffColor.copy(alpha = 0.85f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        2 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = "Étape $displayStepNumber/$totalSteps : Mise à jour des comptes épargne",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "Ajustez vos soldes, ajoutez, modifiez ou supprimez vos comptes épargne.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = { isCreatingAccount = true },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Nouveau compte", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                if (accounts.isEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.AccountBalance,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                            modifier = Modifier.size(48.dp)
                                        )
                                        Text(
                                            text = "Aucun compte épargne enregistré.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Button(
                                            onClick = { isCreatingAccount = true },
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Ajouter un compte épargne")
                                        }
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        accounts.forEach { acc ->
                                            val currentTranches = accountTranchesMap[acc.id] ?: acc.getTranches()
                                            val hasMultipleTranches = currentTranches.size >= 2
                                            val totalSolde = currentTranches.sumOf { it.amount }

                                            Card(
                                                shape = RoundedCornerShape(12.dp),
                                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.weight(1f).padding(end = 6.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Icon(
                                                                Icons.Default.CreditCard,
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                            Text(
                                                                acc.name,
                                                                style = MaterialTheme.typography.titleSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            Text(
                                                                text = if (hasMultipleTranches) "Total : ${formatAmount(totalSolde, decimals = false)}" else formatAmount(totalSolde, decimals = false),
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = if (totalSolde < 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                                                maxLines = 1,
                                                                softWrap = false
                                                            )
                                                            IconButton(
                                                                onClick = { accountBeingEdited = acc },
                                                                modifier = Modifier.size(28.dp)
                                                            ) {
                                                                Icon(
                                                                    Icons.Default.Edit,
                                                                    contentDescription = "Modifier le compte",
                                                                    tint = MaterialTheme.colorScheme.primary,
                                                                    modifier = Modifier.size(16.dp)
                                                                )
                                                            }
                                                            IconButton(
                                                                onClick = { accountPendingDelete = acc },
                                                                modifier = Modifier.size(28.dp)
                                                            ) {
                                                                Icon(
                                                                    Icons.Default.Delete,
                                                                    contentDescription = "Supprimer le compte",
                                                                    tint = MaterialTheme.colorScheme.error,
                                                                    modifier = Modifier.size(16.dp)
                                                                )
                                                            }
                                                        }
                                                    }

                                                    currentTranches.forEachIndexed { idx, tr ->
                                                        val key = acc.id to tr.id
                                                        val currentInput = trancheInputMap[key] ?: (if (tr.amount > 0) formatAmountValue(tr.amount, decimals = false) else "")

                                                        Surface(
                                                            shape = RoundedCornerShape(8.dp),
                                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                                    if (hasMultipleTranches) {
                                                                        Text(
                                                                            text = tr.label.ifBlank { "Tranche ${idx + 1}" },
                                                                            style = MaterialTheme.typography.bodySmall,
                                                                            fontWeight = FontWeight.SemiBold,
                                                                            maxLines = 1,
                                                                            overflow = TextOverflow.Ellipsis
                                                                        )
                                                                    }
                                                                    val dateLabel = if (!tr.availabilityDate.isNullOrBlank()) {
                                                                        "Bloqué jusqu'à ${formatAvailabilityDate(tr.availabilityDate)}"
                                                                    } else {
                                                                        "Disponible"
                                                                    }
                                                                    Text(
                                                                        text = dateLabel,
                                                                        style = if (hasMultipleTranches) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
                                                                        fontWeight = if (hasMultipleTranches) FontWeight.Normal else FontWeight.Medium,
                                                                        color = if (!tr.availabilityDate.isNullOrBlank()) MaterialTheme.colorScheme.error else Color(0xFF2E7D32)
                                                                    )
                                                                }

                                                                OutlinedTextField(
                                                                    value = currentInput,
                                                                    onValueChange = { newVal ->
                                                                        trancheInputMap = trancheInputMap + (key to newVal)
                                                                        val parsed = newVal.replace(",", ".").toDoubleOrNull() ?: 0.0
                                                                        val updatedList = currentTranches.map { item ->
                                                                            if (item.id == tr.id) item.copy(amount = parsed) else item
                                                                        }
                                                                        accountTranchesMap = accountTranchesMap + (acc.id to updatedList)
                                                                    },
                                                                    label = { Text(if (hasMultipleTranches) "Montant (€)" else "Solde (€)") },
                                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                                    singleLine = true,
                                                                    modifier = Modifier.width(130.dp)
                                                                )
                                                            }
                                                        }
                                                    }

                                                    if (hasMultipleTranches) {
                                                        TextButton(
                                                            onClick = {
                                                                val newTranche = AccountTranche(
                                                                    label = "Tranche ${currentTranches.size + 1}",
                                                                    amount = 0.0,
                                                                    availabilityDate = null
                                                                )
                                                                val updatedList = currentTranches + newTranche
                                                                accountTranchesMap = accountTranchesMap + (acc.id to updatedList)
                                                            },
                                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                                        ) {
                                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text("Ajouter une tranche", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        3 -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Fixed upper section: title, instruction, and savings effort banner (does not scroll)
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(
                                                text = "Étape $displayStepNumber/$totalSteps : Projets & provisions",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = "Triés par échéance (précaution en premier). Ajoutez, modifiez ou supprimez vos projets & provisions.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        FilledTonalButton(
                                            onClick = { isCreatingGoal = true },
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Nouveau projet", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "🎯 Épargne mensuelle requise",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                                Text(
                                                    text = "${formatAmountValue(totalMonthlySavingsEffort, decimals = false)} € / mois",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Text(
                                                text = "Montant à placer ce mois-ci pour sécuriser vos objectifs.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                // Scrollable list of projects
                                if (sortedGoals.isEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .padding(vertical = 24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "Aucun projet ni provision configuré.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Button(
                                            onClick = { isCreatingGoal = true },
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Ajouter un projet ou une provision")
                                        }
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        sortedGoals.forEach { g ->
                                            val isCushion = isSecurityCushionGoal(g)
                                            val effort = monthlyEfforts.firstOrNull { it.goalFunding.goal.id == g.id }
                                            val recurrenceObj = GoalRecurrence.fromCode(g.recurrence)
                                            val isRecurring = recurrenceObj != GoalRecurrence.NONE

                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    // Ligne 1 : Icône + Nom du projet (+ récurrence) + Effort mensuel + Actions
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(
                                                            text = g.emoji.ifBlank { "📌" },
                                                            fontSize = 18.sp
                                                        )
                                                        Column(
                                                            modifier = Modifier.weight(1f),
                                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                                        ) {
                                                            Text(
                                                                text = g.name,
                                                                style = MaterialTheme.typography.titleSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            if (isRecurring) {
                                                                Row(
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                                    modifier = Modifier.testTag("step3_goal_recurrence_${g.id}")
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Default.Repeat,
                                                                        contentDescription = "Fréquence",
                                                                        modifier = Modifier.size(12.dp),
                                                                        tint = MaterialTheme.colorScheme.tertiary
                                                                    )
                                                                    Text(
                                                                        text = recurrenceObj.label,
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        fontWeight = FontWeight.SemiBold,
                                                                        color = MaterialTheme.colorScheme.tertiary
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        if (effort != null && effort.monthlyAmount > 0) {
                                                            Surface(
                                                                shape = RoundedCornerShape(6.dp),
                                                                color = if (effort.isOverdue) {
                                                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                                                } else {
                                                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                                                }
                                                            ) {
                                                                Text(
                                                                    text = "+${formatAmountValue(effort.monthlyAmount, decimals = false)} €/mois",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = if (effort.isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                                                )
                                                            }
                                                        }
                                                        IconButton(
                                                            onClick = { editingGoalInDialog = g },
                                                            modifier = Modifier.size(28.dp)
                                                        ) {
                                                            Icon(
                                                                Icons.Default.Edit,
                                                                contentDescription = "Modifier le projet",
                                                                tint = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                        if (!isCushion) {
                                                            IconButton(
                                                                onClick = { goalPendingDelete = g },
                                                                modifier = Modifier.size(28.dp)
                                                            ) {
                                                                Icon(
                                                                    Icons.Default.Delete,
                                                                    contentDescription = "Supprimer le projet",
                                                                    tint = MaterialTheme.colorScheme.error,
                                                                    modifier = Modifier.size(16.dp)
                                                                )
                                                            }
                                                        }
                                                    }

                                                    // Ligne 2 : Montant cible et Échéance côte à côte
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        // Montant cible cliquable
                                                        Surface(
                                                            onClick = { editingGoalForAmount = g },
                                                            shape = RoundedCornerShape(6.dp),
                                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                            ) {
                                                                Text(
                                                                    text = "Cible : ${formatAmountValue(g.targetAmount, decimals = false)} €",
                                                                    style = MaterialTheme.typography.labelMedium,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = MaterialTheme.colorScheme.onSurface
                                                                )
                                                                Icon(
                                                                    imageVector = Icons.Default.Edit,
                                                                    contentDescription = "Modifier le montant",
                                                                    modifier = Modifier.size(11.dp),
                                                                    tint = MaterialTheme.colorScheme.primary
                                                                )
                                                            }
                                                        }

                                                        // Échéance
                                                        if (isCushion) {
                                                            Surface(
                                                                shape = RoundedCornerShape(6.dp),
                                                                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Default.Lock,
                                                                        contentDescription = null,
                                                                        modifier = Modifier.size(11.dp),
                                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                                    )
                                                                    Text(
                                                                        text = "Permanent • Lissé $CUSHION_SMOOTHING_MONTHS mois",
                                                                        style = MaterialTheme.typography.labelMedium,
                                                                        fontWeight = FontWeight.SemiBold,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                    )
                                                                }
                                                            }
                                                        } else {
                                                            Surface(
                                                                onClick = { editingGoalForDate = g },
                                                                shape = RoundedCornerShape(6.dp),
                                                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f))
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Default.CalendarMonth,
                                                                        contentDescription = null,
                                                                        modifier = Modifier.size(12.dp),
                                                                        tint = MaterialTheme.colorScheme.secondary
                                                                    )
                                                                    Text(
                                                                        text = formatTargetDateCompact(g.targetDate),
                                                                        style = MaterialTheme.typography.labelMedium,
                                                                        fontWeight = FontWeight.SemiBold,
                                                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                                                    )
                                                                    Icon(
                                                                        imageVector = Icons.Default.Edit,
                                                                        contentDescription = "Modifier la date",
                                                                        modifier = Modifier.size(11.dp),
                                                                        tint = MaterialTheme.colorScheme.secondary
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
                            }
                        }

                        4 -> {
                            val driveState by driveBackupViewModel?.uiState?.collectAsState()
                                ?: remember { mutableStateOf(DriveBackupUiState()) }

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text(
                                    text = "Étape $displayStepNumber/$totalSteps : Sauvegarde de vos données",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                if (driveBackupViewModel != null) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (driveState.isConnected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (driveState.isConnected) {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                            }
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (driveState.isConnected) Icons.Default.CloudDone else Icons.Default.CloudSync,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Google Drive",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = if (driveState.isConnected) {
                                                            driveState.accountEmail ?: "Synchronisation active"
                                                        } else {
                                                            "Sauvegarde automatique dans le cloud"
                                                        },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }

                                            if (driveState.isConnected) {
                                                FilledTonalButton(
                                                    onClick = { driveBackupViewModel.backupNow(activeProfileId, monthKey) },
                                                    enabled = !driveState.isSyncing,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("wizard_drive_backup_button"),
                                                    shape = RoundedCornerShape(10.dp)
                                                ) {
                                                    if (driveState.isSyncing) {
                                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                                    } else {
                                                        Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    }
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text("Sauvegarder sur Google Drive", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                }
                                            } else {
                                                Button(
                                                    onClick = { driveBackupViewModel.connectForBackup() },
                                                    enabled = !driveState.isLoadingList && !driveState.isSyncing,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("wizard_drive_connect_button"),
                                                    shape = RoundedCornerShape(10.dp)
                                                ) {
                                                    Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text("Activer Google Drive", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }

                                            driveState.statusMessage?.let { msg ->
                                                Text(
                                                    text = msg,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            driveState.errorMessage?.let { err ->
                                                Text(
                                                    text = err,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "Copie locale : $suggestedBackupDisplayName",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        Button(
                                            onClick = {
                                                profileViewModel?.exportBackupJson(markValidatedMonthKey = monthKey) { freshJson ->
                                                    exportedJsonString = freshJson
                                                    val fileName = buildBackupFileName(
                                                        profileName = profileName,
                                                        isParametersOnly = false,
                                                        includeExtension = true
                                                    )
                                                    createDocumentLauncher.launch(fileName)
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                                        ) {
                                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                "Enregistrer le fichier",
                                                maxLines = 1,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                profileViewModel?.exportBackupJson(markValidatedMonthKey = monthKey) { freshJson ->
                                                    exportedJsonString = freshJson
                                                    val fileName = buildBackupFileName(
                                                        profileName = profileName,
                                                        isParametersOnly = false,
                                                        includeExtension = true
                                                    )
                                                    val shareTitle = buildBackupFileName(
                                                        profileName = profileName,
                                                        isParametersOnly = false,
                                                        includeExtension = false
                                                    )
                                                    val backupUri = createShareableBackupUri(context, fileName, freshJson)
                                                    val shareIntent = if (backupUri != null) {
                                                        Intent(Intent.ACTION_SEND).apply {
                                                            type = BACKUP_MIME_TYPE
                                                            putExtra(Intent.EXTRA_SUBJECT, shareTitle)
                                                            putExtra(Intent.EXTRA_STREAM, backupUri)
                                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                        }
                                                    } else {
                                                        Intent(Intent.ACTION_SEND).apply {
                                                            type = "text/plain"
                                                            putExtra(Intent.EXTRA_SUBJECT, shareTitle)
                                                            putExtra(Intent.EXTRA_TEXT, freshJson)
                                                        }
                                                    }
                                                    context.startActivity(Intent.createChooser(shareIntent, "Sauvegarder / Partager vers Google Drive ou Fichiers"))
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                                        ) {
                                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                "Partager vers Drive / Téléphone",
                                                maxLines = 1,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        exportStatusMessage?.let { msg ->
                                            Text(
                                                text = msg,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (safeStepIndex > 0) {
                        OutlinedButton(
                            onClick = { stepIndex = (safeStepIndex - 1).coerceAtLeast(0) },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("← Précédent")
                        }
                    } else {
                        TextButton(onClick = onDismiss) {
                            Text("Annuler")
                        }
                    }

                    fun recordAllSavingsSnapshots() {
                        if (!useSavings) return
                        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                        accounts.forEach { acc ->
                            val updatedTranches = accountTranchesMap[acc.id] ?: acc.getTranches()
                            val updatedAcc = acc.withTranches(updatedTranches)
                            val hasInlineChanges = updatedAcc.balance != acc.balance || updatedAcc.tranchesJson != acc.tranchesJson
                            if (hasInlineChanges || acc.id !in manuallySavedAccountIds) {
                                profileViewModel?.upsertAccount(updatedAcc, todayStr)
                            }
                        }
                    }

                    if (safeStepIndex < activeSteps.lastIndex) {
                        Button(
                            onClick = {
                                if (currentStep == 2) {
                                    recordAllSavingsSnapshots()
                                }
                                stepIndex = (safeStepIndex + 1).coerceAtMost(activeSteps.lastIndex)
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Suivant →")
                        }
                    } else {
                        Button(
                            onClick = {
                                recordAllSavingsSnapshots()
                                onValidateMonth()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Valider le mois", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    )

    if (editingGoalForDate != null) {
        val currentGoal = editingGoalForDate!!
        val isCushionGoal = isSecurityCushionGoal(currentGoal)
        if (isCushionGoal) {
            editingGoalForDate = null
        } else {
            val initialCal = java.util.Calendar.getInstance()
            if (!currentGoal.targetDate.isNullOrBlank()) {
                val parts = currentGoal.targetDate.split("-")
                val y = parts.getOrNull(0)?.toIntOrNull()
                val m = parts.getOrNull(1)?.toIntOrNull()
                if (y != null && m != null) {
                    initialCal.set(java.util.Calendar.YEAR, y)
                    initialCal.set(java.util.Calendar.MONTH, m - 1)
                    initialCal.set(java.util.Calendar.DAY_OF_MONTH, 1)
                }
            }

            DatePickerDialog(
                context,
                { _, year, monthOfYear, _ ->
                    val newTargetDate = "%04d-%02d".format(year, monthOfYear + 1)
                    profileViewModel?.upsertProjectGoal(currentGoal.copy(targetDate = newTargetDate))
                    editingGoalForDate = null
                },
                initialCal.get(java.util.Calendar.YEAR),
                initialCal.get(java.util.Calendar.MONTH),
                initialCal.get(java.util.Calendar.DAY_OF_MONTH)
            ).apply {
                setOnDismissListener { editingGoalForDate = null }
                show()
            }
        }
    }

    if (editingGoalForAmount != null) {
        val currentGoal = editingGoalForAmount!!
        val isCushion = isSecurityCushionGoal(currentGoal)
        var amountText by remember(currentGoal) {
            mutableStateOf(
                if (currentGoal.targetAmount > 0) {
                    if (currentGoal.targetAmount % 1.0 == 0.0) {
                        currentGoal.targetAmount.toLong().toString()
                    } else {
                        String.format(Locale.US, "%.2f", currentGoal.targetAmount)
                    }
                } else ""
            )
        }

        AlertDialog(
            onDismissRequest = { editingGoalForAmount = null },
            properties = if (isCushion) DialogProperties(usePlatformDefaultWidth = false) else DialogProperties(),
            modifier = if (isCushion) Modifier.fillMaxWidth(0.92f).widthIn(max = 500.dp) else Modifier,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(currentGoal.emoji.ifBlank { "📌" }, fontSize = 22.sp)
                    Text(
                        text = if (isCushion) "Épargne de précaution" else "Modifier le montant",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (!isCushion) {
                        Text(
                            text = currentGoal.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        CushionTierQuickPicker(
                            monthlyLivingExpenses = monthlyLivingExpenses,
                            currentAmount = amountText.replace(',', '.').toDoubleOrNull(),
                            onSelectAmount = { amountText = it.toLong().toString() }
                        )
                    }
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                        label = { Text("Montant cible (€)") },
                        placeholder = { Text("Ex : 5000") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        suffix = { Text("€", fontWeight = FontWeight.Bold) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = amountText.replace(',', '.').toDoubleOrNull()
                        if (parsed != null && parsed >= 0.0) {
                            profileViewModel?.upsertProjectGoal(currentGoal.copy(targetAmount = parsed))
                        }
                        editingGoalForAmount = null
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Enregistrer", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingGoalForAmount = null }) {
                    Text("Annuler")
                }
            }
        )
    }

    if (isCreatingAccount) {
        AccountEditorDialog(
            accountToEdit = null,
            showRecordDate = true,
            onDismiss = { isCreatingAccount = false },
            onSave = { newAcc, dateIso ->
                profileViewModel?.upsertAccount(newAcc, dateIso)
                isCreatingAccount = false
            }
        )
    }

    if (accountBeingEdited != null) {
        AccountEditorDialog(
            accountToEdit = accountBeingEdited,
            showRecordDate = true,
            onDismiss = { accountBeingEdited = null },
            onSave = { updatedAcc, dateIso ->
                profileViewModel?.upsertAccount(updatedAcc, dateIso)
                manuallySavedAccountIds = manuallySavedAccountIds + updatedAcc.id
                accountBeingEdited = null
            },
            onDelete = {
                val toDelete = accountBeingEdited
                accountBeingEdited = null
                if (toDelete != null) {
                    profileViewModel?.deleteAccount(toDelete.id)
                }
            }
        )
    }

    if (accountPendingDelete != null) {
        AlertDialog(
            onDismissRequest = { accountPendingDelete = null },
            title = { Text("Supprimer le compte d'épargne ?") },
            text = { Text("Voulez-vous vraiment supprimer le compte « ${accountPendingDelete?.name} » et tout son historique ?") },
            confirmButton = {
                Button(
                    onClick = {
                        accountPendingDelete?.let { profileViewModel?.deleteAccount(it.id) }
                        accountPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Supprimer")
                }
            },
            dismissButton = {
                TextButton(onClick = { accountPendingDelete = null }) {
                    Text("Annuler")
                }
            }
        )
    }

    if (isCreatingGoal) {
        ProjectGoalDialog(
            goalToEdit = null,
            monthlyLivingExpenses = monthlyLivingExpenses,
            onSaveGoal = { newGoal ->
                profileViewModel?.upsertProjectGoal(newGoal)
                isCreatingGoal = false
            },
            onDeleteGoal = null,
            onDismiss = { isCreatingGoal = false }
        )
    }

    if (editingGoalInDialog != null) {
        ProjectGoalDialog(
            goalToEdit = editingGoalInDialog,
            monthlyLivingExpenses = monthlyLivingExpenses,
            onSaveGoal = { updatedGoal ->
                profileViewModel?.upsertProjectGoal(updatedGoal)
                editingGoalInDialog = null
            },
            onDeleteGoal = { goalId ->
                profileViewModel?.deleteProjectGoal(goalId)
                editingGoalInDialog = null
            },
            onDismiss = { editingGoalInDialog = null }
        )
    }

    if (goalPendingDelete != null) {
        AlertDialog(
            onDismissRequest = { goalPendingDelete = null },
            title = { Text("Supprimer cet élément ?") },
            text = { Text("Voulez-vous vraiment supprimer « ${goalPendingDelete?.name} » ?") },
            confirmButton = {
                Button(
                    onClick = {
                        goalPendingDelete?.let { profileViewModel?.deleteProjectGoal(it.id) }
                        goalPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Supprimer")
                }
            },
            dismissButton = {
                TextButton(onClick = { goalPendingDelete = null }) {
                    Text("Annuler")
                }
            }
        )
    }

    if (selectedCategoryForDetail != null) {
        val cat = selectedCategoryForDetail!!
        val catTxs = monthTransactions.filter { it.categoryId == cat.id }

        AlertDialog(
            onDismissRequest = { selectedCategoryForDetail = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.78f),
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = cat.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${catTxs.size} opération(s) - ${formatMonthLabel(monthKey)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { selectedCategoryForDetail = null }) {
                        Icon(Icons.Default.Close, contentDescription = "Fermer")
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (catTxs.isEmpty()) {
                        Text(
                            "Aucune opération dans cette catégorie pour ce mois.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        catTxs.forEach { tx ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(
                                                text = tx.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = tx.date,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = "${if (tx.isDebit) "-" else "+"}${formatAmountValue(tx.amount)} €",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (tx.isDebit) MaterialTheme.colorScheme.error else Color(0xFF2E7D32)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))

                                    var dropdownExpanded by remember { mutableStateOf(false) }
                                    Box {
                                        OutlinedButton(
                                            onClick = { dropdownExpanded = true },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Changer la catégorie...",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(16.dp))
                                            }
                                        }

                                        DropdownMenu(
                                            expanded = dropdownExpanded,
                                            onDismissRequest = { dropdownExpanded = false }
                                        ) {
                                            categories.forEach { targetCat ->
                                                DropdownMenuItem(
                                                    text = { Text(targetCat.name, fontSize = 13.sp) },
                                                    onClick = {
                                                        dropdownExpanded = false
                                                        onUpdateTransactionCategory?.invoke(tx, targetCat.id)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { selectedCategoryForDetail = null }) {
                    Text("Terminer")
                }
            }
        )
    }
}

private fun formatTargetDateCompact(targetDate: String?): String {
    if (targetDate.isNullOrBlank()) return "Non définie"
    val parts = targetDate.split("-")
    if (parts.size >= 2) {
        val year = parts[0]
        val monthIdx = parts[1].toIntOrNull()
        if (monthIdx != null && monthIdx in 1..12) {
            val shortMonths = listOf("janv.", "févr.", "mars", "avr.", "mai", "juin", "juil.", "août", "sept.", "oct.", "nov.", "déc.")
            return "${shortMonths[monthIdx - 1]} $year"
        }
    }
    return targetDate
}
