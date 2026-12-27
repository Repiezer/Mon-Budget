package com.example.ui

import com.example.data.Account
import com.example.data.ProjectGoal
import com.example.data.getTranches
import java.util.Calendar

val monthNamesList = listOf(
    "Janvier", "Février", "Mars", "Avril", "Mai", "Juin",
    "Juillet", "Août", "Septembre", "Octobre", "Novembre", "Décembre"
)

private val frenchMonthsLower = arrayOf(
    "janvier", "février", "mars", "avril", "mai", "juin",
    "juillet", "août", "septembre", "octobre", "novembre", "décembre"
)

fun getCurrentYearMonth(): String {
    val cal = Calendar.getInstance()
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH) + 1
    return "%04d-%02d".format(year, month)
}

/**
 * Résout le mois (YYYY-MM) concerné par le solde prévisionnel de fin de mois.
 * Un solde daté du dernier jour d'un mois (ex. 31/08), d'un mois déjà révolu (ex. 27/11 alors
 * qu'on est en décembre), ou d'un mois clôturé/validé correspond au solde au 1er du mois suivant
 * -> prévisionnel fin du mois suivant.
 */
fun resolveForecastMonthKey(
    balanceDate: String?,
    monthKey: String?,
    isValidatedMonth: Boolean = false
): String {
    val cal = Calendar.getInstance()
    val currentYearMonth = getCurrentYearMonth()
    if (!balanceDate.isNullOrBlank()) {
        val trimmed = balanceDate.trim()
        val dmy = Regex("""^(\d{1,2})[/.-](\d{1,2})[/.-](\d{4})$""").matchEntire(trimmed)
        val ymd = Regex("""^(\d{4})[/.-](\d{1,2})[/.-](\d{1,2})$""").matchEntire(trimmed)
        val parsed = when {
            dmy != null -> Triple(
                dmy.groupValues[3].toIntOrNull(),
                dmy.groupValues[2].toIntOrNull(),
                dmy.groupValues[1].toIntOrNull()
            )
            ymd != null -> Triple(
                ymd.groupValues[1].toIntOrNull(),
                ymd.groupValues[2].toIntOrNull(),
                ymd.groupValues[3].toIntOrNull()
            )
            else -> null
        }
        if (parsed != null && parsed.first != null && parsed.second != null && parsed.third != null) {
            val y = parsed.first!!
            val m = parsed.second!!
            val d = parsed.third!!
            if (m in 1..12) {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.YEAR, y)
                cal.set(Calendar.MONTH, m - 1)
                val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val balYearMonth = "%04d-%02d".format(y, m)
                val isMonthClosed = d >= maxDay ||
                    balYearMonth < currentYearMonth ||
                    (isValidatedMonth && !monthKey.isNullOrBlank() && balYearMonth == monthKey.trim())
                if (isMonthClosed) {
                    cal.add(Calendar.MONTH, 1)
                }
                return "%04d-%02d".format(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
            }
        }
    }
    if (!monthKey.isNullOrBlank()) {
        val mMatch = Regex("""^(\d{4})-(\d{2})$""").matchEntire(monthKey.trim())
        if (mMatch != null) {
            val y = mMatch.groupValues[1].toIntOrNull()
            val m = mMatch.groupValues[2].toIntOrNull()
            if (y != null && m != null && m in 1..12) {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.YEAR, y)
                cal.set(Calendar.MONTH, m - 1)
                cal.add(Calendar.MONTH, 1)
                return "%04d-%02d".format(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
            }
        }
    }
    return currentYearMonth
}

fun formatForecastEndLabel(forecastMonthKey: String): String {
    val parts = forecastMonthKey.split("-")
    val mIdx = (parts.getOrNull(1)?.toIntOrNull() ?: return "Solde prévisionnel") - 1
    if (mIdx !in 0..11) return "Solde prévisionnel"
    return "Solde prévisionnel fin ${frenchMonthsLower[mIdx]}"
}

fun formatForecastEndShortLabel(forecastMonthKey: String): String {
    val parts = forecastMonthKey.split("-")
    val mIdx = (parts.getOrNull(1)?.toIntOrNull() ?: return "Prévisionnel") - 1
    if (mIdx !in 0..11) return "Prévisionnel"
    return "Fin ${frenchMonthsLower[mIdx]}"
}

