package com.example.ui

import com.example.data.Account
import com.example.data.AccountHistory
import com.example.data.ProjectGoal
import com.example.data.GoalRecurrence
import com.example.data.getNextOccurrenceDate
import com.example.data.getTranches
import com.example.data.isNecessary
import com.example.data.CategoryType
import com.example.data.isDebitCategory
import com.example.data.isCreditCategory
import com.example.data.isSavingsCategory
import com.example.data.isOutflowCategory
import com.example.data.toDbTypeString
import com.example.data.isOutflow
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.AutoAwesome
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.example.data.BankTransaction
import com.example.data.Category
import com.example.data.TransactionLabelParser
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.example.data.formatAmount
import com.example.data.formatAmountValue

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onImportClicked: () -> Unit,
    profileViewModel: ProfileViewModel
) {
    val activeProfile by profileViewModel.activeProfile.collectAsState()
    val enableSavings = activeProfile?.enableSavings ?: true
    val enableGoals = activeProfile?.isGoalsEnabled ?: true
    val accounts by viewModel.accounts.collectAsState()
    val accountHistory by viewModel.accountHistory.collectAsState()
    val goals by viewModel.goals.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val transactions by viewModel.transactions.collectAsState()
    val checkingBalances by viewModel.checkingBalances.collectAsState()
    val activeCheckingBalance by viewModel.latestCheckingBalance.collectAsState()

    var marginRateStr by remember(activeProfile?.id, activeProfile?.safetyMargin) {
        mutableStateOf(((activeProfile?.safetyMargin ?: 0.10) * 100).toInt().toString())
    }
    var showReviewWizard by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var showEditMarginDialog by remember { mutableStateOf(false) }
    var selectedGoalForAction by remember { mutableStateOf<ProjectGoal?>(null) }
    var selectedGoalForEdit by remember { mutableStateOf<ProjectGoal?>(null) }
    var isAddingNewGoal by remember { mutableStateOf(false) }
    var statsPeriodMonths by remember { mutableIntStateOf(1) }
    var showMonthlyAverageInStats by remember { mutableStateOf(false) }
    var showAllCategoriesInStats by remember { mutableStateOf(false) }
    var selectedCategoryForDetail by remember { mutableStateOf<Category?>(null) }

    val currentCalendarMonth = remember { getCurrentCalendarMonthKey() }
    val loadedMonths = remember(transactions, currentCalendarMonth) {
        val allMonths = transactions
            .filter { it.importedAtMonth.isNotBlank() }
            .map { it.importedAtMonth }
            .distinct()
            .sortedDescending()
        val elapsedMonths = allMonths.filter { it < currentCalendarMonth }
        if (elapsedMonths.isNotEmpty()) elapsedMonths else allMonths
    }

    val targetMonthsForPeriod = remember(loadedMonths, statsPeriodMonths) {
        loadedMonths.take(statsPeriodMonths)
    }

    val actualPeriodCount = targetMonthsForPeriod.size.coerceAtLeast(1)
    var showDisponibleDetailDialog by remember { mutableStateOf(false) }
    var showSavingsAvailabilityDetailDialog by remember { mutableStateOf(false) }
    var showAllGoalsInDashboard by remember { mutableStateOf(false) }
    var showTransferSurplusDialog by remember { mutableStateOf(false) }
    var surplusToTransfer by remember { mutableDoubleStateOf(0.0) }
    var showQuickBudgetAdjustDialog by remember { mutableStateOf(false) }
    var quickBudgetInitialTab by remember { mutableStateOf(QuickBudgetTab.EXPENSES) }
    var showCushionQuickAdjustDialog by remember { mutableStateOf(false) }
    var showTransferFromSavingsDialog by remember { mutableStateOf(false) }
    var coverAmountFromSavings by remember { mutableDoubleStateOf(0.0) }
    var showEditCheckingBalanceDialog by remember { mutableStateOf(false) }
    var showProjectsQuickManageDialog by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()

    val totalBalance = accounts.sumOf { it.balance }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Calculations for Disponible sans risque
        val incomeBudgetsSum = remember(categories) {
            categories.filter { it.isCreditCategory() }.sumOf { it.estimatedBudget }
        }
        val savingsBudgetsSum = remember(categories) {
            categories.filter { it.isSavingsCategory() }.sumOf { it.estimatedBudget }
        }
        val expenseBudgetsSum = remember(categories) {
            categories.filter { it.isOutflowCategory() }.sumOf { it.estimatedBudget }
        }
        val livingExpensesSum = maxOf(0.0, expenseBudgetsSum - savingsBudgetsSum)
        val hasNegativeBudget = remember(categories) {
            categories.any { it.estimatedBudget < 0.0 }
        }
        val previsionnelSurplus = incomeBudgetsSum - expenseBudgetsSum
        val margeDeSecurite = incomeBudgetsSum * 0.20 // 20 % des revenus
        val hasCheckingBalance = activeCheckingBalance?.endBalance != null || activeCheckingBalance?.startBalance != null
        val checkingBalance = activeCheckingBalance?.endBalance ?: activeCheckingBalance?.startBalance ?: 0.0
        val previsionnelFinDeMois = checkingBalance + incomeBudgetsSum - expenseBudgetsSum
        val netAfterMargin = previsionnelFinDeMois - margeDeSecurite
        val forecastMonthKey = resolveForecastMonthKey(
            activeCheckingBalance?.balanceDate,
            activeCheckingBalance?.monthKey,
            activeCheckingBalance?.isValidatedMonth == true
        )

        // Disponible sans risque (Formule A) : plafonné par le reste avant revenus et par le net prévisionnel après marge de sécurité
        val rawDisponible = kotlin.math.min(
            checkingBalance - expenseBudgetsSum,
            netAfterMargin
        )
        val disponibleLibre = kotlin.math.min(rawDisponible, checkingBalance)
        val isBudgetViable = previsionnelSurplus >= 0.0

        val margin = ((marginRateStr.toDoubleOrNull() ?: 10.0).coerceIn(0.0, 100.0)) / 100.0
        val recommendedMonthlySavings = remember(accounts, goals, margin, enableSavings, enableGoals) {
            if (enableSavings && enableGoals) {
                val fundings = calculateGoalFundings(accounts, goals, margin)
                calculateMonthlySavingsEffort(fundings).sumOf { it.monthlyAmount }
            } else {
                null
            }
        }
        val financialAdvices = remember(
            checkingBalance,
            hasCheckingBalance,
            incomeBudgetsSum,
            expenseBudgetsSum,
            savingsBudgetsSum,
            categories,
            accounts,
            goals,
            margin,
            forecastMonthKey,
            enableSavings,
            enableGoals
        ) {
            buildFinancialAdvices(
                checkingBalance = checkingBalance,
                hasCheckingBalance = hasCheckingBalance,
                incomeBudgetsSum = incomeBudgetsSum,
                expenseBudgetsSum = expenseBudgetsSum,
                savingsBudgetsSum = savingsBudgetsSum,
                categories = categories,
                accounts = accounts,
                goals = goals,
                marginRate = margin,
                forecastMonthKey = forecastMonthKey,
                enableSavings = enableSavings,
                enableGoals = enableGoals
            )
        }

        // Calculations for Épargne availability
        val currentMonthKey = getCurrentYearMonth()
        val allTranchesWithAccount = remember(accounts) {
            accounts.flatMap { acc ->
                val accTranches = acc.getTranches()
                val isMultiTranche = accTranches.size >= 2
                accTranches.map { tr -> Triple(acc.name, tr, isMultiTranche) }
            }
        }
        val immediateSavingsSum = remember(allTranchesWithAccount, currentMonthKey) {
            allTranchesWithAccount.filter { (_, tr, _) ->
                val key = normalizeDateToYearMonth(tr.availabilityDate)
                key == null || key <= currentMonthKey
            }.sumOf { it.second.amount }
        }
        val futureTranchesGrouped = remember(allTranchesWithAccount, currentMonthKey) {
            allTranchesWithAccount
                .filter { (_, tr, _) ->
                    val key = normalizeDateToYearMonth(tr.availabilityDate)
                    key != null && key > currentMonthKey
                }
                .groupBy { (_, tr, _) -> tr.availabilityDate!! }
        }
        val futureSavingsSum = remember(futureTranchesGrouped) {
            futureTranchesGrouped.values.flatten().sumOf { it.second.amount }
        }

        if (showDisponibleDetailDialog) {
            BudgetWaterfallDialog(
                checkingBalance = checkingBalance,
                incomeBudgetsSum = incomeBudgetsSum,
                expenseBudgetsSum = expenseBudgetsSum,
                margeDeSecurite = margeDeSecurite,
                rawDisponible = rawDisponible,
                disponibleLibre = disponibleLibre,
                isBudgetViable = isBudgetViable,
                previsionnelSurplus = previsionnelSurplus,
                forecastMonthKey = forecastMonthKey,
                onDismiss = { showDisponibleDetailDialog = false }
            )
        }

        if (showSavingsAvailabilityDetailDialog) {
            AlertDialog(
                onDismissRequest = { showSavingsAvailabilityDetailDialog = false },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text("Détail de l'épargne", fontWeight = FontWeight.Bold)
                    }
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Répartition des montants de vos comptes d'épargne selon leur disponibilité immédiate ou différée.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("🏦 Solde total épargne :", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                formatAmount(totalBalance, decimals = false),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("🟢 Disponible immédiatement :", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            Text(
                                formatAmount(immediateSavingsSum, decimals = false),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF2E7D32)
                            )
                        }

                        val immediateAccounts = accounts.mapNotNull { acc ->
                            val sum = acc.getTranches().filter { tr ->
                                val key = normalizeDateToYearMonth(tr.availabilityDate)
                                key == null || key <= currentMonthKey
                            }.sumOf { it.amount }
                            if (sum > 0) acc.name to sum else null
                        }

                        if (immediateAccounts.isNotEmpty()) {
                            immediateAccounts.forEach { (name, amt) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, top = 2.dp, bottom = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("• $name", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(formatAmount(amt, decimals = false), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }

                        if (futureTranchesGrouped.isNotEmpty() && futureSavingsSum > 0.0) {
                            HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("🔒 Disponibilité différée :", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                Text(
                                    formatAmount(futureSavingsSum, decimals = false),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            futureTranchesGrouped.toSortedMap().forEach { (dateKey, trList) ->
                                val groupSum = trList.sumOf { it.second.amount }
                                val dispoLabel = formatAvailabilityDate(dateKey)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, top = 2.dp, bottom = 2.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("• $dispoLabel", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                        Text(
                                            formatAmount(groupSum, decimals = false),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    trList.forEach { (accName, tr, isMultiTranche) ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            val label = if (isMultiTranche && tr.label.isNotBlank()) "$accName (${tr.label})" else accName
                                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(formatAmount(tr.amount, decimals = false), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSavingsAvailabilityDetailDialog = false }) {
                        Text("Fermer")
                    }
                }
            )
        }

        // 🌟 Carrousel de conseils d'action pour mieux gérer le compte bancaire (Tout en haut de l'Accueil)
        FinancialAdviceCarousel(
            advices = financialAdvices,
            onAdviceAction = { advice ->
                when (advice.type) {
                    FinancialAdviceType.ABNORMAL_NEGATIVE_BUDGET -> {
                        val hasNegCredit = categories.any { it.isCreditCategory() && it.estimatedBudget < 0.0 }
                        val hasNegSavings = categories.any { it.isSavingsCategory() && it.estimatedBudget < 0.0 }
                        quickBudgetInitialTab = when {
                            hasNegCredit -> QuickBudgetTab.REVENUES
                            hasNegSavings -> QuickBudgetTab.SAVINGS
                            else -> QuickBudgetTab.EXPENSES
                        }
                        showQuickBudgetAdjustDialog = true
                    }
                    FinancialAdviceType.NO_BUDGET_CONFIGURED,
                    FinancialAdviceType.MISSING_INCOME -> {
                        quickBudgetInitialTab = QuickBudgetTab.REVENUES
                        showQuickBudgetAdjustDialog = true
                    }
                    FinancialAdviceType.MISSING_EXPENSES,
                    FinancialAdviceType.DEFICIT_BUDGET -> {
                        quickBudgetInitialTab = QuickBudgetTab.EXPENSES
                        showQuickBudgetAdjustDialog = true
                    }
                    FinancialAdviceType.MISSING_CHECKING_BALANCE -> {
                        onImportClicked()
                    }
                    FinancialAdviceType.ABNORMAL_NEGATIVE_SAVINGS -> {
                        showReviewWizard = true
                    }
                    FinancialAdviceType.OVERDRAFT_CHECKING -> {
                        if (advice.coverTransferAmount >= 1.0) {
                            coverAmountFromSavings = advice.coverTransferAmount
                            showTransferFromSavingsDialog = true
                        } else {
                            showDisponibleDetailDialog = true
                        }
                    }
                    FinancialAdviceType.NEGATIVE_FORECAST,
                    FinancialAdviceType.LOW_SAFETY_BUFFER,
                    FinancialAdviceType.HEALTHY_BUDGET -> {
                        showDisponibleDetailDialog = true
                    }
                    FinancialAdviceType.SURPLUS_CHECKING_TO_SAVINGS -> {
                        if (advice.requiresAccountCreation) {
                            showReviewWizard = true
                        } else {
                            surplusToTransfer = advice.surplusValue
                            showTransferSurplusDialog = true
                        }
                    }
                    FinancialAdviceType.SAVINGS_BUDGET_UNDER_TARGET,
                    FinancialAdviceType.SAVINGS_BUDGET_OVER_TARGET -> {
                        quickBudgetInitialTab = QuickBudgetTab.SAVINGS
                        showQuickBudgetAdjustDialog = true
                    }
                    FinancialAdviceType.CUSHION_TOO_LOW,
                    FinancialAdviceType.CUSHION_TOO_HIGH -> {
                        showCushionQuickAdjustDialog = true
                    }
                    FinancialAdviceType.CUSHION_SECURITY -> {
                        if (advice.id == "missing_cushion" && livingExpensesSum > 0.0) {
                            showCushionQuickAdjustDialog = true
                        } else {
                            showProjectsQuickManageDialog = true
                        }
                    }
                    FinancialAdviceType.OVERDUE_GOALS,
                    FinancialAdviceType.SAVINGS_EFFORT_OPTIMIZATION -> {
                        showProjectsQuickManageDialog = true
                    }
                }
            },
            onSecondaryAction = { advice ->
                when (advice.type) {
                    FinancialAdviceType.NO_BUDGET_CONFIGURED -> {
                        onImportClicked()
                    }
                    FinancialAdviceType.OVERDRAFT_CHECKING -> {
                        if (advice.coverTransferAmount >= 1.0) {
                            showDisponibleDetailDialog = true
                        } else {
                            quickBudgetInitialTab = QuickBudgetTab.EXPENSES
                            showQuickBudgetAdjustDialog = true
                        }
                    }
                    FinancialAdviceType.NEGATIVE_FORECAST -> {
                        quickBudgetInitialTab = QuickBudgetTab.EXPENSES
                        showQuickBudgetAdjustDialog = true
                    }
                    FinancialAdviceType.DEFICIT_BUDGET,
                    FinancialAdviceType.SAVINGS_BUDGET_UNDER_TARGET -> {
                        showProjectsQuickManageDialog = true
                    }
                    else -> {}
                }
            },
            onTertiaryAction = { advice ->
                when (advice.type) {
                    FinancialAdviceType.OVERDRAFT_CHECKING -> {
                        quickBudgetInitialTab = QuickBudgetTab.EXPENSES
                        showQuickBudgetAdjustDialog = true
                    }
                    else -> {}
                }
            }
        )

        if (showTransferSurplusDialog) {
            TransferSurplusDialog(
                checkingBalance = checkingBalance,
                surplusAmount = surplusToTransfer,
                accounts = accounts,
                goals = goals,
                marginRate = margin,
                onDismiss = { showTransferSurplusDialog = false },
                onConfirmTransfer = { targetAccount, amount ->
                    val cb = activeCheckingBalance
                    if (cb != null) {
                        viewModel.transferSurplusToSavings(cb, targetAccount, amount)
                    }
                }
            )
        }

        if (showTransferFromSavingsDialog) {
            TransferSavingsToCheckingDialog(
                checkingBalance = checkingBalance,
                previsionnelFinDeMois = previsionnelFinDeMois,
                margeDeSecurite = margeDeSecurite,
                recommendedAmount = coverAmountFromSavings,
                accounts = accounts,
                onDismiss = { showTransferFromSavingsDialog = false },
                onConfirmTransfer = { sourceAccount, amount ->
                    val cb = activeCheckingBalance
                    if (cb != null) {
                        viewModel.transferFromSavingsToChecking(cb, sourceAccount, amount)
                    }
                }
            )
        }

        if (showEditCheckingBalanceDialog) {
            val balanceDateLabel = formatOpeningBalanceDate(
                activeCheckingBalance?.balanceDate,
                activeCheckingBalance?.monthKey,
                activeCheckingBalance?.isValidatedMonth == true
            )
            EditCheckingBalanceDialog(
                currentBalance = activeCheckingBalance?.endBalance ?: activeCheckingBalance?.startBalance,
                importedBalance = activeCheckingBalance?.importedEndBalance,
                balanceDateLabel = balanceDateLabel,
                onDismiss = { showEditCheckingBalanceDialog = false },
                onSaveBalance = { newBalance ->
                    viewModel.updateCheckingBalanceManually(activeCheckingBalance, newBalance)
                },
                onRestoreImportedBalance = {
                    val cb = activeCheckingBalance
                    if (cb != null) {
                        viewModel.restoreCheckingBalanceFromStatement(cb)
                    }
                }
            )
        }

        if (showQuickBudgetAdjustDialog) {
            QuickBudgetAdjustDialog(
                categories = categories,
                initialTab = quickBudgetInitialTab,
                recommendedMonthlySavings = recommendedMonthlySavings,
                onDismiss = { showQuickBudgetAdjustDialog = false },
                onSaveCategoryBudget = { cat, newB ->
                    viewModel.updateCategoryEstimatedBudget(cat.id, newB)
                },
                onCreateCategory = { name, catType, budget ->
                    viewModel.upsertCategory(
                        Category(
                            name = name,
                            estimatedBudget = budget,
                            categoryType = catType.toDbTypeString(),
                            isDebitBudget = catType.isOutflow()
                        )
                    )
                }
            )
        }

        if (showProjectsQuickManageDialog) {
            val modalFundings = remember(accounts, goals, margin) {
                calculateGoalFundings(accounts, goals, margin)
            }
            val modalEfforts = remember(modalFundings) {
                calculateMonthlySavingsEffort(modalFundings)
            }
            val modalTotalEffort = modalEfforts.sumOf { it.monthlyAmount }
            val modalCapacity = maxOf(0.0, incomeBudgetsSum - livingExpensesSum)
            ProjectsQuickManageDialog(
                monthlyEfforts = modalEfforts,
                totalMonthlyEffort = modalTotalEffort,
                monthlySavingsCapacity = modalCapacity,
                marginRatePercent = marginRateStr,
                onGoalClick = { goal -> selectedGoalForAction = goal },
                onAddGoalClick = { isAddingNewGoal = true },
                onEditMarginClick = { showEditMarginDialog = true },
                onDismiss = { showProjectsQuickManageDialog = false }
            )
        }

        if (showCushionQuickAdjustDialog) {
            val existingCushion = goals.firstOrNull { isSecurityCushionGoal(it) }
            CushionQuickAdjustDialog(
                currentTarget = existingCushion?.targetAmount,
                monthlyLivingExpenses = livingExpensesSum,
                onDismiss = { showCushionQuickAdjustDialog = false },
                onApplyTarget = { newTarget ->
                    val updatedGoal = existingCushion?.copy(targetAmount = newTarget)
                        ?: ProjectGoal(
                            profileId = activeProfile?.id ?: 0,
                            name = "Épargne de précaution",
                            targetAmount = newTarget,
                            emoji = "🛡️",
                            targetDate = null,
                            currentAmount = 0.0
                        )
                    viewModel.upsertProjectGoal(updatedGoal)
                    showCushionQuickAdjustDialog = false
                }
            )
        }

        if (selectedCategoryForDetail != null) {
            val cat = selectedCategoryForDetail!!
            CategoryBudgetHistoryDialog(
                category = cat,
                initialPeriodMonths = statsPeriodMonths,
                transactions = transactions,
                validatedMonths = loadedMonths,
                allCategories = categories,
                onSaveBudget = { updatedCat, newB ->
                    viewModel.updateCategoryEstimatedBudget(updatedCat.id, newB)
                    selectedCategoryForDetail = updatedCat.copy(estimatedBudget = newB)
                },
                onDismiss = { selectedCategoryForDetail = null }
            )
        }

        // 💳 & 🏦 Bulle Unifiée : Compte Courant + Épargne
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = CardDefaults.outlinedCardBorder()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Section Compte Courant
                Column {
                    val balanceDateFormatted = formatOpeningBalanceDate(
                        activeCheckingBalance?.balanceDate,
                        activeCheckingBalance?.monthKey,
                        activeCheckingBalance?.isValidatedMonth == true
                    )

                    val importedBal = activeCheckingBalance?.importedEndBalance
                    val currentEndBal = activeCheckingBalance?.endBalance
                    val canRestoreFromStatement = importedBal != null &&
                        currentEndBal != null &&
                        kotlin.math.abs(currentEndBal - importedBal) > 0.01

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "💳 Compte courant",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (currentEndBal != null && balanceDateFormatted.isNotBlank()) {
                                Text(
                                    text = "($balanceDateFormatted)",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (importedBal != null) {
                                IconButton(
                                    onClick = {
                                        val cb = activeCheckingBalance
                                        if (cb != null) {
                                            viewModel.restoreCheckingBalanceFromStatement(cb)
                                        }
                                    },
                                    enabled = canRestoreFromStatement,
                                    modifier = Modifier.testTag("restore_checking_balance_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Restore,
                                        contentDescription = "Rétablir le solde du dernier relevé",
                                        tint = if (canRestoreFromStatement) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showEditCheckingBalanceDialog = true },
                                modifier = Modifier.testTag("edit_checking_balance_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Modifier le solde du compte courant",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))

                    val endBal = activeCheckingBalance?.endBalance
                    Text(
                        if (endBal != null)
                            formatAmount(endBal, decimals = false)
                        else "Solde non renseigné (chargez un relevé)",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (endBal != null && endBal < 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )

                    if (endBal != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        val (dispoText, dispoColor) = when {
                            hasNegativeBudget ->
                                "Budgets négatifs à corriger" to MaterialTheme.colorScheme.error
                            incomeBudgetsSum == 0.0 && expenseBudgetsSum == 0.0 ->
                                "Budgets à définir pour calculer le disponible" to MaterialTheme.colorScheme.onSurfaceVariant
                            incomeBudgetsSum <= 0.0 ->
                                "Revenus manquants — disponible non calculable" to Color(0xFFE65100)
                            expenseBudgetsSum <= 0.0 ->
                                "Dépenses manquantes — calcul incomplet" to Color(0xFFE65100)
                            endBal < 0.0 ->
                                "Compte à découvert • 0 € disponible" to MaterialTheme.colorScheme.error
                            disponibleLibre < 0.0 && previsionnelFinDeMois < 0.0 ->
                                "0 € disponible • Risque de découvert (${formatAmount(previsionnelFinDeMois, decimals = false)})" to MaterialTheme.colorScheme.error
                            netAfterMargin < 0.0 ->
                                "0 € sans risque • Sous la marge de sécurité conseillée" to Color(0xFFE65100)
                            disponibleLibre < 1.0 ->
                                "0 € disponible sans risque" to MaterialTheme.colorScheme.onSurfaceVariant
                            else ->
                                "dont ${formatAmount(disponibleLibre, decimals = false)} disponible sans risque" to MaterialTheme.colorScheme.onSurfaceVariant
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = dispoText,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = dispoColor
                            )
                            IconButton(
                                onClick = { showDisponibleDetailDialog = true },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = "Détail du calcul",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                if (enableSavings) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Section Épargne
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "🏦 Épargne",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalIconButton(
                                onClick = { showHistoryDialog = true },
                                modifier = Modifier.size(34.dp),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                Icon(
                                    Icons.Default.BarChart,
                                    contentDescription = "Graphique d'historique",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            FilledTonalIconButton(
                                onClick = { showReviewWizard = true },
                                modifier = Modifier.size(34.dp),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Mettre à jour l'épargne",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        formatAmount(totalBalance, decimals = false),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (totalBalance < 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )

                    if (accounts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "dont ${formatAmount(futureSavingsSum, decimals = false)} d'épargne bloquée",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconButton(
                                onClick = { showSavingsAvailabilityDetailDialog = true },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = "Détail de la disponibilité de l'épargne",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                }

                if (enableGoals) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Section Projets de vie / Épargne mensuelle conseillée
                Column {
                    val margin = ((marginRateStr.toDoubleOrNull() ?: 10.0).coerceIn(0.0, 100.0)) / 100.0
                    val goalFundings = remember(accounts, goals, margin) {
                        calculateGoalFundings(accounts, goals, margin)
                    }
                    val monthlyEfforts = remember(goalFundings) {
                        calculateMonthlySavingsEffort(goalFundings)
                    }
                    val totalMonthlyEffort = monthlyEfforts.sumOf { it.monthlyAmount }

                    var showSavingsEffortDetail by remember { mutableStateOf(false) }

                    if (showSavingsEffortDetail) {
                        SavingsEffortDetailDialog(
                            monthlyEfforts = monthlyEfforts,
                            totalEffort = totalMonthlyEffort,
                            onDismiss = { showSavingsEffortDetail = false }
                        )
                    }

                    val currentMonthKey = getCurrentYearMonth()
                    val totalFundedInGoals = goalFundings.sumOf { it.fundedAmount }
                    val totalImmediateSavings = accounts.flatMap { it.getTranches() }
                        .filter { tr ->
                            val key = normalizeDateToYearMonth(tr.availabilityDate)
                            key == null || key <= currentMonthKey
                        }.sumOf { maxOf(0.0, it.amount) }
                    
                    val unallocatedImmediate = maxOf(0.0, totalImmediateSavings - totalFundedInGoals)
                    val areAllGoalsFunded = goals.isNotEmpty() && goalFundings.all { it.isFullyFunded }

                    // Header row (Emoji & Épargne mensuelle conseillée & Info button)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "🎯 Épargne mensuelle requise",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            IconButton(
                                onClick = { showSavingsEffortDetail = true },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = "Détail de l'épargne mensuelle requise",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Sum on the bottom row (same typography as Compte courant & Épargne)
                    Text(
                        text = if (areAllGoalsFunded || totalMonthlyEffort <= 0.01) "0 € / mois" else "${formatAmountValue(totalMonthlyEffort, decimals = false)} € / mois",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    val overdueTotal = monthlyEfforts.filter { it.isOverdue }.sumOf { it.remainingToFund }
                    val hasSmoothedCushion = monthlyEfforts.any { it.isCushionSmoothed }

                    // Subtitle for Funded / Overdue / Cushion / Surplus info
                    if (areAllGoalsFunded) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "🎉 Tous vos projets & provisions sont 100% financés !",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF2E7D32)
                            )
                            if (unallocatedImmediate > 0) {
                                Text(
                                    text = "Surplus disponible immédiatement : +${formatAmount(unallocatedImmediate, decimals = false)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    } else if (goals.isEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Aucun projet enregistré.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        TextButton(
                            onClick = { isAddingNewGoal = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Ajouter un premier projet")
                        }
                    } else {
                        Column(
                            modifier = Modifier.padding(top = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (overdueTotal > 0.01 && !showAllGoalsInDashboard) {
                                Text(
                                    text = "⚠️ Dont ${formatAmount(overdueTotal, decimals = false)} d'échéance dépassée",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            if (hasSmoothedCushion && !showAllGoalsInDashboard) {
                                Text(
                                    text = "Épargne de précaution lissée sur $CUSHION_SMOOTHING_MONTHS mois",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (unallocatedImmediate > 0) {
                                Text(
                                    text = "Surplus disponible immédiatement : +${formatAmount(unallocatedImmediate, decimals = false)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Collapsible toggle: "Voir les projets de vie (N)"
                    if (goals.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            TextButton(
                                onClick = { showAllGoalsInDashboard = !showAllGoalsInDashboard },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (showAllGoalsInDashboard) "Masquer projets & provisions" else "Voir projets & provisions (${goals.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = if (showAllGoalsInDashboard) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        // Expanded Goals List
                        if (showAllGoalsInDashboard) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                // Controls row outside of any tile: Margin & Add project
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    // Margin: percentage with small pencil icon next to it, no explanatory text
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { showEditMarginDialog = true }
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "Marge : $marginRateStr %",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Modifier la marge",
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    // Add project button
                                    FilledTonalIconButton(
                                        onClick = { isAddingNewGoal = true },
                                        modifier = Modifier.size(30.dp),
                                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    ) {
                                        Icon(
                                            Icons.Default.Add,
                                            contentDescription = "Ajouter un projet",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                monthlyEfforts.forEach { effort ->
                                    val funding = effort.goalFunding
                                    val goal = funding.goal
                                    val isCushion = isSecurityCushionGoal(goal)
                                    val totalTarget = funding.totalTargetWithMargin
                                    val fundedAmount = funding.fundedAmount
                                    val progress = if (totalTarget > 0) (fundedAmount / totalTarget).toFloat().coerceIn(0f, 1f) else 0f
                                    val progressPercent = (progress * 100).toInt()

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { selectedGoalForAction = goal }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(42.dp)
                                                    .background(
                                                        if (isCushion) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer,
                                                        RoundedCornerShape(12.dp)
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(if (isCushion && goal.emoji.isBlank()) "🛡️" else goal.emoji.ifBlank { "📌" }, fontSize = 18.sp)
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    val nameText = if (isCushion) "🛡️ ${goal.name} (Prioritaire)" else if (goal.targetDate != null) "${goal.name} (${formatTargetDate(goal.targetDate)})" else goal.name
                                                    Text(nameText, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                                    Text("$progressPercent%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                                }

                                                Spacer(modifier = Modifier.height(4.dp))

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        "${formatAmountValue(fundedAmount, decimals = false)} € / ${formatAmountValue(totalTarget, decimals = false)} €",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    if (margin > 0 && !isCushion) {
                                                        Text(
                                                            "Base : ${formatAmount(goal.targetAmount, decimals = false)}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontSize = 10.sp,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }

                                                Spacer(modifier = Modifier.height(4.dp))

                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(8.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxHeight()
                                                            .fillMaxWidth(fraction = progress)
                                                            .clip(CircleShape)
                                                            .background(if (isCushion) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary)
                                                    )
                                                }

                                                Spacer(modifier = Modifier.height(4.dp))

                                                if (effort.remainingToFund <= 0.01) {
                                                    Text(
                                                        "🎉 Objectif 100% financé !",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontSize = 10.sp,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                } else if (effort.remainingMonths != null) {
                                                    if (effort.remainingMonths > 0) {
                                                        Text(
                                                            "💡 À mettre de côté : ${formatAmountValue(effort.monthlyAmount, decimals = false)} € / mois (${effort.remainingMonths} mois restants)",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontSize = 10.sp,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    } else if (effort.remainingMonths == 0) {
                                                        Text(
                                                            "⚠️ Échéance ce mois-ci : ${formatAmount(effort.remainingToFund, decimals = false)} restant à financer",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontSize = 10.sp,
                                                            color = Color(0xFFE65100),
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    } else {
                                                        Text(
                                                            "⚠️ Échéance dépassée : ${formatAmount(effort.remainingToFund, decimals = false)} (inclus en entier)",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontSize = 10.sp,
                                                            color = MaterialTheme.colorScheme.error,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                } else if (effort.isCushionSmoothed) {
                                                    Text(
                                                        "💡 ${formatAmountValue(effort.monthlyAmount, decimals = false)} € / mois (lissé sur $CUSHION_SMOOTHING_MONTHS mois)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontSize = 10.sp,
                                                        color = MaterialTheme.colorScheme.tertiary,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                } else {
                                                    Text(
                                                        "💡 Reste à financer : ${formatAmount(effort.remainingToFund, decimals = false)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontSize = 9.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
        }

        // 📊 Card: Suivi des Budgets
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = CardDefaults.outlinedCardBorder()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "📊 Suivi des budgets",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    val showModeToggle = statsPeriodMonths > 1 && targetMonthsForPeriod.size > 1
                    val toggleAlpha by animateFloatAsState(
                        targetValue = if (showModeToggle) 1f else 0f,
                        label = "budgetStatsToggleAlpha"
                    )
                    val totalBg by animateColorAsState(
                        targetValue = if (!showMonthlyAverageInStats) MaterialTheme.colorScheme.primary else Color.Transparent,
                        label = "budgetStatsTotalBg"
                    )
                    val totalFg by animateColorAsState(
                        targetValue = if (!showMonthlyAverageInStats) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "budgetStatsTotalFg"
                    )
                    val avgBg by animateColorAsState(
                        targetValue = if (showMonthlyAverageInStats) MaterialTheme.colorScheme.primary else Color.Transparent,
                        label = "budgetStatsAvgBg"
                    )
                    val avgFg by animateColorAsState(
                        targetValue = if (showMonthlyAverageInStats) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "budgetStatsAvgFg"
                    )

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .alpha(toggleAlpha)
                            .testTag("budget_stats_mode_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(totalBg)
                                    .clickable(enabled = showModeToggle) { showMonthlyAverageInStats = false }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                                    .testTag("budget_stats_mode_total"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Total",
                                    fontSize = 11.sp,
                                    fontWeight = if (!showMonthlyAverageInStats) FontWeight.Bold else FontWeight.Medium,
                                    color = totalFg,
                                    maxLines = 1
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(avgBg)
                                    .clickable(enabled = showModeToggle) { showMonthlyAverageInStats = true }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                                    .testTag("budget_stats_mode_average"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Moy./mois",
                                    fontSize = 11.sp,
                                    fontWeight = if (showMonthlyAverageInStats) FontWeight.Bold else FontWeight.Medium,
                                    color = avgFg,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Period Choice Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = statsPeriodMonths == 1,
                        onClick = { statsPeriodMonths = 1 },
                        label = { Text("1 mois", fontSize = 11.sp, fontWeight = if (statsPeriodMonths == 1) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = statsPeriodMonths == 3,
                        onClick = { statsPeriodMonths = 3 },
                        label = { Text("3 mois", fontSize = 11.sp, fontWeight = if (statsPeriodMonths == 3) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = statsPeriodMonths == 6,
                        onClick = { statsPeriodMonths = 6 },
                        label = { Text("6 mois", fontSize = 11.sp, fontWeight = if (statsPeriodMonths == 6) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = statsPeriodMonths == 12,
                        onClick = { statsPeriodMonths = 12 },
                        label = { Text("1 an", fontSize = 11.sp, fontWeight = if (statsPeriodMonths == 12) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
                        modifier = Modifier.weight(1f)
                    )
                }

                val hasInsufficientHistory = statsPeriodMonths > 1 && loadedMonths.size < statsPeriodMonths
                AnimatedVisibility(
                    visible = hasInsufficientHistory,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    val periodLabel = if (statsPeriodMonths == 12) "1 an" else "$statsPeriodMonths mois"
                    val noticeText = if (loadedMonths.isEmpty()) {
                        "Aucun mois d'historique disponible pour $periodLabel."
                    } else {
                        val availLabel = if (loadedMonths.size == 1) "1 mois disponible" else "${loadedMonths.size} mois disponibles"
                        "Historique partiel : $availLabel sur $periodLabel."
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("budget_stats_partial_history_notice")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = noticeText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                val budgetCategories = remember(categories, transactions, targetMonthsForPeriod) {
                    val activeCats = categories.filter { it.isOutflowCategory() || it.isCreditCategory() || it.estimatedBudget > 0 }.toMutableList()
                    val existingIds = categories.map { it.id }.toSet()
                    val orphanedIds = transactions
                        .filter { it.importedAtMonth in targetMonthsForPeriod && it.categoryId != null && it.categoryId !in existingIds }
                        .mapNotNull { it.categoryId }
                        .distinct()
                    orphanedIds.forEach { orphanId ->
                        val matchingTxs = transactions.filter { it.importedAtMonth in targetMonthsForPeriod && it.categoryId == orphanId }
                        activeCats.add(
                            Category(
                                id = orphanId,
                                name = "Ancienne catégorie (#$orphanId)",
                                estimatedBudget = 0.0,
                                isDebitBudget = matchingTxs.count { it.isDebit } >= matchingTxs.size / 2
                            )
                        )
                    }
                    activeCats
                }

                val categoryStats = remember(budgetCategories, transactions, targetMonthsForPeriod, actualPeriodCount, categories) {
                    val periodTxs = transactions.filter { it.importedAtMonth in targetMonthsForPeriod }
                    budgetCategories.map { cat ->
                        val periodBudget = cat.estimatedBudget * actualPeriodCount
                        val catTxs = getCategoryPeriodTransactions(cat, periodTxs, categories)
                        val netRealized = if (cat.isCreditCategory()) {
                            // For income: credits (+) minus debits (-)
                            catTxs.sumOf { if (!it.isDebit) it.amount else -it.amount }
                        } else {
                            // For spending: debits (+) minus credits/refunds (-)
                            catTxs.sumOf { if (it.isDebit) it.amount else -it.amount }
                        }
                        Triple(cat, periodBudget, netRealized)
                    }.sortedByDescending { (_, periodBudget, netRealized) -> kotlin.math.abs(netRealized - periodBudget) }
                }

                val displayedStats = if (showAllCategoriesInStats) categoryStats else categoryStats.take(3)

                val useMonthlyAverage = statsPeriodMonths > 1 && showMonthlyAverageInStats
                val divisor = if (useMonthlyAverage) actualPeriodCount.toDouble() else 1.0

                if (budgetCategories.isEmpty()) {
                    Text("Aucune catégorie configurée.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    displayedStats.forEach { (cat, budget, realized) ->
                        val displayRealized = realized / divisor
                        val displayBudget = budget / divisor

                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedCategoryForDetail = cat }
                                .padding(vertical = 4.dp, horizontal = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${formatAmount(displayRealized, decimals = false)} / ${formatAmount(displayBudget, decimals = false)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            BudgetGaugeBar(
                                realized = displayRealized,
                                budget = displayBudget,
                                isCredit = cat.isCreditCategory() || cat.isSavingsCategory()
                            )
                        }
                    }

                    if (categoryStats.size > 3) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            TextButton(
                                onClick = { showAllCategoriesInStats = !showAllCategoriesInStats },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (showAllCategoriesInStats) "Réduire au top 3" else "Voir toutes les catégories (${categoryStats.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = if (showAllCategoriesInStats) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (isAddingNewGoal || selectedGoalForEdit != null) {
        val dialogLivingExpenses = remember(categories) {
            categories.filter { it.isDebitCategory() }.sumOf { it.estimatedBudget }
        }
        ProjectGoalDialog(
            goalToEdit = selectedGoalForEdit,
            monthlyLivingExpenses = dialogLivingExpenses,
            onSaveGoal = { goal ->
                viewModel.upsertProjectGoal(goal)
                selectedGoalForEdit = null
                isAddingNewGoal = false
            },
            onDeleteGoal = { id ->
                viewModel.deleteProjectGoal(id)
                selectedGoalForEdit = null
                isAddingNewGoal = false
            },
            onDismiss = {
                selectedGoalForEdit = null
                isAddingNewGoal = false
            }
        )
    }

    if (showReviewWizard) {
        AccountUpdateMenuDialog(
            accounts = accounts,
            accountHistory = accountHistory,
            onSaveAccount = { updatedAccount, date ->
                viewModel.upsertAccount(updatedAccount, date)
            },
            onDeleteAccount = { id ->
                viewModel.deleteAccount(id)
            },
            onDismiss = { showReviewWizard = false }
        )
    }

    if (showHistoryDialog) {
        AccountHistoryDialog(
            accountHistory = accountHistory,
            currentAccounts = accounts,
            onUpdateHistoryEntry = { viewModel.updateAccountHistory(it) },
            onDeleteHistoryEntry = { viewModel.deleteAccountHistoryEntry(it) },
            onDismiss = { showHistoryDialog = false }
        )
    }

    if (showEditMarginDialog) {
        var tempMarginStr by remember { mutableStateOf(marginRateStr) }
        val parsedMargin = tempMarginStr.replace(',', '.').toDoubleOrNull()
        val isMarginValid = parsedMargin != null && parsedMargin in 0.0..100.0
        AlertDialog(
            onDismissRequest = { showEditMarginDialog = false },
            title = { Text("Marge projets (%)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = tempMarginStr,
                        onValueChange = { input ->
                            tempMarginStr = input.filter { it.isDigit() || it == '.' || it == ',' }
                        },
                        label = { Text("Marge (0 à 100 %)") },
                        singleLine = true,
                        isError = tempMarginStr.isNotBlank() && !isMarginValid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (tempMarginStr.isNotBlank() && !isMarginValid) {
                        Text(
                            text = "Saisissez un pourcentage compris entre 0 et 100 %.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isMarginValid && parsedMargin != null) {
                            marginRateStr = kotlin.math.round(parsedMargin).toInt().toString()
                            activeProfile?.let { prof ->
                                profileViewModel.upsertProfile(prof.copy(safetyMargin = parsedMargin / 100.0))
                            }
                            showEditMarginDialog = false
                        }
                    },
                    enabled = isMarginValid
                ) {
                    Text("Enregistrer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditMarginDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }

    selectedGoalForAction?.let { goal ->
        val isCushion = isSecurityCushionGoal(goal)
        val isRecurring = GoalRecurrence.fromCode(goal.recurrence) != GoalRecurrence.NONE
        val nextDate = goal.getNextOccurrenceDate()
        AlertDialog(
            onDismissRequest = { selectedGoalForAction = null },
            icon = { Text(if (isCushion && goal.emoji.isBlank()) "🛡️" else goal.emoji.ifBlank { "🎯" }, fontSize = 28.sp) },
            title = { Text(goal.name, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isCushion) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("🛡️", fontSize = 22.sp)
                                Text(
                                    "L'épargne de précaution est une réserve permanente. Elle reste active en continu et ne peut pas être terminée.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    } else {
                        Text(
                            "Que souhaitez-vous faire avec cet élément ?",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (isRecurring && nextDate != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            ) {
                                Text(
                                    "Fréquence : ${GoalRecurrence.fromCode(goal.recurrence).label} — Prochaine occurrence suggérée : ${formatTargetDate(nextDate)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(8.dp),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isCushion) {
                        Button(
                            onClick = {
                                selectedGoalForEdit = goal
                                selectedGoalForAction = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ajuster l'épargne de précaution")
                        }

                        OutlinedButton(
                            onClick = { selectedGoalForAction = null },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Fermer")
                        }
                    } else {
                        if (isRecurring) {
                            Button(
                                onClick = {
                                    val updated = goal.copy(targetDate = nextDate)
                                    profileViewModel.upsertProjectGoal(updated)
                                    selectedGoalForAction = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Passer à l'occurrence suivante")
                            }
                        } else {
                            Button(
                                onClick = {
                                    profileViewModel.deleteProjectGoal(goal.id)
                                    selectedGoalForAction = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Marquer comme exécuté / réalisé")
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                selectedGoalForEdit = goal
                                selectedGoalForAction = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Modifier le projet")
                        }

                        TextButton(
                            onClick = { selectedGoalForAction = null },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Annuler")
                        }
                    }
                }
            },
            dismissButton = null
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountUpdateMenuDialog(
    accounts: List<Account>,
    accountHistory: List<AccountHistory>,
    onSaveAccount: (Account, String) -> Unit,
    onDeleteAccount: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var accountToEdit by remember { mutableStateOf<Account?>(null) }
    var showAddAccountForm by remember { mutableStateOf(false) }

    val todayWithTimeStr = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .systemBarsPadding()
            .imePadding()
            .fillMaxWidth(0.92f)
            .padding(vertical = 20.dp),
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Mise à jour des comptes")
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    "Sélectionnez un compte pour modifier son solde ou sa disponibilité par tranches, ou ajoutez un nouveau compte.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (accounts.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Aucun compte enregistré.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    accounts.forEach { acc ->
                        val lastHistory = accountHistory
                            .filter { it.accountName.equals(acc.name, ignoreCase = true) }
                            .maxByOrNull { it.date }

                        val lastUpdateDateStr = if (lastHistory != null) {
                            formatDisplayDateTime(lastHistory.date)
                        } else {
                            "Non renseignée"
                        }

                        Surface(
                            onClick = { accountToEdit = acc },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(14.dp)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(acc.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Dernière màj : $lastUpdateDateStr",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        formatAmount(acc.balance, decimals = false),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "Modifier",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = { showAddAccountForm = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ajouter un compte d'épargne", fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, shape = RoundedCornerShape(12.dp)) {
                Text("Fermer")
            }
        }
    )

    if (accountToEdit != null) {
        val acc = accountToEdit!!
        val lastHistoryDate = accountHistory
            .filter { it.accountName.equals(acc.name, ignoreCase = true) }
            .maxOfOrNull { it.date }

        AccountEditorDialog(
            accountToEdit = acc,
            showRecordDate = true,
            initialRecordDate = lastHistoryDate ?: todayWithTimeStr,
            onDismiss = { accountToEdit = null },
            onSave = { updatedAccount, recordDate ->
                onSaveAccount(updatedAccount, recordDate)
                accountToEdit = null
            },
            onDelete = {
                onDeleteAccount(acc.id)
                accountToEdit = null
            }
        )
    }

    if (showAddAccountForm) {
        AccountEditorDialog(
            accountToEdit = null,
            showRecordDate = true,
            initialRecordDate = todayWithTimeStr,
            onDismiss = { showAddAccountForm = false },
            onSave = { newAccount, recordDate ->
                onSaveAccount(newAccount, recordDate)
                showAddAccountForm = false
            }
        )
    }
}

fun generateMonthSequence(startMonthKey: String, endMonthKey: String): List<String> {
    if (startMonthKey.length < 7 || endMonthKey.length < 7) return listOf(startMonthKey, endMonthKey).distinct().sorted()
    val result = mutableListOf<String>()
    val sdf = SimpleDateFormat("yyyy-MM", Locale.getDefault())
    val cal = Calendar.getInstance()
    val endCal = Calendar.getInstance()

    try {
        val startDate = sdf.parse(startMonthKey.take(7))
        val endDate = sdf.parse(endMonthKey.take(7))
        if (startDate != null && endDate != null && startDate <= endDate) {
            cal.time = startDate
            endCal.time = endDate
            while (!cal.after(endCal)) {
                result.add(sdf.format(cal.time))
                cal.add(Calendar.MONTH, 1)
            }
            return result
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
    return listOf(startMonthKey, endMonthKey).distinct().sorted()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthYearDropdownSelector(
    label: String,
    selectedMonth: Int?,
    selectedYear: Int?,
    yearRange: List<Int>,
    onSelectionChanged: (month: Int?, year: Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    var monthExpanded by remember { mutableStateOf(false) }
    var yearExpanded by remember { mutableStateOf(false) }

    val monthText = if (selectedMonth != null) monthNames.getOrElse(selectedMonth - 1) { "" } else "Tout mois"
    val yearText = selectedYear?.toString() ?: "Toutes"

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ExposedDropdownMenuBox(
            expanded = monthExpanded,
            onExpandedChange = { monthExpanded = !monthExpanded },
            modifier = Modifier.weight(1.4f)
        ) {
            OutlinedTextField(
                value = monthText,
                onValueChange = {},
                readOnly = true,
                label = { Text(label, maxLines = 1, fontSize = 10.sp, softWrap = false) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = monthExpanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth(),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp)
            )
            ExposedDropdownMenu(
                expanded = monthExpanded,
                onDismissRequest = { monthExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Tous les mois", fontSize = 12.sp, maxLines = 1, softWrap = false) },
                    onClick = {
                        onSelectionChanged(null, selectedYear)
                        monthExpanded = false
                    }
                )
                monthNames.forEachIndexed { index, mName ->
                    DropdownMenuItem(
                        text = { Text(mName, fontSize = 12.sp, maxLines = 1, softWrap = false) },
                        onClick = {
                            val defaultYear = selectedYear ?: Calendar.getInstance().get(Calendar.YEAR)
                            onSelectionChanged(index + 1, defaultYear)
                            monthExpanded = false
                        }
                    )
                }
            }
        }

        ExposedDropdownMenuBox(
            expanded = yearExpanded,
            onExpandedChange = { yearExpanded = !yearExpanded },
            modifier = Modifier.weight(1f)
        ) {
            OutlinedTextField(
                value = yearText,
                onValueChange = {},
                readOnly = true,
                label = { Text("Année", maxLines = 1, fontSize = 10.sp, softWrap = false) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = yearExpanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth(),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp)
            )
            ExposedDropdownMenu(
                expanded = yearExpanded,
                onDismissRequest = { yearExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Toutes", fontSize = 12.sp, maxLines = 1, softWrap = false) },
                    onClick = {
                        onSelectionChanged(selectedMonth, null)
                        yearExpanded = false
                    }
                )
                yearRange.forEach { yr ->
                    DropdownMenuItem(
                        text = { Text(yr.toString(), fontSize = 12.sp, maxLines = 1, softWrap = false) },
                        onClick = {
                            val defaultMonth = selectedMonth ?: 1
                            onSelectionChanged(defaultMonth, yr)
                            yearExpanded = false
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountHistoryDialog(
    accountHistory: List<AccountHistory>,
    currentAccounts: List<Account>,
    onUpdateHistoryEntry: (AccountHistory) -> Unit,
    onDeleteHistoryEntry: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var depthRange by remember { mutableStateOf("1 an") }
    var showDetailedHistory by remember { mutableStateOf(false) }

    var selectedAccountNameFilter by remember { mutableStateOf<String?>(null) }

    // Month range filters
    var filterStartMonth by remember { mutableStateOf<Int?>(null) }
    var filterStartYear by remember { mutableStateOf<Int?>(null) }
    var filterEndMonth by remember { mutableStateOf<Int?>(null) }
    var filterEndYear by remember { mutableStateOf<Int?>(null) }

    // Amount range filters
    var minAmountFilterStr by remember { mutableStateOf("") }
    var maxAmountFilterStr by remember { mutableStateOf("") }

    var historyToEdit by remember { mutableStateOf<AccountHistory?>(null) }

    val processedHistory = remember(accountHistory) {
        if (accountHistory.isEmpty()) {
            emptyList()
        } else {
            accountHistory.sortedBy { it.date }
        }
    }

    val historyYearRange = remember(processedHistory) {
        val currentY = Calendar.getInstance().get(Calendar.YEAR)
        val yearsFromData = processedHistory.mapNotNull { it.date.split("-").firstOrNull()?.toIntOrNull() }
        val minY = yearsFromData.minOrNull() ?: currentY
        val maxY = (yearsFromData.maxOrNull() ?: currentY).coerceAtLeast(currentY + 1)
        (minY..maxY).toList()
    }

    val monthlyTotals = remember(processedHistory, currentAccounts) {
        val currentMonthKey = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
        if (processedHistory.isEmpty()) {
            listOf(Pair(currentMonthKey, currentAccounts.sumOf { it.balance }))
        } else {
            val historyByAccount = processedHistory.groupBy {
                if (it.accountId > 0) "id_${it.accountId}" else "name_${it.accountName.lowercase().trim()}"
            }
            val currentAccountKeys = currentAccounts.map {
                if (it.id > 0) "id_${it.id}" else "name_${it.name.lowercase().trim()}"
            }
            val allAccountKeys = (historyByAccount.keys + currentAccountKeys).distinct()

            val rawMonths = (processedHistory.map { it.date.take(7) } + currentMonthKey).distinct().sorted()
            val minMonth = rawMonths.first()
            val maxMonth = rawMonths.last()

            val allMonths = generateMonthSequence(minMonth, maxMonth)

            allMonths.map { mKey ->
                var totalForMonth = 0.0
                for (accKey in allAccountKeys) {
                    val accEntries = historyByAccount[accKey]
                    val latestEntry = accEntries?.lastOrNull { it.date.take(7) <= mKey }
                    if (latestEntry != null) {
                        totalForMonth += latestEntry.balance
                    } else if (mKey >= currentMonthKey) {
                        val currentAcc = currentAccounts.firstOrNull {
                            (it.id > 0 && "id_${it.id}" == accKey) || ("name_${it.name.lowercase().trim()}" == accKey)
                        }
                        if (currentAcc != null) {
                            totalForMonth += currentAcc.balance
                        }
                    }
                }
                Pair(mKey, totalForMonth)
            }
        }
    }

    val filteredHistory = remember(
        processedHistory,
        selectedAccountNameFilter,
        filterStartMonth,
        filterStartYear,
        filterEndMonth,
        filterEndYear,
        minAmountFilterStr,
        maxAmountFilterStr
    ) {
        val startKey = if (filterStartYear != null && filterStartMonth != null) "%04d-%02d".format(filterStartYear, filterStartMonth) else null
        val endKey = if (filterEndYear != null && filterEndMonth != null) "%04d-%02d".format(filterEndYear, filterEndMonth) else null

        val minAmount = minAmountFilterStr.replace(',', '.').toDoubleOrNull()
        val maxAmount = maxAmountFilterStr.replace(',', '.').toDoubleOrNull()

        processedHistory.filter { item ->
            val matchAccount = selectedAccountNameFilter == null || item.accountName.equals(selectedAccountNameFilter, ignoreCase = true)
            
            val itemMonthKey = item.date.take(7) // "YYYY-MM"
            val matchDateRange = (startKey == null || itemMonthKey >= startKey) && (endKey == null || itemMonthKey <= endKey)
            
            val matchAmountRange = (minAmount == null || item.balance >= minAmount) && (maxAmount == null || item.balance <= maxAmount)

            matchAccount && matchDateRange && matchAmountRange
        }.reversed()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.BarChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Historique")
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("6 mois", "1 an", "2 ans", "Tout").forEach { depth ->
                        FilterChip(
                            selected = (depthRange == depth),
                            onClick = { depthRange = depth },
                            label = { Text(depth, fontSize = 12.sp, maxLines = 1, softWrap = false) }
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "Évolution du Solde Cumulé (€)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        if (monthlyTotals.isEmpty()) {
                            Box(modifier = Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                                Text("Aucun historique pour le moment", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            val maxVal = (monthlyTotals.maxOfOrNull { kotlin.math.abs(it.second) } ?: 1.0).coerceAtLeast(100.0)
                            val displayTotals = when (depthRange) {
                                "6 mois" -> monthlyTotals.takeLast(6)
                                "1 an" -> monthlyTotals.takeLast(12)
                                "2 ans" -> monthlyTotals.takeLast(24)
                                else -> monthlyTotals
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceAround,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                displayTotals.forEach { (monthKey, total) ->
                                    val isNegTotal = total < 0.0
                                    val heightRatio = (kotlin.math.abs(total) / maxVal).toFloat().coerceIn(0.08f, 1f)
                                    val barTint = if (isNegTotal) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            formatAmount(total, decimals = false),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = barTint,
                                            maxLines = 1
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.5f)
                                                .height(90.dp),
                                            contentAlignment = Alignment.BottomCenter
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .fillMaxHeight(heightRatio)
                                                    .background(barTint, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            formatMonthLabel(monthKey).take(4),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                Button(
                    onClick = { showDetailedHistory = !showDetailedHistory },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        if (showDetailedHistory) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (showDetailedHistory) "Masquer l'historique détaillé" else "📋 Voir l'historique détaillé",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                if (showDetailedHistory) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Text("Filtrer l'historique :", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)

                        val uniqueAccountNames = remember(processedHistory) {
                            processedHistory.map { it.accountName }.distinct().sorted()
                        }
                        if (uniqueAccountNames.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = (selectedAccountNameFilter == null),
                                    onClick = { selectedAccountNameFilter = null },
                                    label = { Text("Tous", fontSize = 11.sp, maxLines = 1, softWrap = false) }
                                )
                                uniqueAccountNames.forEach { accName ->
                                    FilterChip(
                                        selected = (selectedAccountNameFilter == accName),
                                        onClick = { selectedAccountNameFilter = if (selectedAccountNameFilter == accName) null else accName },
                                        label = { Text(accName, fontSize = 11.sp, maxLines = 1, softWrap = false) }
                                    )
                                }
                            }
                        }

                        // Month range filter
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("📅 Plage de mois :", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            
                            // Quick presets
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val cal = Calendar.getInstance()
                                val curY = cal.get(Calendar.YEAR)
                                val curM = cal.get(Calendar.MONTH) + 1

                                val isAllMonths = filterStartMonth == null && filterStartYear == null && filterEndMonth == null && filterEndYear == null

                                FilterChip(
                                    selected = isAllMonths,
                                    onClick = {
                                        filterStartMonth = null; filterStartYear = null
                                        filterEndMonth = null; filterEndYear = null
                                    },
                                    label = { Text("Toutes dates", fontSize = 11.sp, maxLines = 1, softWrap = false) }
                                )
                                FilterChip(
                                    selected = filterStartYear == (if (curM >= 3) curY else curY - 1) && filterStartMonth == (if (curM >= 3) curM - 2 else curM + 10),
                                    onClick = {
                                        val startCal = Calendar.getInstance().apply { add(Calendar.MONTH, -2) }
                                        filterStartMonth = startCal.get(Calendar.MONTH) + 1
                                        filterStartYear = startCal.get(Calendar.YEAR)
                                        filterEndMonth = curM
                                        filterEndYear = curY
                                    },
                                    label = { Text("3 mois", fontSize = 11.sp, maxLines = 1, softWrap = false) }
                                )
                                FilterChip(
                                    selected = filterStartYear == (if (curM >= 6) curY else curY - 1) && filterStartMonth == (if (curM >= 6) curM - 5 else curM + 7),
                                    onClick = {
                                        val startCal = Calendar.getInstance().apply { add(Calendar.MONTH, -5) }
                                        filterStartMonth = startCal.get(Calendar.MONTH) + 1
                                        filterStartYear = startCal.get(Calendar.YEAR)
                                        filterEndMonth = curM
                                        filterEndYear = curY
                                    },
                                    label = { Text("6 mois", fontSize = 11.sp, maxLines = 1, softWrap = false) }
                                )
                            }

                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Du :", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(32.dp))
                                    MonthYearDropdownSelector(
                                        label = "Mois",
                                        selectedMonth = filterStartMonth,
                                        selectedYear = filterStartYear,
                                        yearRange = historyYearRange,
                                        onSelectionChanged = { m, y ->
                                            filterStartMonth = m
                                            filterStartYear = y
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Au :", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(32.dp))
                                    MonthYearDropdownSelector(
                                        label = "Mois",
                                        selectedMonth = filterEndMonth,
                                        selectedYear = filterEndYear,
                                        yearRange = historyYearRange,
                                        onSelectionChanged = { m, y ->
                                            filterEndMonth = m
                                            filterEndYear = y
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // Amount range filter
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("💰 Plage de montant (€) :", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = minAmountFilterStr,
                                    onValueChange = { minAmountFilterStr = it },
                                    label = { Text("Montant min", maxLines = 1, fontSize = 11.sp, softWrap = false) },
                                    placeholder = { Text("ex: 500", maxLines = 1, fontSize = 11.sp, softWrap = false) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = maxAmountFilterStr,
                                    onValueChange = { maxAmountFilterStr = it },
                                    label = { Text("Montant max", maxLines = 1, fontSize = 11.sp, softWrap = false) },
                                    placeholder = { Text("ex: 3000", maxLines = 1, fontSize = 11.sp, softWrap = false) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        val isAnyFilterActive = selectedAccountNameFilter != null ||
                                filterStartMonth != null || filterStartYear != null ||
                                filterEndMonth != null || filterEndYear != null ||
                                minAmountFilterStr.isNotBlank() || maxAmountFilterStr.isNotBlank()

                        if (isAnyFilterActive) {
                            TextButton(
                                onClick = {
                                    selectedAccountNameFilter = null
                                    filterStartMonth = null; filterStartYear = null
                                    filterEndMonth = null; filterEndYear = null
                                    minAmountFilterStr = ""
                                    maxAmountFilterStr = ""
                                },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Réinitialiser tous les filtres", fontSize = 11.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Résultats (${filteredHistory.size} entrées) :",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        if (filteredHistory.isEmpty()) {
                            Text("Aucune entrée ne correspond aux filtres.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            filteredHistory.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.accountName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                        Text("Date : ${formatDisplayDateTime(item.date)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(formatAmount(item.balance, decimals = false), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                                        IconButton(onClick = { historyToEdit = item }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.Edit, contentDescription = "Modifier", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(onClick = { onDeleteHistoryEntry(item.id) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Supprimer", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fermer")
            }
        }
    )

    if (historyToEdit != null) {
        val item = historyToEdit!!
        var editName by remember(item.id) { mutableStateOf(item.accountName) }
        var editBalance by remember(item.id) { mutableStateOf(String.format(Locale.US, "%.2f", item.balance)) }
        var editDate by remember(item.id) { mutableStateOf(item.date) }

        val context = LocalContext.current
        fun showHistoryDatePicker() {
            val calPicker = Calendar.getInstance()
            val dateOnly = editDate.takeWhile { it != ' ' && it != 'T' }
            val parts = dateOnly.split("-", "/")
            if (parts.size >= 3) {
                val y = parts[0].take(4).toIntOrNull()
                val m = parts[1].toIntOrNull()
                val d = parts[2].take(2).toIntOrNull()
                if (y != null && m != null && d != null) {
                    calPicker.set(y, m - 1, d)
                }
            }
            val timePart = if (editDate.contains(" ")) {
                editDate.substringAfter(" ")
            } else if (editDate.contains("T")) {
                editDate.substringAfter("T")
            } else {
                ""
            }

            android.app.DatePickerDialog(
                context,
                { _, year, monthOfYear, dayOfMonth ->
                    val formattedDate = "%04d-%02d-%02d".format(year, monthOfYear + 1, dayOfMonth)
                    editDate = if (timePart.isNotBlank()) "$formattedDate $timePart" else formattedDate
                },
                calPicker.get(Calendar.YEAR),
                calPicker.get(Calendar.MONTH),
                calPicker.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        AlertDialog(
            onDismissRequest = { historyToEdit = null },
            title = { Text("Modifier l'entrée d'historique") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Nom du compte") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = editBalance,
                        onValueChange = { editBalance = it },
                        label = { Text("Solde (€)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = formatDisplayDateTime(editDate),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Date de mise à jour") },
                        trailingIcon = {
                            IconButton(onClick = { showHistoryDatePicker() }) {
                                Icon(Icons.Default.CalendarMonth, contentDescription = "Choisir la date", tint = MaterialTheme.colorScheme.primary)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showHistoryDatePicker() },
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val bal = editBalance.replace(',', '.').toDoubleOrNull()
                        if (editName.isNotBlank() && bal != null && editDate.isNotBlank()) {
                            onUpdateHistoryEntry(item.copy(accountName = editName.trim(), balance = bal, date = editDate.trim()))
                            historyToEdit = null
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Enregistrer")
                }
            },
            dismissButton = {
                TextButton(onClick = { historyToEdit = null }) {
                    Text("Annuler")
                }
            }
        )
    }
}

fun formatBalanceDate(balanceDate: String?, monthKey: String?): String {
    val monthsFr = arrayOf(
        "janvier", "février", "mars", "avril", "mai", "juin",
        "juillet", "août", "septembre", "octobre", "novembre", "décembre"
    )

    if (!balanceDate.isNullOrBlank()) {
        val trimmed = balanceDate.trim()
        val regexDmy = Regex("""^(\d{1,2})[/.-](\d{1,2})[/.-](\d{4})$""")
        val matchDmy = regexDmy.matchEntire(trimmed)
        if (matchDmy != null) {
            val day = matchDmy.groupValues[1].toIntOrNull() ?: 1
            val monthIdx = (matchDmy.groupValues[2].toIntOrNull() ?: 1) - 1
            val year = matchDmy.groupValues[3]
            if (monthIdx in 0..11) {
                return "au $day ${monthsFr[monthIdx]} $year"
            }
        }

        val regexYmd = Regex("""^(\d{4})[/.-](\d{1,2})[/.-](\d{1,2})$""")
        val matchYmd = regexYmd.matchEntire(trimmed)
        if (matchYmd != null) {
            val year = matchYmd.groupValues[1]
            val monthIdx = (matchYmd.groupValues[2].toIntOrNull() ?: 1) - 1
            val day = matchYmd.groupValues[3].toIntOrNull() ?: 1
            if (monthIdx in 0..11) {
                return "au $day ${monthsFr[monthIdx]} $year"
            }
        }

        if (trimmed.startsWith("au ", ignoreCase = true)) {
            return trimmed
        }
        return "au $trimmed"
    }

    if (!monthKey.isNullOrBlank()) {
        val regexMonth = Regex("""^(\d{4})-(\d{2})$""")
        val matchMonth = regexMonth.matchEntire(monthKey.trim())
        if (matchMonth != null) {
            val year = matchMonth.groupValues[1]
            val monthIdx = (matchMonth.groupValues[2].toIntOrNull() ?: 1) - 1
            if (monthIdx in 0..11) {
                return "au mois de ${monthsFr[monthIdx]} $year"
            }
        }
        return "au ${formatMonthLabel(monthKey)}"
    }

    return ""
}

@Composable
fun BudgetGaugeBar(
    realized: Double,
    budget: Double,
    modifier: Modifier = Modifier,
    isCredit: Boolean = false
) {
    val minVal = minOf(0.0, realized)
    val maxVal = maxOf(budget, realized)
    val span = (maxVal - minVal).coerceAtLeast(1.0)

    val pos0 = ((0.0 - minVal) / span).toFloat().coerceIn(0f, 1f)
    val posRealized = ((realized - minVal) / span).toFloat().coerceIn(0f, 1f)
    val posBudget = ((budget - minVal) / span).toFloat().coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        val widthPx = maxWidth

        if (realized >= 0) {
            val startX = widthPx * pos0
            val endX = widthPx * posRealized
            val barWidth = (endX - startX).coerceAtLeast(0.dp)
            val barColor = if (isCredit) {
                if (budget > 0 && realized >= budget) Color(0xFF2E7D32)
                else MaterialTheme.colorScheme.primary
            } else {
                if (budget > 0 && realized > budget) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary
            }
            Box(
                modifier = Modifier
                    .offset(x = startX)
                    .width(barWidth)
                    .fillMaxHeight()
                    .background(barColor)
            )
        } else {
            val startX = widthPx * posRealized
            val endX = widthPx * pos0
            val barWidth = (endX - startX).coerceAtLeast(0.dp)
            Box(
                modifier = Modifier
                    .offset(x = startX)
                    .width(barWidth)
                    .fillMaxHeight()
                    .background(
                        if (isCredit) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.tertiary
                    )
            )
        }

        // Objectif Line Marker
        Box(
            modifier = Modifier
                .offset(x = (widthPx * posBudget - 1.dp).coerceIn(0.dp, widthPx - 2.dp))
                .width(2.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.onSurface)
        )

        // Zero Line Marker if realized < 0
        if (realized < 0) {
            Box(
                modifier = Modifier
                    .offset(x = (widthPx * pos0 - 1.dp).coerceIn(0.dp, widthPx - 2.dp))
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.outline)
            )
        }
    }
}

fun normalizeForCategoryMatch(s: String): String {
    val n = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
    return n.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .lowercase(Locale.FRENCH)
        .replace("œ", "oe")
        .replace("æ", "ae")
        .replace("ç", "c")
        .replace(Regex("[^a-z0-9]"), "")
        .trim()
}

fun getCategoryPeriodTransactions(
    category: Category,
    periodTxs: List<BankTransaction>,
    allCategories: List<Category>
): List<BankTransaction> {
    val targetNorm = normalizeForCategoryMatch(category.name)
    return periodTxs.filter { tx ->
        if (tx.categoryId == category.id) return@filter true
        if (tx.categoryId != null) {
            val otherCat = allCategories.firstOrNull { it.id == tx.categoryId }
            if (otherCat != null && normalizeForCategoryMatch(otherCat.name) == targetNorm) {
                return@filter true
            }
        }
        false
    }.sortedWith(
        compareByDescending<BankTransaction> { it.date }
            .thenByDescending { it.id }
    )
}


