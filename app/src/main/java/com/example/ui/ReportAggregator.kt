package com.example.ui

import com.example.data.Account
import com.example.data.AccountHistory
import com.example.data.BankTransaction
import com.example.data.Category
import com.example.data.CheckingBalance
import com.example.data.ProjectGoal
import com.example.data.formatAmount
import com.example.data.getTranches
import com.example.data.isCreditCategory
import com.example.data.isDebitCategory
import com.example.data.isOutflowCategory
import com.example.data.isSavingsCategory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

enum class ReportHistoryRange(val label: String, val maxMonths: Int?) {
    LAST_3M("3M", 3),
    LAST_6M("6M", 6),
    LAST_12M("12M", 12),
    ALL("Tout", null)
}

enum class ReportSection {
    BUDGET,
    SAVINGS,
    ADVICE,
    ROUTINE
}

enum class RoutineStatus(val label: String) {
    VALIDATED("À jour"),
    IN_PROGRESS("En attente"),
    TODO("À importer")
}

data class ReportCategoryRow(
    val name: String,
    val isCredit: Boolean,
    val isSavings: Boolean = false,
    val budgeted: Double,
    val realized: Double
) {
    val variance: Double get() = if (isCredit || isSavings) realized - budgeted else budgeted - realized
}

data class ReportAccountRow(
    val name: String,
    val totalBalance: Double,
    val lockedBalance: Double
)

data class ReportRoutineStep(
    val label: String,
    val done: Boolean,
    val detail: String
)

data class ReportMonthlyFlowPoint(
    val monthKey: String,
    val shortLabel: String,
    val income: Double,
    val expense: Double,
    val net: Double
)

data class ReportSavingsPoint(
    val monthKey: String,
    val shortLabel: String,
    val totalSavings: Double
)

data class MonthlyReportSnapshot(
    val profileName: String,
    val generatedDateLabel: String,
    val currentCalendarMonthKey: String,
    val activeMonthKey: String,
    val activeMonthLabel: String,
    val historyRange: ReportHistoryRange,
    val enableSavings: Boolean = true,
    val enableGoals: Boolean = true,
    // Trésorerie & Budget
    val hasCheckingBalance: Boolean,
    val checkingBalance: Double,
    val incomeBudgeted: Double,
    val expenseBudgeted: Double,
    val plannedNet: Double,
    val previsionnelFinDeMois: Double,
    val forecastEndLabel: String,
    val disponibleLibre: Double,
    val hasRealizedData: Boolean,
    val incomeRealized: Double,
    val expenseRealized: Double,
    val realizedNet: Double,
    val categoryRows: List<ReportCategoryRow>,
    // Épargne & Projets
    val totalSavings: Double,
    val immediateSavings: Double,
    val lockedSavings: Double,
    val accountRows: List<ReportAccountRow>,
    val goalEfforts: List<GoalMonthlyEffort>,
    val totalMonthlyEffort: Double,
    val overdueGoalsCount: Int,
    val overdueTotal: Double,
    val hasSmoothedCushion: Boolean,
    // Conseils
    val advices: List<FinancialAdvice>,
    val alertCount: Int,
    // Routine du mois
    val routineStatus: RoutineStatus,
    val routineTotalTx: Int,
    val routineUncategorizedTx: Int,
    val routinePendingTx: Int,
    val validatedMonthsCount: Int,
    val routineSteps: List<ReportRoutineStep>,
    // Historique filtré
    val flowHistory: List<ReportMonthlyFlowPoint>,
    val savingsHistory: List<ReportSavingsPoint>
)

private val shortMonthAbbrevs = listOf(
    "", "Jan", "Fév", "Mar", "Avr", "Mai", "Juin",
    "Juil", "Août", "Sep", "Oct", "Nov", "Déc"
)

fun formatShortMonthLabel(monthKey: String, includeYear: Boolean = false): String {
    val parts = monthKey.split("-")
    if (parts.size != 2) return monthKey
    val monthNum = parts[1].toIntOrNull() ?: return monthKey
    val abbr = if (monthNum in 1..12) shortMonthAbbrevs[monthNum] else monthKey
    return if (includeYear) "$abbr ${parts[0].takeLast(2)}" else abbr
}