fun formatForecastStartShortLabel(forecastMonthKey: String): String {
    val parts = forecastMonthKey.split("-")
    val mIdx = (parts.getOrNull(1)?.toIntOrNull() ?: return "Solde début de mois") - 1
    if (mIdx !in 0..11) return "Solde début de mois"
    return "Solde début ${frenchMonthsLower[mIdx]}"
}

/**
 * Formate la date du solde du compte courant :
 * si la date correspond au dernier jour du mois (ex. 31/08), à un mois révolu (ex. 27/11 en décembre),
 * ou à un mois validé/clôturé, affiche "solde au 1er <mois suivant>" (ex. "solde au 1er décembre").
 */
fun formatOpeningBalanceDate(
    balanceDate: String?,
    monthKey: String?,
    isValidatedMonth: Boolean = false
): String {
    val currentYear = Calendar.getInstance().get(Calendar.YEAR)
    val currentYearMonth = getCurrentYearMonth()
    val cal = Calendar.getInstance()

    fun formatDayMonth(day: Int, monthIdx: Int, year: Int): String {
        val dayStr = if (day == 1) "1er" else "$day"
        val yearSuffix = if (year != currentYear) " $year" else ""
        return "solde au $dayStr ${frenchMonthsLower[monthIdx]}$yearSuffix"
    }

    if (!balanceDate.isNullOrBlank()) {
        val trimmed = balanceDate.trim()
        val dmy = Regex("""^(\d{1,2})[/.-](\d{1,2})[/.-](\d{4})$""").matchEntire(trimmed)
        val ymd = Regex("""^(\d{4})[/.-](\d{1,2})[/.-](\d{1,2})$""").matchEntire(trimmed)
        val parsed = when {
            dmy != null -> Triple(
                dmy.groupValues[3].toIntOrNull(),
                dmy.groupValues[2].toIntOrNull(),
                dmy.groupValues[1].toIntOrNull()
            )
            ymd != null -> Triple(
                ymd.groupValues[1].toIntOrNull(),
                ymd.groupValues[2].toIntOrNull(),
                ymd.groupValues[3].toIntOrNull()
            )
            else -> null
        }
        if (parsed != null && parsed.first != null && parsed.second != null && parsed.third != null) {
            val y = parsed.first!!
            val m = parsed.second!!
            val d = parsed.third!!
            if (m in 1..12) {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.YEAR, y)
                cal.set(Calendar.MONTH, m - 1)
                val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val balYearMonth = "%04d-%02d".format(y, m)
                val isMonthClosed = d >= maxDay ||
                    balYearMonth < currentYearMonth ||
                    (isValidatedMonth && !monthKey.isNullOrBlank() && balYearMonth == monthKey.trim())
                return if (isMonthClosed) {
                    cal.add(Calendar.MONTH, 1)
                    formatDayMonth(1, cal.get(Calendar.MONTH), cal.get(Calendar.YEAR))
                } else {
                    formatDayMonth(d, m - 1, y)
                }
            }
        }
    }

    if (!monthKey.isNullOrBlank()) {
        val mMatch = Regex("""^(\d{4})-(\d{2})$""").matchEntire(monthKey.trim())
        if (mMatch != null) {
            val y = mMatch.groupValues[1].toIntOrNull()
            val m = mMatch.groupValues[2].toIntOrNull()
            if (y != null && m != null && m in 1..12) {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.YEAR, y)
                cal.set(Calendar.MONTH, m - 1)
                cal.add(Calendar.MONTH, 1)
                return formatDayMonth(1, cal.get(Calendar.MONTH), cal.get(Calendar.YEAR))
            }
        }
    }
    return ""
}

fun formatAvailabilityDate(dateStr: String?): String {
    if (dateStr.isNullOrBlank() || dateStr.equals("Immédiate", ignoreCase = true) || dateStr.equals("Immediat", ignoreCase = true)) {
        return "Immédiate"
    }
    val parts = dateStr.trim().split("-")
    if (parts.size >= 3) {
        val year = parts[0]
        val monthIdx = parts[1].toIntOrNull()
        val day = parts[2].substringBefore(" ").substringBefore("T").toIntOrNull()
        if (monthIdx != null && monthIdx in 1..12 && day != null) {
            return "$day ${monthNamesList[monthIdx - 1]} $year"
        }
    } else if (parts.size == 2) {
        val year = parts[0]
        val monthIdx = parts[1].toIntOrNull()
        if (monthIdx != null && monthIdx in 1..12) {
            return "${monthNamesList[monthIdx - 1]} $year"
        }
    }
    return dateStr
}

