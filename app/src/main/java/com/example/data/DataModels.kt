package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

enum class CategoryType(val label: String) {
    DEBIT("Dépense"),
    SAVINGS("Épargne"),
    CREDIT("Revenu")
}

@Entity(
    tableName = "categories",
    indices = [androidx.room.Index("profileId")]
)
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val profileId: Int = 0,
    val name: String,
    val isSuperficial: Boolean = false,
    val estimatedBudget: Double = 0.0,
    val coefficient: Double = 1.0,
    val categoryType: String = "DEBIT",
    val isDebitBudget: Boolean = true
)

fun Category.isSavingsCategory(): Boolean {
    return categoryType.equals("SAVINGS", ignoreCase = true)
}

fun Category.isCreditCategory(): Boolean {
    if (isSavingsCategory()) return false
    return categoryType == "REVENUE" || categoryType == "INCOME" || categoryType == "CREDIT" || !isDebitBudget
}

/** True living expense category (excludes both incomes and savings transfers). */
fun Category.isDebitCategory(): Boolean {
    return !isCreditCategory() && !isSavingsCategory()
}

/** Any cash outflow from the checking account (living expenses + budgeted savings transfers). */
fun Category.isOutflowCategory(): Boolean {
    return isDebitCategory() || isSavingsCategory()
}

fun Category.isNecessary(): Boolean = isDebitCategory()
fun Category.isSuperficial(): Boolean = false
fun Category.isRevenue(): Boolean = isCreditCategory()
fun Category.getCategoryType(): CategoryType = when {
    isSavingsCategory() -> CategoryType.SAVINGS
    isCreditCategory() -> CategoryType.CREDIT
    else -> CategoryType.DEBIT
}

fun CategoryType.toDbTypeString(): String = when (this) {
    CategoryType.DEBIT -> "DEBIT"
    CategoryType.SAVINGS -> "SAVINGS"
    CategoryType.CREDIT -> "CREDIT"
}

fun CategoryType.isOutflow(): Boolean = this != CategoryType.CREDIT

fun isLikelySavingsCategoryName(name: String): Boolean {
    val norm = java.text.Normalizer.normalize(name.trim(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .lowercase(java.util.Locale.FRENCH)
    if (norm.isBlank()) return false
    val keywords = listOf("epargne", "livret", "placement", "investissement", "pea", "pel", "cel", "ldds", "lep", "assurance vie", "assurance-vie", "bourse", "etf")
    return keywords.any { kw ->
        if (kw.length <= 3) Regex("\\b$kw\\b").containsMatchIn(norm) else norm.contains(kw)
    }
}

@Entity(
    tableName = "checking_balances",
    primaryKeys = ["profileId", "monthKey"],
    indices = [androidx.room.Index("profileId")]
)
data class CheckingBalance(
    val monthKey: String, // e.g. "2025-12"
    val profileId: Int = 0,
    val startBalance: Double? = null,
    val endBalance: Double? = null,
    val balanceDate: String? = null, // e.g. "31/12/2025"
    val isValidatedMonth: Boolean = false,
    val importedEndBalance: Double? = null
)

private val spaceSymbols = java.text.DecimalFormatSymbols(java.util.Locale.FRANCE).apply {
    groupingSeparator = ' '
    decimalSeparator = ','
}

fun formatAmountValue(amount: Double, decimals: Boolean? = null): String {
    val absAmount = kotlin.math.abs(amount)
    val df = when (decimals) {
        true -> java.text.DecimalFormat("#,##0.00", spaceSymbols)
        false -> java.text.DecimalFormat("#,##0", spaceSymbols)
        null -> {
            if (absAmount % 1.0 == 0.0) {
                java.text.DecimalFormat("#,##0", spaceSymbols)
            } else {
                java.text.DecimalFormat("#,##0.00", spaceSymbols)
            }
        }
    }
    return df.format(if (decimals == false || (decimals == null && absAmount % 1.0 == 0.0)) kotlin.math.round(absAmount) else absAmount)
}

fun formatAmount(amount: Double, decimals: Boolean? = null): String {
    val sign = if (amount < 0) "-" else ""
    return "$sign${formatAmountValue(amount, decimals)} €"
}

@Entity(
    tableName = "transactions",
    indices = [
        androidx.room.Index("profileId"),
        androidx.room.Index("importedAtMonth"),
        androidx.room.Index("categoryId")
    ]
)
data class BankTransaction(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val profileId: Int = 0,
    val date: String,
    val label: String,
    val amount: Double,
    val isDebit: Boolean,
    val categoryId: Int? = null,
    val isValidated: Boolean = false,
    val importedAtMonth: String // e.g. "2023-08" to link with budget month
)

@Entity(tableName = "empirical_rules")
data class EmpiricalRule(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val profileId: Int = 0,
    val keyword: String,
    val categoryId: Int,
    val occurrenceCount: Int = 1
)

data class AccountTranche(
    val id: String = java.util.UUID.randomUUID().toString(),
    val label: String = "",
    val amount: Double = 0.0,
    val availabilityDate: String? = null // null means Immédiate, or "2028-06"
)

object TrancheJsonParser {
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val type = Types.newParameterizedType(List::class.java, AccountTranche::class.java)
    private val adapter = moshi.adapter<List<AccountTranche>>(type)

    fun encode(tranches: List<AccountTranche>): String {
        return adapter.toJson(tranches)
    }

    fun decode(json: String?): List<AccountTranche> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching { adapter.fromJson(json) }.getOrNull() ?: emptyList()
    }
}

@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val profileId: Int = 0,
    val name: String,
    val balance: Double,
    val availabilityDate: String? = null,
    val tranchesJson: String? = null
)

