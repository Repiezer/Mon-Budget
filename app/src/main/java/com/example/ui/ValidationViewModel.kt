package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BankTransaction
import com.example.data.BudgetDao
import com.example.data.Category
import com.example.data.isOutflow
import com.example.data.toDbTypeString
import com.example.data.EmpiricalRule
import com.example.data.CheckingBalance
import java.util.Calendar
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TransactionFilter {
    ALL, PENDING, VALIDATED
}

fun getNextMonthKey(monthKey: String): String {
    val parts = monthKey.split("-")
    if (parts.size != 2) return monthKey
    var year = parts[0].toIntOrNull() ?: return monthKey
    var month = parts[1].toIntOrNull() ?: return monthKey
    if (month == 12) {
        year += 1
        month = 1
    } else {
        month += 1
    }
    return "%04d-%02d".format(year, month)
}

fun getCurrentCalendarMonthKey(): String {
    val cal = Calendar.getInstance()
    return "%04d-%02d".format(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
}

fun getDefaultRoutineMonthKey(): String {
    return getPreviousMonthKey(getCurrentCalendarMonthKey())
}

fun getPreviousMonthKey(monthKey: String): String {
    val parts = monthKey.split("-")
    if (parts.size != 2) return monthKey
    var year = parts[0].toIntOrNull() ?: return monthKey
    var month = parts[1].toIntOrNull() ?: return monthKey
    if (month == 1) {
        year -= 1
        month = 12
    } else {
        month -= 1
    }
    return "%04d-%02d".format(year, month)
}

fun extractYearMonthFromDate(dateStr: String): String? {
    val trimmed = dateStr.trim()
    if (trimmed.isBlank()) return null

    // YYYY-MM-DD, YYYY/MM/DD, or YYYY-MM
    Regex("""^(\d{4})[-/](\d{1,2})(?:[-/]\d{1,2})?$""").find(trimmed)?.let { m ->
        val year = m.groupValues[1].toIntOrNull() ?: return null
        val month = m.groupValues[2].toIntOrNull() ?: return null
        if (year in 1990..2100 && month in 1..12) {
            return "%04d-%02d".format(year, month)
        }
    }

    // DD/MM/YYYY or DD-MM-YYYY
    Regex("""^(\d{1,2})[-/](\d{1,2})[-/](\d{4})$""").find(trimmed)?.let { m ->
        val month = m.groupValues[2].toIntOrNull() ?: return null
        val year = m.groupValues[3].toIntOrNull() ?: return null
        if (year in 1990..2100 && month in 1..12) {
            return "%04d-%02d".format(year, month)
        }
    }

    return null
}

fun matchesRule(label: String, keyword: String): Boolean {
    if (keyword.isBlank() || label.isBlank()) return false
    val cleanLabel = label.uppercase().trim()
    val cleanKw = keyword.uppercase().trim()

    if (cleanLabel.contains(cleanKw)) return true

    val normLabel = java.text.Normalizer.normalize(cleanLabel, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .replace(Regex("[^A-Z0-9 ]"), " ")
    val normKw = java.text.Normalizer.normalize(cleanKw, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .replace(Regex("[^A-Z0-9 ]"), " ")

    if (normLabel.contains(normKw)) return true

    val kwTokens = normKw.split("\\s+".toRegex()).filter { it.isNotBlank() }
    if (kwTokens.isNotEmpty() && kwTokens.all { normLabel.contains(it) }) return true

    return false
}

fun extractKeywordFromLabel(label: String): String {
    if (label.isBlank()) return ""
    val parsedClean = com.example.data.TransactionLabelParser.parse(label).cleanLabel
    val clean = parsedClean
        .replace(Regex("""(?:\*+|#|\bX+)\s*\d{3,4}\b"""), " ")
        .replace(Regex("""[*_#|]+"""), " ")
        .replace(Regex("""\b(CB|CARTE|VIR|SEPA|PRVT|PRELEVEMENT|PRLE|FACT|LE|DU|AU|[0-9]{2}/[0-9]{2}(/[0-9]{2,4})?)\b"""), " ")
        .trim()
    val words = clean.split("\\s+".toRegex()).filter { word ->
        word.length >= 2 && !word.all { char -> char.isDigit() }
    }
    return if (words.size >= 2) {
        words.take(3).joinToString(" ")
    } else {
        words.firstOrNull() ?: parsedClean.trim()
    }
}

class ValidationViewModel(private val dao: BudgetDao) : ViewModel() {

    val activeProfileId = MutableStateFlow<Int?>(null)
    val selectedMonth = MutableStateFlow<String>("")
    val selectedFilter = MutableStateFlow(TransactionFilter.PENDING)

    val expandedGroups = MutableStateFlow<Set<String>>(emptySet())
    val expandedTxIds = MutableStateFlow<Set<Int>>(emptySet())

    fun expandGroup(groupKey: String, cleanLabel: String, txIds: List<Int>) {
        expandedGroups.value = expandedGroups.value + groupKey + cleanLabel
        expandedTxIds.value = expandedTxIds.value + txIds.toSet()
    }

    fun collapseGroup(groupKey: String, cleanLabel: String, txIds: List<Int>) {
        expandedGroups.value = expandedGroups.value - groupKey - cleanLabel
        expandedTxIds.value = expandedTxIds.value - txIds.toSet()
    }

    fun setActiveProfileId(id: Int) {
        if (activeProfileId.value != id) {
            selectedMonth.value = ""
            activeProfileId.value = id
        }
    }

    fun addCategory(
        name: String,
        estimatedBudget: Double = 0.0,
        isDebitBudget: Boolean = true,
        categoryType: com.example.data.CategoryType = if (isDebitBudget) com.example.data.CategoryType.DEBIT else com.example.data.CategoryType.CREDIT,
        onCreated: ((Category) -> Unit)? = null
    ) {
        val pid = activeProfileId.value ?: 0
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            val existing = dao.getCategoriesSync(pid)
            val duplicate = existing.firstOrNull { it.name.trim().equals(cleanName, ignoreCase = true) }
            if (duplicate != null) {
                onCreated?.invoke(duplicate)
                return@launch
            }
            val cat = Category(
                profileId = pid,
                name = cleanName,
                isSuperficial = false,
                estimatedBudget = estimatedBudget,
                categoryType = categoryType.toDbTypeString(),
                isDebitBudget = categoryType.isOutflow()
            )
            val newId = dao.insertCategory(cat)
            val created = cat.copy(id = newId.toInt())
            onCreated?.invoke(created)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val categories: StateFlow<List<Category>> = activeProfileId.flatMapLatest { pid ->
        if (pid == null) flowOf(emptyList()) else dao.getAllCategories(pid)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val checkingBalances: StateFlow<List<CheckingBalance>> = activeProfileId.flatMapLatest { pid ->
        if (pid == null) flowOf(emptyList()) else dao.getCheckingBalances(pid)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun saveCheckingBalance(monthKey: String, startBalance: Double?, endBalance: Double?, balanceDate: String?) {
        val pid = activeProfileId.value ?: 0
        if (pid <= 0) return
        viewModelScope.launch {
            val existing = dao.getCheckingBalancesList(pid).firstOrNull { it.monthKey == monthKey }
            dao.upsertCheckingBalance(
                CheckingBalance(
                    monthKey = monthKey,
                    profileId = pid,
                    startBalance = startBalance,
                    endBalance = endBalance,
                    balanceDate = balanceDate,
                    isValidatedMonth = existing?.isValidatedMonth ?: false,
                    importedEndBalance = endBalance
                )
            )
        }
    }

    fun validateMonth(monthKey: String) {
        val pid = activeProfileId.value ?: 0
        if (pid <= 0) return
        viewModelScope.launch {
            val existing = dao.getCheckingBalancesList(pid).firstOrNull { it.monthKey == monthKey }
            if (existing != null) {
                dao.upsertCheckingBalance(existing.copy(isValidatedMonth = true))
            } else {
                dao.upsertCheckingBalance(CheckingBalance(monthKey = monthKey, profileId = pid, isValidatedMonth = true))
            }
        }
    }

    fun unvalidateMonth(monthKey: String) {
        val pid = activeProfileId.value ?: 0
        if (pid <= 0) return
        viewModelScope.launch {
            val existing = dao.getCheckingBalancesList(pid).firstOrNull { it.monthKey == monthKey }
            if (existing != null) {
                dao.upsertCheckingBalance(existing.copy(isValidatedMonth = false))
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val allTransactions: StateFlow<List<BankTransaction>> = activeProfileId.flatMapLatest { pid ->
        if (pid == null) flowOf(emptyList()) else dao.getAllTransactions(pid)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val lastFilledMonth: StateFlow<String?> = combine(allTransactions) { (txs) ->
        val currentCalMonth = getCurrentCalendarMonthKey()
        val elapsed = txs.map { it.importedAtMonth }
            .filter { it.isNotBlank() && it < currentCalMonth }
            .maxOrNull()
        elapsed ?: txs.map { it.importedAtMonth }.filter { it.isNotBlank() }.maxOrNull()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    val suggestedNextMonth: StateFlow<String?> = combine(lastFilledMonth) { (last) ->
        last?.let { getNextMonthKey(it) } ?: getDefaultRoutineMonthKey()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = getDefaultRoutineMonthKey()
    )

    val availableMonths: StateFlow<List<String>> = combine(allTransactions, suggestedNextMonth) { txs, nextMonth ->
        val filled = txs.map { it.importedAtMonth }.filter { it.isNotBlank() }.distinct()
        val result = mutableSetOf<String>()
        if (nextMonth != null) result.add(nextMonth)
        result.addAll(filled)
        result.toList().sortedDescending()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val monthTransactions: StateFlow<List<BankTransaction>> = combine(
        allTransactions,
        selectedMonth,
        selectedFilter
    ) { txs, month, filter ->
        txs.filter { it.importedAtMonth == month }.filter { tx ->
            when (filter) {
                TransactionFilter.ALL -> true
                TransactionFilter.PENDING -> !tx.isValidated
                TransactionFilter.VALIDATED -> tx.isValidated
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeDefaultMonthSelection() {
        viewModelScope.launch {
            activeProfileId.flatMapLatest { pid ->
                if (pid == null) flowOf(null) else dao.getAllTransactions(pid)
            }.collect { txs ->
                if (txs != null && selectedMonth.value.isBlank()) {
                    val currentCalMonth = getCurrentCalendarMonthKey()
                    val lastElapsed = txs.map { it.importedAtMonth }
                        .filter { it.isNotBlank() && it < currentCalMonth }
                        .maxOrNull()
                    val lastAny = txs.map { it.importedAtMonth }.filter { it.isNotBlank() }.maxOrNull()
                    selectedMonth.value = lastElapsed ?: lastAny ?: getDefaultRoutineMonthKey()
                }
            }
        }
    }

    init {
        observeDefaultMonthSelection()
    }

    fun setSelectedMonth(month: String) {
        selectedMonth.value = month
    }

    fun setSelectedFilter(filter: TransactionFilter) {
        selectedFilter.value = filter
    }

    private fun applyRulesToTransactions(txs: List<BankTransaction>, rules: List<EmpiricalRule>): List<BankTransaction> {
        if (rules.isEmpty()) return txs
        return txs.map { tx ->
            if (tx.categoryId == null) {
                val matchedRule = rules
                    .filter { r -> matchesRule(tx.label, r.keyword) }
                    .maxByOrNull { it.keyword.trim().length }
                if (matchedRule != null) {
                    tx.copy(categoryId = matchedRule.categoryId)
                } else tx
            } else tx
        }
    }

    fun importParsedTransactions(transactions: List<BankTransaction>, targetMonth: String = selectedMonth.value) {
        val pid = activeProfileId.value ?: 0
        val actualTargetMonth = if (targetMonth.isNotBlank()) targetMonth else getDefaultRoutineMonthKey()
        viewModelScope.launch {
            val rules = dao.getAllRules(pid)
            val transactionsToSave = transactions.map { it.copy(profileId = pid, importedAtMonth = actualTargetMonth) }
            val categorized = applyRulesToTransactions(transactionsToSave, rules)
            if (categorized.isNotEmpty()) {
                dao.insertTransactions(categorized)
                val existingBal = dao.getCheckingBalancesList(pid).firstOrNull { it.monthKey == actualTargetMonth }
                if (existingBal != null && existingBal.isValidatedMonth) {
                    dao.upsertCheckingBalance(existingBal.copy(isValidatedMonth = false))
                }
                selectedMonth.value = actualTargetMonth
                selectedFilter.value = TransactionFilter.PENDING
            }
        }
    }

    fun importMockFile(targetMonth: String = selectedMonth.value) {
        val pid = activeProfileId.value ?: 0
        if (pid <= 0) return
        val actualTargetMonth = if (targetMonth.isNotBlank()) targetMonth else getDefaultRoutineMonthKey()
        viewModelScope.launch {
            val rules = dao.getAllRules(pid)
            val mockTxs = com.example.data.DemoProfileGenerator.generateMockTransactions(pid, actualTargetMonth, rules)
            val categorized = applyRulesToTransactions(mockTxs, rules)
            if (categorized.isNotEmpty()) {
                dao.insertTransactions(categorized)
                selectedMonth.value = actualTargetMonth
                selectedFilter.value = TransactionFilter.PENDING
                val existingBal = dao.getCheckingBalancesList(pid).firstOrNull { it.monthKey == actualTargetMonth }
                dao.upsertCheckingBalance(
                    CheckingBalance(
                        monthKey = actualTargetMonth,
                        profileId = pid,
                        startBalance = 2450.0,
                        endBalance = 2785.40,
                        balanceDate = "$actualTargetMonth-31",
                        isValidatedMonth = false,
                        importedEndBalance = existingBal?.importedEndBalance ?: 2785.40
                    )
                )
            }
        }
    }

    fun importCsvContent(content: String, targetMonth: String = selectedMonth.value) {
        val pid = activeProfileId.value ?: 0
        val actualTargetMonth = if (targetMonth.isNotBlank()) targetMonth else getDefaultRoutineMonthKey()
        viewModelScope.launch {
            val rules = dao.getAllRules(pid)
            val lines = content.split("\n")
            val transactions = lines.mapNotNull { line ->
                if (line.isBlank()) return@mapNotNull null
                val parts = if (line.contains(";")) line.split(";") else line.split(",")
                if (parts.size >= 4) {
                    val date = parts[0].trim().removeSurrounding("\"")
                    val label = if (parts.size >= 7) parts[3].trim().removeSurrounding("\"") else parts[1].trim().removeSurrounding("\"")
                    val rawAmount = parts.last().trim().removeSurrounding("\"").replace(",", ".").replace(" ", "")
                    val amount = rawAmount.toDoubleOrNull() ?: 0.0
                    BankTransaction(
                        profileId = pid,
                        date = date,
                        label = label,
                        amount = kotlin.math.abs(amount),
                        isDebit = amount < 0,
                        importedAtMonth = actualTargetMonth
                    )
                } else null
            }
            val categorized = applyRulesToTransactions(transactions, rules)
            if (categorized.isNotEmpty()) {
                dao.insertTransactions(categorized)
                selectedMonth.value = actualTargetMonth
            }
        }
    }

    private fun shouldUpdateEmpiricalRulesForMonth(monthKey: String): Boolean {
        val latestImported = lastFilledMonth.value
        return latestImported.isNullOrBlank() || monthKey.isBlank() || monthKey >= latestImported
    }

    fun updateTransactionCategory(transaction: BankTransaction, newCategoryId: Int) {
        val pid = activeProfileId.value ?: 0
        viewModelScope.launch {
            val updated = transaction.copy(categoryId = newCategoryId)
            dao.updateTransaction(updated)
            if (shouldUpdateEmpiricalRulesForMonth(transaction.importedAtMonth)) {
                saveRuleForFutureImports(pid, transaction.label, newCategoryId)
            }
        }
    }

    fun validateTransaction(transaction: BankTransaction, categoryId: Int) {
        val pid = activeProfileId.value ?: 0
        viewModelScope.launch {
            val updated = transaction.copy(categoryId = categoryId, isValidated = true)
            dao.updateTransaction(updated)
            if (shouldUpdateEmpiricalRulesForMonth(transaction.importedAtMonth)) {
                saveRuleForFutureImports(pid, transaction.label, categoryId)
            }
        }
    }

    private suspend fun saveRuleForFutureImports(pid: Int, label: String, categoryId: Int) {
        val keyword = extractKeywordFromLabel(label)
        if (keyword.isBlank()) return
        val rules = dao.getAllRules(pid)
        val existingRule = rules.firstOrNull { it.keyword.equals(keyword, ignoreCase = true) }
        if (existingRule != null) {
            if (existingRule.categoryId != categoryId) {
                dao.upsertRule(existingRule.copy(categoryId = categoryId))
            }
        } else {
            dao.upsertRule(EmpiricalRule(profileId = pid, keyword = keyword, categoryId = categoryId))
        }
    }

    fun toggleValidationStatus(transaction: BankTransaction) {
        viewModelScope.launch {
            val updated = transaction.copy(isValidated = !transaction.isValidated)
            dao.updateTransaction(updated)
        }
    }

    fun updateTransactionDetails(
        transaction: BankTransaction,
        newLabel: String,
        newDate: String,
        newAmount: Double,
        isDebit: Boolean,
        newBudgetMonth: String = transaction.importedAtMonth
    ) {
        viewModelScope.launch {
            val targetMonth = newBudgetMonth.trim().ifBlank { transaction.importedAtMonth }
            val updated = transaction.copy(
                label = newLabel,
                date = newDate,
                amount = newAmount,
                isDebit = isDebit,
                importedAtMonth = targetMonth
            )
            dao.updateTransaction(updated)
        }
    }

    fun deleteSingleTransaction(transactionId: Int) {
        viewModelScope.launch {
            dao.deleteTransaction(transactionId)
        }
    }

    fun deleteMostRecentMonthTransactions(month: String) {
        val pid = activeProfileId.value ?: return
        viewModelScope.launch {
            dao.deleteTransactionsForMonth(pid, month)
            dao.deleteCheckingBalance(pid, month)
            selectedMonth.value = month
        }
    }
}