fun normalizeDateToYearMonth(dateStr: String?): String? {
    if (dateStr.isNullOrBlank()) return null
    val trimmed = dateStr.trim()
    if (trimmed.equals("Immédiate", ignoreCase = true) || trimmed.equals("Immediat", ignoreCase = true) || trimmed.equals("A terme", ignoreCase = true)) {
        return null
    }
    // Check YYYY-MM or YYYY-MM-DD
    val yyyyMmRegex = Regex("""^(\d{4})-(\d{1,2})(-.*)?$""")
    val matchYm = yyyyMmRegex.find(trimmed)
    if (matchYm != null) {
        val year = matchYm.groupValues[1]
        val month = matchYm.groupValues[2].padStart(2, '0')
        return "$year-$month"
    }
    // Check MM/YYYY or DD/MM/YYYY
    val frenchRegex = Regex("""^(\d{1,2})/(\d{1,2})/(\d{4})$""")
    val matchFr = frenchRegex.find(trimmed)
    if (matchFr != null) {
        val month = matchFr.groupValues[2].padStart(2, '0')
        val year = matchFr.groupValues[3]
        return "$year-$month"
    }
    val frenchShortRegex = Regex("""^(\d{1,2})/(\d{4})$""")
    val matchFrShort = frenchShortRegex.find(trimmed)
    if (matchFrShort != null) {
        val month = matchFrShort.groupValues[1].padStart(2, '0')
        val year = matchFrShort.groupValues[2]
        return "$year-$month"
    }
    return null
}

fun normalizeGoalTargetDate(dateStr: String?): String {
    val norm = normalizeDateToYearMonth(dateStr)
    return norm ?: getCurrentYearMonth()
}

fun isAccountAvailableForGoal(accountAvailabilityDate: String?, goalTargetDate: String?): Boolean {
    val accKey = normalizeDateToYearMonth(accountAvailabilityDate)
    val goalKey = normalizeDateToYearMonth(goalTargetDate)

    // If account has no locked availability date -> it's immediately available anytime
    if (accKey == null) return true

    // If account availability date is past or current month -> it has unlocked and is available NOW
    val currentMonthKey = getCurrentYearMonth()
    if (accKey <= currentMonthKey) return true

    // If goal has no target date -> defaults to current month
    val effectiveGoalKey = goalKey ?: currentMonthKey

    // Compare lexicographically e.g. "2026-05" <= "2026-09"
    return accKey <= effectiveGoalKey
}

data class GoalFundingResult(
    val goal: ProjectGoal,
    val totalTargetWithMargin: Double,
    val fundedAmount: Double,
    val isFullyFunded: Boolean,
    val isBlockedByDate: Boolean,
    val lockedFundsForThisGoal: Double,
    val lockedAccountsInfo: String
)

data class TrancheBalanceState(
    val accountName: String,
    val trancheLabel: String,
    val availabilityDate: String?,
    var remainingBalance: Double,
    val isMultiTranche: Boolean = false
)

const val CUSHION_SMOOTHING_MONTHS = 12

fun isSecurityCushionGoal(goal: ProjectGoal): Boolean {
    return goal.name.contains("précaution", ignoreCase = true) ||
        goal.name.contains("coussin", ignoreCase = true) ||
        goal.name.contains("sécurité", ignoreCase = true) ||
        goal.emoji == "🛡️"
}

