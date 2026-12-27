package com.example.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.Account
import com.example.data.Category
import com.example.data.ProjectGoal
import com.example.data.formatAmount
import com.example.data.getTranches
import com.example.data.isSavingsCategory
import kotlin.math.abs

enum class FinancialAdviceType {
    ABNORMAL_NEGATIVE_BUDGET,
    NO_BUDGET_CONFIGURED,
    MISSING_INCOME,
    MISSING_EXPENSES,
    MISSING_CHECKING_BALANCE,
    ABNORMAL_NEGATIVE_SAVINGS,
    OVERDRAFT_CHECKING,
    NEGATIVE_FORECAST,
    LOW_SAFETY_BUFFER,
    SURPLUS_CHECKING_TO_SAVINGS,
    DEFICIT_BUDGET,
    OVERDUE_GOALS,
    SAVINGS_BUDGET_UNDER_TARGET,
    SAVINGS_BUDGET_OVER_TARGET,
    SAVINGS_EFFORT_OPTIMIZATION,
    CUSHION_SECURITY,
    CUSHION_TOO_LOW,
    CUSHION_TOO_HIGH,
    HEALTHY_BUDGET
}

enum class QuickBudgetTab {
    REVENUES,
    EXPENSES,
    SAVINGS
}

data class CushionTierMetric(
    val months: Int,
    val amountText: String
)

data class AdviceProgressMetric(
    val currentText: String,
    val targetText: String,
    val progress: Float,
    val etaText: String,
    val paceText: String = ""
)

data class HealthyBalanceMetric(
    val incomeMonthly: Double,
    val expensesMonthly: Double,
    val savingsMonthly: Double,
    val showSavingsRow: Boolean,
    val remainingMonthly: Double,
    val requiredSavingsMonthly: Double,
    val showRequiredComparison: Boolean
)

data class SavingsEffortGapMetric(
    val recommendedMonthly: Double,
    val capacityMonthly: Double
)

data class FinancialAdvice(
    val id: String,
    val type: FinancialAdviceType,
    val title: String,
    val badgeText: String,
    val badgeColor: Color,
    val icon: ImageVector,
    val highlightAmountText: String,
    val highlightSublabel: String,
    val isPositiveHighlight: Boolean,
    val keyMetrics: List<Pair<String, String>>,
    val shortSummary: String,
    val primaryActionLabel: String?,
    val secondaryActionLabel: String? = null,
    val tertiaryActionLabel: String? = null,
    val surplusValue: Double = 0.0,
    val coverTransferAmount: Double = 0.0,
    val deficitValue: Double = 0.0,
    val requiresAccountCreation: Boolean = false,
    val cushionTiers: List<CushionTierMetric> = emptyList(),
    val progressMetric: AdviceProgressMetric? = null,
    val healthyBalanceMetric: HealthyBalanceMetric? = null,
    val effortGapMetric: SavingsEffortGapMetric? = null
)

/**
 * Génère de manière exhaustive les conseils et alertes d'anomalies financières.
 * Priorise la détection de données incohérentes ou manquantes avant toute recommandation d'optimisation.
 */