fun Account.getTranches(): List<AccountTranche> {
    val decoded = TrancheJsonParser.decode(tranchesJson)
    if (decoded.isNotEmpty()) return decoded
    return listOf(AccountTranche(amount = balance, availabilityDate = availabilityDate))
}

fun Account.withTranches(tranches: List<AccountTranche>): Account {
    val total = tranches.sumOf { it.amount }
    val primaryDate = if (tranches.isEmpty() || tranches.any { it.availabilityDate.isNullOrBlank() }) null
    else tranches.mapNotNull { it.availabilityDate }.minOrNull()
    
    return this.copy(
        balance = total,
        availabilityDate = primaryDate,
        tranchesJson = TrancheJsonParser.encode(tranches)
    )
}

enum class GoalRecurrence(val code: String, val label: String) {
    NONE("NONE", "Ponctuel"),
    EVERY_2_MONTHS("EVERY_2_MONTHS", "Bimestriel"),
    EVERY_3_MONTHS("EVERY_3_MONTHS", "Trimestriel"),
    EVERY_6_MONTHS("EVERY_6_MONTHS", "Semestriel"),
    EVERY_1_YEAR("EVERY_1_YEAR", "Annuel"),
    EVERY_2_YEARS("EVERY_2_YEARS", "Biennal"),
    EVERY_3_YEARS("EVERY_3_YEARS", "Triennal");

    companion object {
        fun fromCode(code: String?): GoalRecurrence {
            if (code.isNullOrBlank()) return NONE
            val clean = code.trim()
            return values().find { 
                it.code.equals(clean, ignoreCase = true) || 
                it.name.equals(clean, ignoreCase = true) || 
                it.label.equals(clean, ignoreCase = true)
            } ?: when {
                clean.contains("2 mois", ignoreCase = true) -> EVERY_2_MONTHS
                clean.contains("3 mois", ignoreCase = true) -> EVERY_3_MONTHS
                clean.contains("6 mois", ignoreCase = true) -> EVERY_6_MONTHS
                clean.contains("1 an", ignoreCase = true) || clean.contains("tous les ans", ignoreCase = true) || clean.contains("annuel", ignoreCase = true) -> EVERY_1_YEAR
                clean.contains("2 ans", ignoreCase = true) || clean.contains("biennal", ignoreCase = true) -> EVERY_2_YEARS
                clean.contains("3 ans", ignoreCase = true) || clean.contains("triennal", ignoreCase = true) -> EVERY_3_YEARS
                else -> NONE
            }
        }
    }
}

@Entity(tableName = "project_goals")
data class ProjectGoal(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val profileId: Int = 0,
    val name: String,
    val targetAmount: Double,
    val currentAmount: Double,
    val emoji: String,
    val targetDate: String? = null,
    val recurrence: String? = null
)

fun ProjectGoal.getNextOccurrenceDate(): String? {
    val rec = GoalRecurrence.fromCode(recurrence)
    if (rec == GoalRecurrence.NONE || targetDate.isNullOrBlank()) return targetDate
    return try {
        val parts = targetDate.split("-")
        val year = parts[0].toInt()
        val month = if (parts.size >= 2) parts[1].toInt() else 1
        val day = if (parts.size >= 3) parts[2].toInt() else 1

        val cal = java.util.Calendar.getInstance()
        cal.set(year, month - 1, day)
        when (rec) {
            GoalRecurrence.EVERY_2_MONTHS -> cal.add(java.util.Calendar.MONTH, 2)
            GoalRecurrence.EVERY_3_MONTHS -> cal.add(java.util.Calendar.MONTH, 3)
            GoalRecurrence.EVERY_6_MONTHS -> cal.add(java.util.Calendar.MONTH, 6)
            GoalRecurrence.EVERY_1_YEAR -> cal.add(java.util.Calendar.YEAR, 1)
            GoalRecurrence.EVERY_2_YEARS -> cal.add(java.util.Calendar.YEAR, 2)
            GoalRecurrence.EVERY_3_YEARS -> cal.add(java.util.Calendar.YEAR, 3)
            GoalRecurrence.NONE -> {}
        }
        val y = cal.get(java.util.Calendar.YEAR)
        val m = cal.get(java.util.Calendar.MONTH) + 1
        val d = cal.get(java.util.Calendar.DAY_OF_MONTH)
        if (parts.size >= 3) String.format(java.util.Locale.US, "%04d-%02d-%02d", y, m, d)
        else String.format(java.util.Locale.US, "%04d-%02d", y, m)
    } catch (e: Exception) {
        targetDate
    }
}

@Entity(tableName = "user_profiles")
data class UserProfile(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val photoUri: String? = null,
    val safetyMargin: Double = 0.10,
    val isSetupComplete: Boolean = false,
    val enableSavings: Boolean = true,
    val enableGoals: Boolean = true,
    val profileUid: String = java.util.UUID.randomUUID().toString()
) {
    val isGoalsEnabled: Boolean
        get() = enableSavings && enableGoals
}

@Entity(tableName = "account_history")
data class AccountHistory(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val profileId: Int = 0,
    val accountId: Int = 0,
    val accountName: String,
    val balance: Double,
    val date: String, // e.g. "2026-08-02"
    val availabilityDate: String? = null,
    val tranchesJson: String? = null
)

fun AccountHistory.getTranches(): List<AccountTranche> {
    val decoded = TrancheJsonParser.decode(tranchesJson)
    if (decoded.isNotEmpty()) return decoded
    return listOf(AccountTranche(amount = balance, availabilityDate = availabilityDate))
}


