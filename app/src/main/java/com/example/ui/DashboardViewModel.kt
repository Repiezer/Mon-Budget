package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Account
import com.example.data.AccountHistory
import com.example.data.AccountTranche
import com.example.data.getTranches
import com.example.data.withTranches
import com.example.data.BankTransaction
import com.example.data.BudgetDao
import com.example.data.Category
import com.example.data.ProjectGoal
import com.example.data.CheckingBalance
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DashboardViewModel(private val dao: BudgetDao) : ViewModel() {
    val activeProfileId = MutableStateFlow<Int?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val checkingBalances: StateFlow<List<CheckingBalance>> = activeProfileId.flatMapLatest { pid ->
        if (pid == null) flowOf(emptyList()) else dao.getCheckingBalances(pid)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val latestCheckingBalance: StateFlow<CheckingBalance?> = checkingBalances.map { list ->
        list.filter { it.endBalance != null || it.startBalance != null }.maxByOrNull { it.monthKey }
            ?: list.maxByOrNull { it.monthKey }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val accounts: StateFlow<List<Account>> = activeProfileId.flatMapLatest { pid ->
        if (pid == null) flowOf(emptyList()) else dao.getAllAccounts(pid)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val accountHistory: StateFlow<List<AccountHistory>> = activeProfileId.flatMapLatest { pid ->
        if (pid == null) flowOf(emptyList()) else dao.getAccountHistory(pid)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val goals: StateFlow<List<ProjectGoal>> = activeProfileId.flatMapLatest { pid ->
        if (pid == null) flowOf(emptyList()) else dao.getAllProjectGoals(pid)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val categories: StateFlow<List<Category>> = activeProfileId.flatMapLatest { pid ->
        if (pid == null) flowOf(emptyList()) else dao.getAllCategories(pid)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val transactions: StateFlow<List<BankTransaction>> = activeProfileId.flatMapLatest { pid ->
        if (pid == null) flowOf(emptyList()) else dao.getAllTransactions(pid)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun setActiveProfileId(id: Int) {
        activeProfileId.value = id
    }

    fun upsertAccount(account: Account, date: String = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())) {
        val pid = activeProfileId.value ?: account.profileId
        viewModelScope.launch {
            val accountToSave = account.copy(profileId = pid)
            dao.upsertAccount(accountToSave)
            val yearMonth = if (date.length >= 7) date.take(7) else SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
            // Enforce at most one entry per account per month
            dao.deleteAccountHistoryForMonth(pid, accountToSave.id, yearMonth)
            dao.insertAccountHistory(
                AccountHistory(
                    profileId = pid,
                    accountId = accountToSave.id,
                    accountName = accountToSave.name,
                    balance = accountToSave.balance,
                    date = date,
                    availabilityDate = accountToSave.availabilityDate,
                    tranchesJson = accountToSave.tranchesJson
                )
            )
        }
    }

    fun updateAccountHistory(history: AccountHistory) {
        viewModelScope.launch {
            dao.updateAccountHistory(history)
        }
    }

    fun deleteAccountHistoryEntry(historyId: Int) {
        viewModelScope.launch {
            dao.deleteAccountHistoryEntry(historyId)
        }
    }

    fun deleteAccount(accountId: Int) {
        viewModelScope.launch {
            dao.deleteAccount(accountId)
        }
    }

    fun upsertProjectGoal(goal: ProjectGoal) {
        val pid = activeProfileId.value ?: goal.profileId
        viewModelScope.launch {
            dao.upsertProjectGoal(goal.copy(profileId = pid))
        }
    }

    fun deleteProjectGoal(goalId: Int) {
        viewModelScope.launch {
            val pid = activeProfileId.value
            val currentGoals = if (pid != null) {
                dao.getAllProjectGoalsList().filter { it.profileId == pid }
            } else goals.value
            val goal = currentGoals.firstOrNull { it.id == goalId }
            if (goal != null && isSecurityCushionGoal(goal)) {
                val cushionCount = currentGoals.count { isSecurityCushionGoal(it) }
                // If there's only 1 cushion, don't delete it; but allow deleting if there are duplicates
                if (cushionCount <= 1) {
                    return@launch
                }
            }
            dao.deleteProjectGoal(goalId)
        }
    }

    fun upsertCategory(category: Category) {
        val pid = activeProfileId.value ?: category.profileId
        viewModelScope.launch {
            dao.insertCategory(category.copy(profileId = pid))
        }
    }

    fun upsertCheckingBalance(balance: CheckingBalance) {
        viewModelScope.launch {
            dao.upsertCheckingBalance(balance)
        }
    }

    fun updateCategoryEstimatedBudget(categoryId: Int, newBudget: Double) {
        viewModelScope.launch {
            val cat = categories.value.firstOrNull { it.id == categoryId } ?: return@launch
            dao.insertCategory(cat.copy(estimatedBudget = newBudget))
        }
    }

    fun updateCheckingBalanceManually(checkingBalance: CheckingBalance?, newEndBalance: Double) {
        val pid = activeProfileId.value ?: checkingBalance?.profileId ?: 0
        if (pid <= 0) return
        viewModelScope.launch {
            if (checkingBalance != null) {
                val preservedImported = checkingBalance.importedEndBalance ?: checkingBalance.endBalance
                dao.upsertCheckingBalance(
                    checkingBalance.copy(
                        endBalance = newEndBalance,
                        importedEndBalance = preservedImported
                    )
                )
            } else {
                val monthKey = getCurrentYearMonth()
                dao.upsertCheckingBalance(
                    CheckingBalance(
                        monthKey = monthKey,
                        profileId = pid,
                        endBalance = newEndBalance,
                        importedEndBalance = null
                    )
                )
            }
        }
    }

    fun restoreCheckingBalanceFromStatement(checkingBalance: CheckingBalance) {
        val original = checkingBalance.importedEndBalance ?: return
        viewModelScope.launch {
            dao.upsertCheckingBalance(
                checkingBalance.copy(endBalance = original)
            )
        }
    }

    fun transferSurplusToSavings(checkingBalance: CheckingBalance, targetAccount: Account, amount: Double) {
        val pid = activeProfileId.value ?: targetAccount.profileId
        viewModelScope.launch {
            val currentEnd = checkingBalance.endBalance ?: checkingBalance.startBalance ?: 0.0
            val newCheckingEnd = maxOf(0.0, currentEnd - amount)
            val preservedImported = checkingBalance.importedEndBalance ?: checkingBalance.endBalance
            val updatedChecking = checkingBalance.copy(
                endBalance = newCheckingEnd,
                importedEndBalance = preservedImported
            )
            dao.upsertCheckingBalance(updatedChecking)

            val tranches = targetAccount.getTranches().toMutableList()
            val immIdx = tranches.indexOfFirst {
                it.availabilityDate.isNullOrBlank() || it.availabilityDate.equals("Immédiate", ignoreCase = true) || it.availabilityDate.equals("Immediat", ignoreCase = true)
            }
            val updatedTranches = if (immIdx >= 0) {
                tranches[immIdx] = tranches[immIdx].copy(amount = tranches[immIdx].amount + amount)
                tranches
            } else if (tranches.isNotEmpty()) {
                tranches.add(com.example.data.AccountTranche(label = "Surplus compte courant", amount = amount, availabilityDate = null))
                tranches
            } else {
                listOf(com.example.data.AccountTranche(label = "Disponible", amount = targetAccount.balance + amount, availabilityDate = null))
            }

            val updatedAccount = targetAccount.withTranches(updatedTranches).copy(
                balance = targetAccount.balance + amount,
                profileId = pid
            )
            dao.upsertAccount(updatedAccount)

            val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val yearMonth = todayStr.take(7)
            dao.deleteAccountHistoryForMonth(pid, updatedAccount.id, yearMonth)
            dao.insertAccountHistory(
                AccountHistory(
                    profileId = pid,
                    accountId = updatedAccount.id,
                    accountName = updatedAccount.name,
                    balance = updatedAccount.balance,
                    date = todayStr,
                    availabilityDate = updatedAccount.availabilityDate,
                    tranchesJson = updatedAccount.tranchesJson
                )
            )
        }
    }

    fun transferFromSavingsToChecking(checkingBalance: CheckingBalance, sourceAccount: Account, amount: Double) {
        if (amount <= 0.0) return
        val pid = activeProfileId.value ?: sourceAccount.profileId
        viewModelScope.launch {
            val currentMonthKey = getCurrentYearMonth()
            val currentEnd = checkingBalance.endBalance ?: checkingBalance.startBalance ?: 0.0
            val preservedImported = checkingBalance.importedEndBalance ?: checkingBalance.endBalance

            val tranches = sourceAccount.getTranches().toMutableList()
            var remainingToDeduct = amount
            val updatedTranches = mutableListOf<com.example.data.AccountTranche>()

            // Deduct strictly from immediately available tranches first
            for (tr in tranches) {
                val key = normalizeDateToYearMonth(tr.availabilityDate)
                val isImmediate = key == null || key <= currentMonthKey
                if (isImmediate && remainingToDeduct > 0.0) {
                    val deducted = minOf(tr.amount, remainingToDeduct)
                    remainingToDeduct -= deducted
                    val left = tr.amount - deducted
                    if (left > 0.01) {
                        updatedTranches.add(tr.copy(amount = left))
                    }
                } else {
                    updatedTranches.add(tr)
                }
            }

            val actualTransferred = amount - remainingToDeduct
            if (actualTransferred <= 0.0) return@launch

            val updatedChecking = checkingBalance.copy(
                endBalance = currentEnd + actualTransferred,
                importedEndBalance = preservedImported
            )
            dao.upsertCheckingBalance(updatedChecking)

            val finalTranches = if (updatedTranches.isEmpty()) {
                listOf(com.example.data.AccountTranche(label = "Disponible", amount = 0.0, availabilityDate = null))
            } else {
                updatedTranches
            }
            val newAccountBalance = maxOf(0.0, sourceAccount.balance - actualTransferred)
            val updatedAccount = sourceAccount.withTranches(finalTranches).copy(
                balance = newAccountBalance,
                profileId = pid
            )
            dao.upsertAccount(updatedAccount)

            val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val yearMonth = todayStr.take(7)
            dao.deleteAccountHistoryForMonth(pid, updatedAccount.id, yearMonth)
            dao.insertAccountHistory(
                AccountHistory(
                    profileId = pid,
                    accountId = updatedAccount.id,
                    accountName = updatedAccount.name,
                    balance = updatedAccount.balance,
                    date = todayStr,
                    availabilityDate = updatedAccount.availabilityDate,
                    tranchesJson = updatedAccount.tranchesJson
                )
            )
        }
    }
}