fun buildFinancialAdvices(
    checkingBalance: Double,
    hasCheckingBalance: Boolean,
    incomeBudgetsSum: Double,
    expenseBudgetsSum: Double,
    categories: List<Category>,
    accounts: List<Account>,
    goals: List<ProjectGoal>,
    marginRate: Double = 0.20,
    forecastMonthKey: String = getCurrentYearMonth(),
    enableSavings: Boolean = true,
    enableGoals: Boolean = true,
    savingsBudgetsSum: Double = categories.filter { it.isSavingsCategory() }.sumOf { it.estimatedBudget }
): List<FinancialAdvice> {
    val useSavings = enableSavings
    val useGoals = enableSavings && enableGoals
    val advices = mutableListOf<FinancialAdvice>()
    val forecastEndLabel = formatForecastEndLabel(forecastMonthKey)
    val forecastEndShort = formatForecastEndShortLabel(forecastMonthKey)
    val forecastStartShort = formatForecastStartShortLabel(forecastMonthKey)
    val safeSavingsBudgetsSum = maxOf(0.0, savingsBudgetsSum)
    val livingExpensesSum = maxOf(0.0, expenseBudgetsSum - safeSavingsBudgetsSum)

    val negativeBudgetCategories = categories.filter { it.estimatedBudget < 0.0 }
    val hasNegativeBudget = negativeBudgetCategories.isNotEmpty() ||
        incomeBudgetsSum < 0.0 ||
        expenseBudgetsSum < 0.0

    val negativeSavingsAccounts = if (useSavings) accounts.filter { it.balance < 0.0 } else emptyList()

    val currentMonthKey = getCurrentYearMonth()
    val allSavingsTranches = accounts.flatMap { it.getTranches() }
    val immediateSavings = allSavingsTranches
        .filter { tr ->
            val key = normalizeDateToYearMonth(tr.availabilityDate)
            key == null || key <= currentMonthKey
        }
        .sumOf { it.amount }
    val lockedSavings = allSavingsTranches
        .filter { tr ->
            val key = normalizeDateToYearMonth(tr.availabilityDate)
            key != null && key > currentMonthKey && tr.amount > 0.0
        }
        .sumOf { it.amount }

    // 1. Anomalie : budgets négatifs (incohérence bloquante)
    if (hasNegativeBudget) {
        val count = negativeBudgetCategories.size
        advices.add(
            FinancialAdvice(
                id = "abnormal_negative_budget",
                type = FinancialAdviceType.ABNORMAL_NEGATIVE_BUDGET,
                title = "Budgets négatifs détectés",
                badgeText = "Anomalie",
                badgeColor = Color(0xFFC62828),
                icon = Icons.Default.ErrorOutline,
                highlightAmountText = if (count > 0) "$count cat." else "Invalide",
                highlightSublabel = "Montants à corriger",
                isPositiveHighlight = false,
                keyMetrics = listOf(
                    "Revenus" to "${formatAmount(incomeBudgetsSum, decimals = false)}/m",
                    "Dépenses" to "${formatAmount(expenseBudgetsSum, decimals = false)}/m"
                ),
                shortSummary = "Un budget mensuel doit être positif. Corrigez les montants négatifs pour fiabiliser vos prévisions.",
                primaryActionLabel = "Corriger mes budgets"
            )
        )
    }

    // 2. Anomalie : comptes d'épargne à solde négatif
    if (negativeSavingsAccounts.isNotEmpty()) {
        val totalNeg = negativeSavingsAccounts.sumOf { it.balance }
        advices.add(
            FinancialAdvice(
                id = "abnormal_negative_savings",
                type = FinancialAdviceType.ABNORMAL_NEGATIVE_SAVINGS,
                title = "Solde d'épargne négatif",
                badgeText = "Anomalie",
                badgeColor = Color(0xFFC62828),
                icon = Icons.Default.AccountBalanceWallet,
                highlightAmountText = formatAmount(totalNeg, decimals = false),
                highlightSublabel = "${negativeSavingsAccounts.size} compte${if (negativeSavingsAccounts.size > 1) "s" else ""} à vérifier",
                isPositiveHighlight = false,
                keyMetrics = listOf(
                    "Comptes" to negativeSavingsAccounts.joinToString(", ") { it.name }.take(22),
                    "Épargne totale" to formatAmount(accounts.sumOf { it.balance }, decimals = false)
                ),
                shortSummary = "Un livret ou compte d'épargne affiche un solde négatif. Vérifiez sa saisie.",
                primaryActionLabel = "Vérifier l'épargne"
            )
        )
    }

    // 3. Initialisation : aucun budget configuré (revenus = 0 et dépenses = 0)
    val noBudgetAtAll = !hasNegativeBudget && incomeBudgetsSum == 0.0 && expenseBudgetsSum == 0.0
    if (noBudgetAtAll) {
        advices.add(
            FinancialAdvice(
                id = "no_budget_configured",
                type = FinancialAdviceType.NO_BUDGET_CONFIGURED,
                title = "Budget non configuré",
                badgeText = "Configuration",
                badgeColor = Color(0xFF1976D2),
                icon = Icons.Default.RocketLaunch,
                highlightAmountText = "0 €/m",
                highlightSublabel = "Revenus et dépenses à 0 €",
                isPositiveHighlight = true,
                keyMetrics = listOf(
                    "Compte courant" to if (hasCheckingBalance) formatAmount(checkingBalance, decimals = false) else "Non renseigné",
                    "Budgets" to "À définir"
                ),
                shortSummary = "Renseignez vos revenus et dépenses mensuels pour activer le calcul du disponible sans risque.",
                primaryActionLabel = "Définir mes budgets",
                secondaryActionLabel = if (!hasCheckingBalance) "Importer un relevé" else null
            )
        )
        return advices
    }

    // 4. Anomalie : revenus à 0 (ou manquants) alors que des dépenses existent
    val missingIncome = !hasNegativeBudget && incomeBudgetsSum <= 0.0 && expenseBudgetsSum > 0.0
    if (missingIncome) {
        advices.add(
            FinancialAdvice(
                id = "missing_income",
                type = FinancialAdviceType.MISSING_INCOME,
                title = "Revenus manquants",
                badgeText = "Anomalie",
                badgeColor = Color(0xFFE65100),
                icon = Icons.Default.MoneyOff,
                highlightAmountText = "0 €/m",
                highlightSublabel = "Aucun revenu estimé",
                isPositiveHighlight = false,
                keyMetrics = listOf(
                    "Revenus" to "0 €/m",
                    "Dépenses" to "${formatAmount(expenseBudgetsSum, decimals = false)}/m"
                ),
                shortSummary = "Vos revenus mensuels sont à 0 €. Ajoutez salaire ou rentrées pour éviter un faux déficit.",
                primaryActionLabel = "Ajouter mes revenus"
            )
        )
    }

    // 5. Anomalie : dépenses à 0 alors que des revenus existent
    val missingExpenses = !hasNegativeBudget && incomeBudgetsSum > 0.0 && expenseBudgetsSum <= 0.0
    if (missingExpenses) {
        advices.add(
            FinancialAdvice(
                id = "missing_expenses",
                type = FinancialAdviceType.MISSING_EXPENSES,
                title = "Dépenses non estimées",
                badgeText = "Incomplet",
                badgeColor = Color(0xFFE65100),
                icon = Icons.Default.ReceiptLong,
                highlightAmountText = "0 €/m",
                highlightSublabel = "Aucune charge budgétée",
                isPositiveHighlight = false,
                keyMetrics = listOf(
                    "Revenus" to "${formatAmount(incomeBudgetsSum, decimals = false)}/m",
                    "Dépenses" to "0 €/m"
                ),
                shortSummary = "Ajoutez vos charges mensuelles pour obtenir des prévisions de trésorerie réalistes.",
                primaryActionLabel = "Estimer mes dépenses"
            )
        )
    }

    // 6. Solde du compte courant non renseigné
    if (!hasCheckingBalance) {
        val monthlyNet = incomeBudgetsSum - expenseBudgetsSum
        advices.add(
            FinancialAdvice(
                id = "missing_checking_balance",
                type = FinancialAdviceType.MISSING_CHECKING_BALANCE,
                title = "Solde courant manquant",
                badgeText = "Relevé requis",
                badgeColor = Color(0xFF1565C0),
                icon = Icons.Default.UploadFile,
                highlightAmountText = "—",
                highlightSublabel = "Aucun relevé chargé",
                isPositiveHighlight = true,
                keyMetrics = listOf(
                    "Marge prévue" to if (incomeBudgetsSum > 0.0 && expenseBudgetsSum > 0.0) {
                        "${if (monthlyNet >= 0) "+" else ""}${formatAmount(monthlyNet, decimals = false)}/m"
                    } else "Incomplet",
                    "Compte courant" to "Non renseigné"
                ),
                shortSummary = "Importez un relevé bancaire pour calculer votre montant disponible sans risque.",
                primaryActionLabel = "Importer un relevé"
            )
        )
    }

    // 7. Compte courant à découvert (alerte prioritaire même si budgets incomplets)
    val hasCompleteBudgets = !hasNegativeBudget && incomeBudgetsSum > 0.0 && expenseBudgetsSum > 0.0
    val previsionnelFinDeMois = checkingBalance + incomeBudgetsSum - expenseBudgetsSum
    val margeDeSecurite = incomeBudgetsSum * 0.20
    val netAfterMargin = previsionnelFinDeMois - margeDeSecurite
    // Disponible sans risque (Formule A) : n'inclut pas les revenus à venir et respecte la marge de sécurité en fin de mois
    val rawDisponible = minOf(checkingBalance - expenseBudgetsSum, netAfterMargin)
    val disponibleLibre = minOf(rawDisponible, checkingBalance)

    if (hasCheckingBalance && checkingBalance < 0.0) {
        val idealCoverAmount = if (hasCompleteBudgets) {
            kotlin.math.ceil(maxOf(margeDeSecurite - checkingBalance, margeDeSecurite - previsionnelFinDeMois))
        } else {
            kotlin.math.ceil(abs(checkingBalance))
        }
        val canTransferFromSavings = useSavings && immediateSavings >= 1.0 && accounts.isNotEmpty()
        val canSuggestUnlockLocked = useSavings && !canTransferFromSavings && lockedSavings >= 1.0 && accounts.isNotEmpty()
        val recommendedCover = if (canTransferFromSavings) minOf(idealCoverAmount, immediateSavings) else 0.0
        val checkingAfterTransfer = checkingBalance + recommendedCover
        val forecastAfterTransfer = previsionnelFinDeMois + recommendedCover
        val stillUnbalancedAfterTransfer = checkingAfterTransfer < -0.5 ||
            (hasCompleteBudgets && (forecastAfterTransfer < -0.5 || livingExpensesSum > incomeBudgetsSum + 1.0))

        advices.add(
            FinancialAdvice(
                id = "overdraft_checking",
                type = FinancialAdviceType.OVERDRAFT_CHECKING,
                title = "Compte à découvert",
                badgeText = "Urgent",
                badgeColor = Color(0xFFC62828),
                icon = Icons.Default.Warning,
                highlightAmountText = formatAmount(checkingBalance, decimals = false),
                highlightSublabel = "Solde actuel négatif",
                isPositiveHighlight = false,
                keyMetrics = listOf(
                    forecastEndShort to if (hasCompleteBudgets) formatAmount(previsionnelFinDeMois, decimals = false) else "Incomplet",
                    when {
                        canSuggestUnlockLocked -> "Épargne bloquée" to formatAmount(lockedSavings, decimals = false)
                        useSavings -> "Épargne dispo" to formatAmount(immediateSavings, decimals = false)
                        else -> "Dépenses" to "${formatAmount(expenseBudgetsSum, decimals = false)}/m"
                    }
                ),
                shortSummary = when {
                    canTransferFromSavings && !stillUnbalancedAfterTransfer ->
                        "Virez ${formatAmount(recommendedCover, decimals = false)} depuis votre épargne pour combler le découvert et restaurer votre marge de sécurité conseillée."
                    canTransferFromSavings && checkingAfterTransfer < -0.5 ->
                        "Votre épargne disponible ne suffit pas à combler tout le découvert. Virez le disponible et ajustez vos budgets."
                    canTransferFromSavings ->
                        "Ce virement comble le découvert, mais vos dépenses restent trop élevées. Ajustez aussi vos budgets."
                    canSuggestUnlockLocked && lockedSavings >= idealCoverAmount ->
                        "Épargne disponible épuisée. Si possible, débloquez ${formatAmount(idealCoverAmount, decimals = false)} de votre épargne bloquée pour combler le découvert et restaurer votre marge."
                    canSuggestUnlockLocked ->
                        "Épargne disponible épuisée. Si possible, débloquez une partie de votre épargne bloquée pour réduire le découvert et ajustez vos budgets."
                    else ->
                        "Limitez vos dépenses non essentielles pour revenir rapidement en positif."
                },
                primaryActionLabel = if (canTransferFromSavings) {
                    "Virer +${formatAmount(recommendedCover, decimals = false)}"
                } else {
                    "Voir le détail"
                },
                secondaryActionLabel = if (canTransferFromSavings) {
                    "Voir le détail"
                } else if (hasCompleteBudgets) {
                    "Ajuster les budgets"
                } else {
                    null
                },
                coverTransferAmount = recommendedCover
            )
        )
    }

    // Calcul des financements et efforts projets (uniquement si le module Projets est actif)
    val goalFundings = if (useGoals) calculateGoalFundings(accounts, goals, marginRate) else emptyList()
    val monthlyEfforts = if (useGoals) calculateMonthlySavingsEffort(goalFundings) else emptyList()

    fun buildOverdueGoalsAdvice(): FinancialAdvice? {
        if (!useGoals) return null
        val overdueEfforts = monthlyEfforts.filter { it.isOverdue }
        if (overdueEfforts.isEmpty()) return null
        val totalOverdueRemaining = overdueEfforts.sumOf { it.remainingToFund }
        val firstGoal = overdueEfforts.first().goalFunding.goal
        val isSingle = overdueEfforts.size == 1
        return FinancialAdvice(
            id = "overdue_goals",
            type = FinancialAdviceType.OVERDUE_GOALS,
            title = if (isSingle) "Échéance dépassée" else "${overdueEfforts.size} échéances dépassées",
            badgeText = "À replanifier",
            badgeColor = Color(0xFFD84315),
            icon = Icons.Default.EventBusy,
            highlightAmountText = formatAmount(totalOverdueRemaining, decimals = false),
            highlightSublabel = "Inclus en entier ce mois",
            isPositiveHighlight = false,
            keyMetrics = if (isSingle) {
                listOf(
                    "Projet" to firstGoal.name.take(18),
                    "Échéance" to formatTargetDate(firstGoal.targetDate)
                )
            } else {
                listOf(
                    "Projets" to "${overdueEfforts.size}",
                    "Premier" to firstGoal.name.take(18)
                )
            },
            shortSummary = if (isSingle) {
                "Compté en totalité dans l'effort mensuel. Replanifiez ou clôturez ce projet pour ajuster le calcul."
            } else {
                "Comptés en totalité dans l'effort mensuel. Replanifiez ou clôturez ces projets pour ajuster le calcul."
            },
            primaryActionLabel = "Projets & provisions"
        )
    }

    // Si les budgets sont incomplets ou négatifs, on n'ajoute pas de fausses analyses de déficit/surplus/santé
    if (!hasCompleteBudgets) {
        buildOverdueGoalsAdvice()?.let { advices.add(it) }
        return advices
    }

    // 8. Déficit budgétaire mensuel (vraies dépenses de vie > revenus, hors virements d'épargne)
    if (livingExpensesSum > incomeBudgetsSum + 1.0) {
        val deficit = livingExpensesSum - incomeBudgetsSum
        advices.add(
            FinancialAdvice(
                id = "deficit_budget",
                type = FinancialAdviceType.DEFICIT_BUDGET,
                title = "Budget en déficit",
                badgeText = "Déséquilibre",
                badgeColor = Color(0xFFD84315),
                icon = Icons.Default.Warning,
                highlightAmountText = "-${formatAmount(deficit, decimals = false)}/m",
                highlightSublabel = "Charges > revenus",
                isPositiveHighlight = false,
                keyMetrics = listOf(
                    "Revenus" to "${formatAmount(incomeBudgetsSum, decimals = false)}/m",
                    "Dépenses" to "${formatAmount(livingExpensesSum, decimals = false)}/m"
                ),
                shortSummary = if (useGoals) {
                    "Réduisez certains postes de dépenses ou revoyez vos objectifs pour retrouver l'équilibre."
                } else {
                    "Réduisez certains postes de dépenses ou ajustez vos budgets pour retrouver l'équilibre."
                },
                primaryActionLabel = "Ajuster mes budgets",
                secondaryActionLabel = if (useGoals && goals.isNotEmpty()) "Projets & provisions" else null,
                deficitValue = deficit
            )
        )
    }

    // 9. Risque de découvert en fin de mois (solde actuel >= 0 mais prévisionnel < 0)
    if (hasCheckingBalance && checkingBalance >= 0.0 && previsionnelFinDeMois < 0.0) {
        advices.add(
            FinancialAdvice(
                id = "negative_forecast",
                type = FinancialAdviceType.NEGATIVE_FORECAST,
                title = "Risque de découvert",
                badgeText = "Alerte trésorerie",
                badgeColor = Color(0xFFC62828),
                icon = Icons.Default.Warning,
                highlightAmountText = formatAmount(previsionnelFinDeMois, decimals = false),
                highlightSublabel = forecastEndLabel,
                isPositiveHighlight = false,
                keyMetrics = listOf(
                    "Solde actuel" to formatAmount(checkingBalance, decimals = false),
                    if (useSavings) {
                        "Épargne dispo" to formatAmount(immediateSavings, decimals = false)
                    } else {
                        "Dépenses" to "${formatAmount(expenseBudgetsSum, decimals = false)}/m"
                    }
                ),
                shortSummary = "Vos dépenses prévues risquent de faire passer le compte sous 0 €. Anticipez un ajustement.",
                primaryActionLabel = "Voir le détail",
                secondaryActionLabel = "Ajuster mes budgets"
            )
        )
    } else if (hasCheckingBalance && checkingBalance >= 0.0 && previsionnelFinDeMois >= 0.0 && netAfterMargin < 0.0) {
        // 10. Fin de mois sous la marge de sécurité (20 % des revenus)
        advices.add(
            FinancialAdvice(
                id = "low_safety_buffer",
                type = FinancialAdviceType.LOW_SAFETY_BUFFER,
                title = "Sous la marge de sécurité conseillée",
                badgeText = "Vigilance",
                badgeColor = Color(0xFFE65100),
                icon = Icons.Default.Shield,
                highlightAmountText = "-${formatAmount(abs(netAfterMargin), decimals = false)}",
                highlightSublabel = "Manque sur marge",
                isPositiveHighlight = false,
                keyMetrics = listOf(
                    forecastStartShort to formatAmount(checkingBalance, decimals = false),
                    forecastEndShort to formatAmount(previsionnelFinDeMois, decimals = false),
                    "Marge conseillée (20 %)" to formatAmount(margeDeSecurite, decimals = false)
                ),
                shortSummary = "$forecastEndShort < marge de sécurité conseillée (20 %)",
                primaryActionLabel = "Voir le détail"
            )
        )
    }

    // 11. Surplus sur compte courant -> Proposer placement en épargne (uniquement si module Épargne actif)
    val twoTimesIncome = 2.0 * incomeBudgetsSum
    if (useSavings && hasCheckingBalance && checkingBalance > 0.0 && previsionnelFinDeMois > twoTimesIncome) {
        val rawSurplus = previsionnelFinDeMois - twoTimesIncome
        val transferableSurplus = minOf(rawSurplus, checkingBalance)
        if (transferableSurplus >= 10.0) {
            val noSavingsAccount = accounts.isEmpty()
            advices.add(
                FinancialAdvice(
                    id = "surplus_checking",
                    type = FinancialAdviceType.SURPLUS_CHECKING_TO_SAVINGS,
                    title = "Surplus à placer",
                    badgeText = "Opportunité",
                    badgeColor = Color(0xFF2E7D32),
                    icon = Icons.Default.Savings,
                    highlightAmountText = "+${formatAmount(transferableSurplus, decimals = false)}",
                    highlightSublabel = "Excédent compte courant",
                    isPositiveHighlight = true,
                    keyMetrics = listOf(
                        forecastEndShort to formatAmount(previsionnelFinDeMois, decimals = false),
                        "Seuil (2x rev.)" to formatAmount(twoTimesIncome, decimals = false)
                    ),
                    shortSummary = when {
                        noSavingsAccount -> "Vous avez un excédent au-delà de 2 mois de revenus. Créez un livret pour le faire fructifier."
                        useGoals -> "Conserver 2 mois de revenus sur le compte courant suffit. Placez cet excédent sur un compte épargne pour accélérer vos projets."
                        else -> "Conserver 2 mois de revenus sur le compte courant suffit. Placez cet excédent sur un compte épargne."
                    },
                    primaryActionLabel = if (noSavingsAccount) "Ajouter un livret" else "Placer +${formatAmount(transferableSurplus, decimals = false)}",
                    surplusValue = transferableSurplus,
                    requiresAccountCreation = noSavingsAccount
                )
            )
        }
    }

    // Analyse des projets & objectifs d'épargne : capacité réelle = revenus - dépenses de vie (inclut l'épargne déjà budgétée)
    val totalMonthlyEffort = monthlyEfforts.sumOf { it.monthlyAmount }
    val monthlySavingsCapacity = maxOf(0.0, incomeBudgetsSum - livingExpensesSum)

    if (useGoals) {
        // 12. Projets à échéance dépassée (Option A : inclus en totalité dans l'effort mensuel)
        buildOverdueGoalsAdvice()?.let { advices.add(it) }

        val isHighSavingsEffort = goals.isNotEmpty() &&
            totalMonthlyEffort > monthlySavingsCapacity + 20.0 &&
            totalMonthlyEffort > 30.0

        // 14a. Budget(s) Épargne inférieurs de plus de 5 % à l'épargne mensuelle conseillée (masqué si l'effort requis dépasse déjà la capacité)
        if (!isHighSavingsEffort && totalMonthlyEffort >= 10.0 && safeSavingsBudgetsSum < totalMonthlyEffort * 0.95) {
            val hasSavingsCategory = categories.any { it.isSavingsCategory() }
            val missingSavingsBudget = totalMonthlyEffort - safeSavingsBudgetsSum
            advices.add(
                FinancialAdvice(
                    id = "savings_budget_under_target",
                    type = FinancialAdviceType.SAVINGS_BUDGET_UNDER_TARGET,
                    title = if (hasSavingsCategory) "Budget épargne insuffisant" else "Budget épargne à créer",
                    badgeText = "Épargne",
                    badgeColor = Color(0xFF1565C0),
                    icon = Icons.Default.Savings,
                    highlightAmountText = "+${formatAmount(missingSavingsBudget, decimals = false)}/m",
                    highlightSublabel = "À prévoir en épargne",
                    isPositiveHighlight = false,
                    keyMetrics = listOf(
                        "Budgété" to "${formatAmount(safeSavingsBudgetsSum, decimals = false)}/m",
                        "Requis" to "${formatAmount(totalMonthlyEffort, decimals = false)}/m"
                    ),
                    shortSummary = if (hasSavingsCategory) {
                        "Augmentez votre budget épargne ou adaptez vos projets & provisions."
                    } else {
                        "Créez un budget Épargne ou adaptez vos projets & provisions."
                    },
                    primaryActionLabel = if (hasSavingsCategory) "Ajuster mon épargne" else "Créer un budget épargne",
                    secondaryActionLabel = "Modifier projets & provisions"
                )
            )
        }

        // 14b. Budget(s) Épargne supérieurs de plus de 10 € au conseillé alors que les sorties dépassent les revenus
        if (expenseBudgetsSum > incomeBudgetsSum + 1.0 && safeSavingsBudgetsSum > totalMonthlyEffort + 10.0) {
            val excessSavingsBudget = safeSavingsBudgetsSum - totalMonthlyEffort
            advices.add(
                FinancialAdvice(
                    id = "savings_budget_over_target",
                    type = FinancialAdviceType.SAVINGS_BUDGET_OVER_TARGET,
                    title = "Épargne budgétée élevée",
                    badgeText = "Équilibre",
                    badgeColor = Color(0xFFE65100),
                    icon = Icons.Default.Savings,
                    highlightAmountText = "-${formatAmount(excessSavingsBudget, decimals = false)}/m",
                    highlightSublabel = "Réduction possible",
                    isPositiveHighlight = false,
                    keyMetrics = listOf(
                        "Budgété" to "${formatAmount(safeSavingsBudgetsSum, decimals = false)}/m",
                        "Requis" to "${formatAmount(totalMonthlyEffort, decimals = false)}/m"
                    ),
                    shortSummary = "Vos sorties dépassent vos revenus et votre épargne budgétée excède vos projets. Réduisez-la pour équilibrer le budget.",
                    primaryActionLabel = "Réduire mon épargne"
                )
            )
        }

        // 14c. Rythme d'épargne supérieur à la capacité mensuelle
        if (isHighSavingsEffort) {
            val monthlyGap = totalMonthlyEffort - monthlySavingsCapacity
            advices.add(
                FinancialAdvice(
                    id = "high_savings_effort",
                    type = FinancialAdviceType.SAVINGS_EFFORT_OPTIMIZATION,
                    title = "Effort d'épargne élevé",
                    badgeText = "Projets",
                    badgeColor = Color(0xFF5E35B1),
                    icon = Icons.Default.TrendingUp,
                    highlightAmountText = "-${formatAmount(monthlyGap, decimals = false)}/m",
                    highlightSublabel = "Écart mensuel",
                    isPositiveHighlight = false,
                    keyMetrics = emptyList(),
                    shortSummary = "Étalez certaines échéances ou ajustez vos projets & provisions.",
                    primaryActionLabel = "Consulter projets & provisions",
                    effortGapMetric = SavingsEffortGapMetric(
                        recommendedMonthly = totalMonthlyEffort,
                        capacityMonthly = monthlySavingsCapacity
                    )
                )
            )
        }

        // 15. Épargne de précaution manquante, hors fourchette (1 à 3 mois de charges) ou incomplète
        val cushionGoal = goals.firstOrNull { isSecurityCushionGoal(it) }
        if (cushionGoal != null && cushionGoal.targetAmount > 0.0) {
            val cushionFunding = goalFundings.firstOrNull { it.goal.id == cushionGoal.id }
            val funded = cushionFunding?.fundedAmount ?: 0.0
            val target = cushionGoal.targetAmount

            if (livingExpensesSum > 0.0) {
                val oneMonthCharges = livingExpensesSum
                val twoMonthsCharges = livingExpensesSum * 2.0
                val threeMonthsCharges = livingExpensesSum * 3.0
                val cushionTiers = listOf(
                    CushionTierMetric(1, formatAmount(oneMonthCharges, decimals = false)),
                    CushionTierMetric(2, formatAmount(twoMonthsCharges, decimals = false)),
                    CushionTierMetric(3, formatAmount(threeMonthsCharges, decimals = false))
                )
                if (target < oneMonthCharges - 1.0) {
                    advices.add(
                        FinancialAdvice(
                            id = "cushion_too_low",
                            type = FinancialAdviceType.CUSHION_TOO_LOW,
                            title = "Précaution trop faible",
                            badgeText = "Sécurité",
                            badgeColor = Color(0xFFE65100),
                            icon = Icons.Default.Shield,
                            highlightAmountText = formatAmount(target, decimals = false),
                            highlightSublabel = "Sous 1 mois de charges",
                            isPositiveHighlight = false,
                            keyMetrics = emptyList(),
                            cushionTiers = cushionTiers,
                            shortSummary = "Votre objectif de précaution est inférieur à 1 mois de charges. Relevez-le entre 1 et 3 mois.",
                            primaryActionLabel = "Ajuster la précaution"
                        )
                    )
                } else if (target > threeMonthsCharges + 1.0) {
                    advices.add(
                        FinancialAdvice(
                            id = "cushion_too_high",
                            type = FinancialAdviceType.CUSHION_TOO_HIGH,
                            title = "Précaution très élevée",
                            badgeText = "Optimisation",
                            badgeColor = Color(0xFF0288D1),
                            icon = Icons.Default.Shield,
                            highlightAmountText = formatAmount(target, decimals = false),
                            highlightSublabel = "Au-delà de 3 mois de charges",
                            isPositiveHighlight = false,
                            keyMetrics = emptyList(),
                            cushionTiers = cushionTiers,
                            shortSummary = "Votre précaution dépasse 3 mois de charges. Ramenez-la entre 1 et 3 mois pour libérer vos projets.",
                            primaryActionLabel = "Ajuster la précaution"
                        )
                    )
                }
            }

        } else {
            val recommendedCushion = livingExpensesSum * 2.0
            advices.add(
                FinancialAdvice(
                    id = "missing_cushion",
                    type = FinancialAdviceType.CUSHION_SECURITY,
                    title = "Précaution non définie",
                    badgeText = "Sécurité",
                    badgeColor = Color(0xFF0288D1),
                    icon = Icons.Default.Shield,
                    highlightAmountText = formatAmount(recommendedCushion, decimals = false),
                    highlightSublabel = "Repère : 2 mois de charges",
                    isPositiveHighlight = true,
                    keyMetrics = listOf(
                        "Charges" to "${formatAmount(livingExpensesSum, decimals = false)}/m",
                        "Épargne dispo" to formatAmount(immediateSavings, decimals = false)
                    ),
                    shortSummary = "Définissez une épargne de précaution (1 à 3 mois de charges) pour sécuriser vos projets.",
                    primaryActionLabel = if (livingExpensesSum > 0.0) "Définir la précaution" else "Projets & provisions"
                )
            )
        }
    }

    // 16. Situation saine (uniquement si aucune alerte de trésorerie, anomalie, déficit ou surplus)
    val hasMajorTreasuryAdvice = advices.any {
        it.type in setOf(
            FinancialAdviceType.ABNORMAL_NEGATIVE_BUDGET,
            FinancialAdviceType.ABNORMAL_NEGATIVE_SAVINGS,
            FinancialAdviceType.MISSING_CHECKING_BALANCE,
            FinancialAdviceType.OVERDRAFT_CHECKING,
            FinancialAdviceType.NEGATIVE_FORECAST,
            FinancialAdviceType.LOW_SAFETY_BUFFER,
            FinancialAdviceType.DEFICIT_BUDGET,
            FinancialAdviceType.SURPLUS_CHECKING_TO_SAVINGS
        )
    }
    if (!hasMajorTreasuryAdvice && hasCheckingBalance && checkingBalance >= 0.0 && previsionnelFinDeMois >= 0.0 && netAfterMargin >= 0.0) {
        val savingsForHealthy = if (useSavings) safeSavingsBudgetsSum else 0.0
        val remainingMonthly = incomeBudgetsSum - livingExpensesSum - savingsForHealthy
        advices.add(
            FinancialAdvice(
                id = "healthy_budget",
                type = FinancialAdviceType.HEALTHY_BUDGET,
                title = "Finances équilibrées",
                badgeText = "Maîtrisé",
                badgeColor = Color(0xFF2E7D32),
                icon = Icons.Default.CheckCircle,
                highlightAmountText = formatAmount(checkingBalance, decimals = false),
                highlightSublabel = "Compte courant",
                isPositiveHighlight = true,
                keyMetrics = emptyList(),
                shortSummary = "",
                primaryActionLabel = "Voir le détail",
                healthyBalanceMetric = HealthyBalanceMetric(
                    incomeMonthly = incomeBudgetsSum,
                    expensesMonthly = livingExpensesSum,
                    savingsMonthly = savingsForHealthy,
                    showSavingsRow = useSavings,
                    remainingMonthly = remainingMonthly,
                    requiredSavingsMonthly = totalMonthlyEffort,
                    showRequiredComparison = useGoals && totalMonthlyEffort >= 1.0
                )
            )
        )
    }

    // 17. Progression de l'épargne de précaution (toujours en dernière position du carrousel)
    if (useGoals) {
        val cushionGoal = goals.firstOrNull { isSecurityCushionGoal(it) }
        if (cushionGoal != null && cushionGoal.targetAmount > 0.0) {
            val cushionFunding = goalFundings.firstOrNull { it.goal.id == cushionGoal.id }
            val funded = cushionFunding?.fundedAmount ?: 0.0
            val target = cushionGoal.targetAmount
            if (funded < target - 20.0) {
                val remaining = target - funded
                val progressRatio = (funded / target).toFloat().coerceIn(0f, 1f)
                val monthlyPace = if (safeSavingsBudgetsSum > 0.0) safeSavingsBudgetsSum else monthlySavingsCapacity
                val estimatedMonths = if (monthlyPace >= 1.0) kotlin.math.ceil(remaining / monthlyPace).toInt() else null
                val etaText = when {
                    estimatedMonths == null -> "Rythme d'épargne non défini"
                    estimatedMonths <= 1 -> "Complet dans ~1 mois"
                    estimatedMonths < 24 -> "Complet dans ~$estimatedMonths mois"
                    else -> {
                        val years = estimatedMonths / 12
                        val remMonths = estimatedMonths % 12
                        val duration = if (remMonths == 0) "~$years ans" else "~${years}a ${remMonths}m"
                        "Complet dans $duration"
                    }
                }
                advices.add(
                    FinancialAdvice(
                        id = "cushion_security",
                        type = FinancialAdviceType.CUSHION_SECURITY,
                        title = "Reconstruction de l'épargne de précaution",
                        badgeText = "En cours",
                        badgeColor = Color(0xFF0288D1),
                        icon = Icons.Default.Shield,
                        highlightAmountText = "",
                        highlightSublabel = "",
                        isPositiveHighlight = true,
                        keyMetrics = emptyList(),
                        shortSummary = "",
                        primaryActionLabel = "Projets & provisions",
                        progressMetric = AdviceProgressMetric(
                            currentText = formatAmount(funded, decimals = false),
                            targetText = formatAmount(target, decimals = false),
                            progress = progressRatio,
                            etaText = etaText,
                            paceText = if (estimatedMonths != null) "à ${formatAmount(monthlyPace, decimals = false)}/m" else ""
                        )
                    )
                )
            }
        }
    }

    return advices
}