fun calculateGoalFundings(
    accounts: List<Account>,
    goals: List<ProjectGoal>,
    marginRate: Double = 0.20
): List<GoalFundingResult> {
    val trancheStates = accounts.flatMap { account ->
        val tranches = account.getTranches()
        val isMulti = tranches.size >= 2
        tranches.map { tranche ->
            TrancheBalanceState(
                accountName = account.name,
                trancheLabel = tranche.label,
                availabilityDate = tranche.availabilityDate,
                remainingBalance = maxOf(0.0, tranche.amount),
                isMultiTranche = isMulti
            )
        }
    }.toMutableList()

    // Priority:
    // 1. Coussin / Sécurité goals first
    // 2. Chronological target date (undefined target date = current month)
    // 3. Creation order (ID) when target dates are equal
    val sortedGoals = goals.sortedWith { g1, g2 ->
        val isCushion1 = isSecurityCushionGoal(g1)
        val isCushion2 = isSecurityCushionGoal(g2)
        if (isCushion1 && !isCushion2) -1
        else if (!isCushion1 && isCushion2) 1
        else {
            val d1 = normalizeGoalTargetDate(g1.targetDate)
            val d2 = normalizeGoalTargetDate(g2.targetDate)
            val cmp = d1.compareTo(d2)
            if (cmp != 0) cmp else g1.id.compareTo(g2.id)
        }
    }

    return sortedGoals.map { goal ->
        val isCushion = isSecurityCushionGoal(goal)
        val totalTarget = if (isCushion) goal.targetAmount else goal.targetAmount * (1.0 + marginRate)
        var needed = totalTarget
        var funded = 0.0
        var lockedFunds = 0.0
        val lockedAccountNames = mutableListOf<String>()

        for (trancheState in trancheStates) {
            if (trancheState.remainingBalance <= 0.001) continue

            val available = isAccountAvailableForGoal(trancheState.availabilityDate, goal.targetDate)
            if (available) {
                val take = minOf(needed, trancheState.remainingBalance)
                funded += take
                needed -= take
                trancheState.remainingBalance -= take
            } else {
                lockedFunds += trancheState.remainingBalance
                val dateLabel = formatAvailabilityDate(trancheState.availabilityDate)
                val labelInfo = if (trancheState.isMultiTranche && trancheState.trancheLabel.isNotBlank()) " (${trancheState.trancheLabel})" else ""
                lockedAccountNames.add("${trancheState.accountName}$labelInfo [$dateLabel]")
            }
        }

        val isFully = needed <= 0.01
        val isBlocked = (needed > 0.01) && (lockedFunds > 0.01)

        GoalFundingResult(
            goal = goal,
            totalTargetWithMargin = totalTarget,
            fundedAmount = funded,
            isFullyFunded = isFully,
            isBlockedByDate = isBlocked,
            lockedFundsForThisGoal = lockedFunds,
            lockedAccountsInfo = lockedAccountNames.distinct().joinToString(", ")
        )
    }
}

fun calculateRemainingMonths(targetDateStr: String?, currentYearMonthKey: String = getCurrentYearMonth()): Int? {
    val normTarget = normalizeDateToYearMonth(targetDateStr) ?: return null
    val normCurrent = normalizeDateToYearMonth(currentYearMonthKey) ?: return null

    val targetParts = normTarget.split("-")
    val currentParts = normCurrent.split("-")
    if (targetParts.size != 2 || currentParts.size != 2) return null

    val targetYear = targetParts[0].toIntOrNull() ?: return null
    val targetMonth = targetParts[1].toIntOrNull() ?: return null
    val currentYear = currentParts[0].toIntOrNull() ?: return null
    val currentMonth = currentParts[1].toIntOrNull() ?: return null

    return (targetYear - currentYear) * 12 + (targetMonth - currentMonth)
}

data class GoalMonthlyEffort(
    val goalFunding: GoalFundingResult,
    val remainingToFund: Double,
    val remainingMonths: Int?,
    val monthlyAmount: Double,
    val isCushionSmoothed: Boolean = false,
    val isOverdue: Boolean = false
)

fun calculateMonthlySavingsEffort(
    goalFundings: List<GoalFundingResult>,
    currentYearMonthKey: String = getCurrentYearMonth()
): List<GoalMonthlyEffort> {
    return goalFundings.map { funding ->
        val goal = funding.goal
        val isCushion = isSecurityCushionGoal(goal)
        val remainingToFund = maxOf(0.0, funding.totalTargetWithMargin - funding.fundedAmount)
        val months = calculateRemainingMonths(goal.targetDate, currentYearMonthKey)
        val isCushionSmoothed = isCushion && remainingToFund > 0.01
        val isOverdue = !isCushion && remainingToFund > 0.01 && (months ?: 0) < 0

        val monthlyAmount = when {
            remainingToFund <= 0.01 -> 0.0
            isCushion -> remainingToFund / CUSHION_SMOOTHING_MONTHS
            months == null -> remainingToFund
            months > 0 -> remainingToFund / months
            months == 0 -> remainingToFund
            else -> remainingToFund
        }

        GoalMonthlyEffort(
            goalFunding = funding,
            remainingToFund = remainingToFund,
            remainingMonths = months,
            monthlyAmount = monthlyAmount,
            isCushionSmoothed = isCushionSmoothed,
            isOverdue = isOverdue
        )
    }
}