fun buildMonthlyReportSnapshot(
    profileName: String,
    safetyMargin: Double,
    categories: List<Category>,
    transactions: List<BankTransaction>,
    checkingBalances: List<CheckingBalance>,
    accounts: List<Account>,
    accountHistory: List<AccountHistory>,
    goals: List<ProjectGoal>,
    historyRange: ReportHistoryRange,
    enableSavings: Boolean = true,
    enableGoals: Boolean = true
): MonthlyReportSnapshot {
    val useSavings = enableSavings
    val useGoals = enableSavings && enableGoals
    val currentCalendarMonth = getCurrentYearMonth()
    val generatedDateLabel = SimpleDateFormat("d MMM yyyy", Locale.FRENCH).format(Date())

    // Détermine le mois de référence actif pour la routine et le réalisé :
    // Priorité au mois révolu ayant des opérations en attente le plus récent,
    // sinon au dernier mois révolu renseigné, sinon au dernier mois révolu.
    val txMonths = transactions
        .map { it.importedAtMonth }
        .filter { it.length >= 7 && it < currentCalendarMonth }
        .distinct()
    val balanceMonths = checkingBalances
        .map { it.monthKey }
        .filter { it.length >= 7 && it < currentCalendarMonth }
        .distinct()
    val allKnownMonths = (txMonths + balanceMonths).distinct().sorted()

    val latestPendingMonth = transactions
        .filter { !it.isValidated && it.importedAtMonth.length >= 7 && it.importedAtMonth < currentCalendarMonth }
        .maxByOrNull { it.importedAtMonth }?.importedAtMonth

    val activeMonthKey = when {
        latestPendingMonth != null -> latestPendingMonth
        allKnownMonths.isNotEmpty() -> allKnownMonths.last()
        else -> getDefaultRoutineMonthKey()
    }
    val activeMonthLabel = formatMonthLabel(activeMonthKey)

    // Trésorerie & Budgets (même formule exacte que l'Accueil)
    val latestBalance = checkingBalances.maxByOrNull { it.monthKey }
    val hasCheckingBalance = latestBalance?.endBalance != null || latestBalance?.startBalance != null
    val checkingBalance = latestBalance?.endBalance ?: latestBalance?.startBalance ?: 0.0
    val incomeBudgeted = categories.filter { it.isCreditCategory() }.sumOf { it.estimatedBudget }
    val savingsBudgeted = categories.filter { it.isSavingsCategory() }.sumOf { it.estimatedBudget }
    val expenseBudgeted = categories.filter { it.isOutflowCategory() }.sumOf { it.estimatedBudget }
    val plannedNet = incomeBudgeted - expenseBudgeted
    val margeDeSecurite = incomeBudgeted * 0.20
    val previsionnelFinDeMois = checkingBalance + incomeBudgeted - expenseBudgeted
    val forecastMonthKey = resolveForecastMonthKey(
        latestBalance?.balanceDate,
        latestBalance?.monthKey,
        latestBalance?.isValidatedMonth == true
    )
    val forecastEndLabel = formatForecastEndLabel(forecastMonthKey)
    // Disponible sans risque (Formule A) : plafonné par le reste avant revenus et par le net prévisionnel après marge de sécurité
    val rawDisponible = min(
        checkingBalance - expenseBudgeted,
        previsionnelFinDeMois - margeDeSecurite
    )
    val disponibleLibre = min(rawDisponible, checkingBalance)

    // Réalisé du mois actif
    val activeMonthTx = transactions.filter { it.importedAtMonth == activeMonthKey }
    val hasRealizedData = activeMonthTx.isNotEmpty()
    val incomeRealized = activeMonthTx.filter { !it.isDebit }.sumOf { it.amount }
    val expenseRealized = activeMonthTx.filter { it.isDebit }.sumOf { it.amount }
    val realizedNet = incomeRealized - expenseRealized

    val categoryRows = categories.map { cat ->
        val isCredit = cat.isCreditCategory()
        val catTx = activeMonthTx.filter { it.categoryId == cat.id }
        val realized = if (isCredit) {
            catTx.sumOf { if (!it.isDebit) it.amount else -it.amount }
        } else {
            catTx.sumOf { if (it.isDebit) it.amount else -it.amount }
        }
        ReportCategoryRow(
            name = cat.name,
            isCredit = isCredit,
            isSavings = cat.isSavingsCategory(),
            budgeted = cat.estimatedBudget,
            realized = realized
        )
    }.filter { abs(it.budgeted) > 0.01 || abs(it.realized) > 0.01 }
        .sortedWith(compareBy<ReportCategoryRow> { it.isCredit }.thenByDescending { abs(it.realized - it.budgeted) })

    // Épargne & Projets
    val totalSavings = accounts.sumOf { it.balance }
    val accountRows = accounts.map { acc ->
        val locked = acc.getTranches().filter { tr ->
            val key = normalizeDateToYearMonth(tr.availabilityDate)
            key != null && key > currentCalendarMonth
        }.sumOf { it.amount }
        ReportAccountRow(
            name = acc.name,
            totalBalance = acc.balance,
            lockedBalance = locked
        )
    }.sortedByDescending { it.totalBalance }

    val lockedSavings = accountRows.sumOf { it.lockedBalance }
    val immediateSavings = totalSavings - lockedSavings

    val marginRate = safetyMargin.coerceIn(0.0, 1.0)
    val goalFundings = if (useGoals) calculateGoalFundings(accounts, goals, marginRate) else emptyList()
    val goalEfforts = if (useGoals) calculateMonthlySavingsEffort(goalFundings, currentCalendarMonth) else emptyList()
    val totalMonthlyEffort = goalEfforts.sumOf { it.monthlyAmount }
    val overdueEfforts = goalEfforts.filter { it.isOverdue }
    val overdueTotal = overdueEfforts.sumOf { it.remainingToFund }
    val hasSmoothedCushion = goalEfforts.any { it.isCushionSmoothed }

    // Conseils actifs (moteur unifié)
    val advices = buildFinancialAdvices(
        checkingBalance = checkingBalance,
        hasCheckingBalance = hasCheckingBalance,
        incomeBudgetsSum = incomeBudgeted,
        expenseBudgetsSum = expenseBudgeted,
        categories = categories,
        accounts = accounts,
        goals = goals,
        savingsBudgetsSum = savingsBudgeted,
        marginRate = marginRate,
        forecastMonthKey = forecastMonthKey,
        enableSavings = useSavings,
        enableGoals = useGoals
    )
    val alertCount = advices.count { it.type != FinancialAdviceType.HEALTHY_BUDGET }

    // Routine du mois actif (état purement constaté)
    val activeMonthChecking = checkingBalances.firstOrNull { it.monthKey == activeMonthKey }
    val routineTotalTx = activeMonthTx.size
    val routineUncategorizedTx = activeMonthTx.count { it.categoryId == null }
    val routinePendingTx = activeMonthTx.count { !it.isValidated }
    val isReviewDone = activeMonthChecking?.isValidatedMonth == true
    val hasActiveBalance = activeMonthChecking?.endBalance != null || activeMonthChecking?.startBalance != null
    val validatedMonthsCount = transactions
        .filter { it.importedAtMonth.length >= 7 }
        .groupBy { it.importedAtMonth }
        .count { (_, txs) -> txs.isNotEmpty() && txs.all { it.isValidated } }

    val routineStatus = when {
        routineTotalTx > 0 && routinePendingTx == 0 -> RoutineStatus.VALIDATED
        routineTotalTx > 0 || hasActiveBalance -> RoutineStatus.IN_PROGRESS
        else -> RoutineStatus.TODO
    }

    val routineSteps = listOf(
        ReportRoutineStep(
            label = "Relevé importé",
            done = routineTotalTx > 0,
            detail = if (routineTotalTx > 0) "$routineTotalTx opération${if (routineTotalTx > 1) "s" else ""}" else "Aucun relevé"
        ),
        ReportRoutineStep(
            label = "Opérations à jour",
            done = routineTotalTx > 0 && routinePendingTx == 0,
            detail = when {
                routineTotalTx == 0 -> "À importer"
                routinePendingTx == 0 -> "À jour"
                else -> "$routinePendingTx en attente"
            }
        ),
        ReportRoutineStep(
            label = "Solde courant",
            done = hasActiveBalance,
            detail = if (hasActiveBalance) formatAmount(activeMonthChecking?.endBalance ?: activeMonthChecking?.startBalance ?: 0.0, decimals = false) else "Non renseigné"
        ),
        ReportRoutineStep(
            label = "Bilan du mois",
            done = isReviewDone,
            detail = if (isReviewDone) "Bilan fait" else "À faire"
        )
    )

    // Historique 1 : Flux mensuels (Revenus, Dépenses, Solde net) sur les mois révolus
    val rawFlowPoints = transactions
        .filter { it.importedAtMonth.length >= 7 && it.importedAtMonth < currentCalendarMonth }
        .groupBy { it.importedAtMonth.take(7) }
        .toSortedMap()
        .map { (monthKey, txs) ->
            val inc = txs.filter { !it.isDebit }.sumOf { it.amount }
            val exp = txs.filter { it.isDebit }.sumOf { it.amount }
            ReportMonthlyFlowPoint(
                monthKey = monthKey,
                shortLabel = formatShortMonthLabel(monthKey),
                income = inc,
                expense = exp,
                net = inc - exp
            )
        }
    val flowHistory = applyHistoryRange(rawFlowPoints, historyRange)

    // Historique 2 : Patrimoine d'épargne (carry-forward par compte pour éviter toute chute artificielle)
    val historyByMonth = accountHistory
        .filter { it.date.length >= 7 }
        .groupBy { it.date.take(7) }

    val savingsTimelineMonths = (historyByMonth.keys + rawFlowPoints.map { it.monthKey } + currentCalendarMonth)
        .filter { it.length >= 7 }
        .distinct()
        .sorted()

    val latestPerAccountKey = mutableMapOf<String, Double>()
    val rawSavingsPoints = mutableListOf<ReportSavingsPoint>()

    if (accountHistory.isNotEmpty() || accounts.isNotEmpty()) {
        for (monthKey in savingsTimelineMonths) {
            val entries = historyByMonth[monthKey].orEmpty().sortedBy { it.date }
            entries.forEach { entry ->
                val accKey = if (entry.accountId > 0) "id:${entry.accountId}" else "name:${entry.accountName}"
                latestPerAccountKey[accKey] = entry.balance
            }

            val totalForMonth = if (monthKey == currentCalendarMonth && accounts.isNotEmpty()) {
                totalSavings
            } else if (latestPerAccountKey.isNotEmpty()) {
                latestPerAccountKey.values.sum()
            } else {
                continue
            }

            rawSavingsPoints.add(
                ReportSavingsPoint(
                    monthKey = monthKey,
                    shortLabel = formatShortMonthLabel(monthKey),
                    totalSavings = totalForMonth
                )
            )
        }
    }
    val savingsHistory = applyHistoryRange(rawSavingsPoints, historyRange)

    return MonthlyReportSnapshot(
        profileName = profileName.ifBlank { "Mon budget" },
        generatedDateLabel = generatedDateLabel,
        currentCalendarMonthKey = currentCalendarMonth,
        activeMonthKey = activeMonthKey,
        activeMonthLabel = activeMonthLabel,
        historyRange = historyRange,
        enableSavings = useSavings,
        enableGoals = useGoals,
        hasCheckingBalance = hasCheckingBalance,
        checkingBalance = checkingBalance,
        incomeBudgeted = incomeBudgeted,
        expenseBudgeted = expenseBudgeted,
        plannedNet = plannedNet,
        previsionnelFinDeMois = previsionnelFinDeMois,
        forecastEndLabel = forecastEndLabel,
        disponibleLibre = disponibleLibre,
        hasRealizedData = hasRealizedData,
        incomeRealized = incomeRealized,
        expenseRealized = expenseRealized,
        realizedNet = realizedNet,
        categoryRows = categoryRows,
        totalSavings = totalSavings,
        immediateSavings = immediateSavings,
        lockedSavings = lockedSavings,
        accountRows = accountRows,
        goalEfforts = goalEfforts,
        totalMonthlyEffort = totalMonthlyEffort,
        overdueGoalsCount = overdueEfforts.size,
        overdueTotal = overdueTotal,
        hasSmoothedCushion = hasSmoothedCushion,
        advices = advices,
        alertCount = alertCount,
        routineStatus = routineStatus,
        routineTotalTx = routineTotalTx,
        routineUncategorizedTx = routineUncategorizedTx,
        routinePendingTx = routinePendingTx,
        validatedMonthsCount = validatedMonthsCount,
        routineSteps = routineSteps,
        flowHistory = flowHistory,
        savingsHistory = savingsHistory
    )
}

private fun <T> applyHistoryRange(items: List<T>, range: ReportHistoryRange): List<T> {
    val limit = range.maxMonths ?: return items
    return if (items.size <= limit) items else items.takeLast(limit)
}
