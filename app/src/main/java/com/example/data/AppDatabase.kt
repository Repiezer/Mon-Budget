package com.example.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {
    @Query("SELECT * FROM categories WHERE profileId = :profileId")
    fun getAllCategories(profileId: Int): Flow<List<Category>>

    @Query("SELECT * FROM categories WHERE profileId = :profileId")
    suspend fun getCategoriesSync(profileId: Int): List<Category>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: Category): Long

    @Query("DELETE FROM categories WHERE id = :categoryId")
    suspend fun deleteCategory(categoryId: Int)

    @Query("SELECT * FROM transactions WHERE profileId = :profileId")
    fun getAllTransactions(profileId: Int): Flow<List<BankTransaction>>

    @Query("SELECT * FROM transactions WHERE profileId = :profileId AND isValidated = 0")
    fun getPendingTransactions(profileId: Int): Flow<List<BankTransaction>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<BankTransaction>)

    @Update
    suspend fun updateTransaction(transaction: BankTransaction)

    @Query("DELETE FROM transactions WHERE profileId = :profileId AND importedAtMonth = :month")
    suspend fun deleteTransactionsForMonth(profileId: Int, month: String)

    @Query("DELETE FROM transactions WHERE id = :transactionId")
    suspend fun deleteTransaction(transactionId: Int)

    @Query("SELECT * FROM empirical_rules WHERE profileId = :profileId")
    fun getAllRulesFlow(profileId: Int): Flow<List<EmpiricalRule>>

    @Query("SELECT * FROM empirical_rules WHERE profileId = :profileId")
    suspend fun getAllRules(profileId: Int): List<EmpiricalRule>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: EmpiricalRule)

    @Query("DELETE FROM empirical_rules WHERE id = :ruleId")
    suspend fun deleteRule(ruleId: Int)

    @Query("SELECT * FROM accounts WHERE profileId = :profileId")
    fun getAllAccounts(profileId: Int): Flow<List<Account>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: Account)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccountReturningId(account: Account): Long

    @Query("DELETE FROM accounts WHERE id = :accountId")
    suspend fun deleteAccount(accountId: Int)

    @Query("SELECT * FROM project_goals WHERE profileId = :profileId")
    fun getAllProjectGoals(profileId: Int): Flow<List<ProjectGoal>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProjectGoal(goal: ProjectGoal)

    @Query("DELETE FROM project_goals WHERE id = :goalId")
    suspend fun deleteProjectGoal(goalId: Int)

    @Query("SELECT * FROM user_profiles")
    fun getAllProfiles(): Flow<List<UserProfile>>

    @Query("SELECT * FROM user_profiles")
    suspend fun getAllProfilesList(): List<UserProfile>

    @Query("SELECT * FROM accounts")
    suspend fun getAllAccountsList(): List<Account>

    @Query("SELECT * FROM account_history")
    suspend fun getAllAccountHistoryList(): List<AccountHistory>

    @Query("SELECT * FROM project_goals")
    suspend fun getAllProjectGoalsList(): List<ProjectGoal>

    @Query("SELECT * FROM categories")
    suspend fun getAllCategoriesList(): List<Category>

    @Query("SELECT * FROM empirical_rules")
    suspend fun getAllRulesList(): List<EmpiricalRule>

    @Query("SELECT * FROM transactions")
    suspend fun getAllTransactionsList(): List<BankTransaction>

    @Query("SELECT * FROM checking_balances")
    suspend fun getAllCheckingBalancesList(): List<CheckingBalance>

    @Query("UPDATE transactions SET isValidated = 1 WHERE profileId = :profileId AND importedAtMonth < :currentMonth")
    suspend fun validatePastTransactions(profileId: Int, currentMonth: String)

    @Query("UPDATE checking_balances SET isValidatedMonth = 1 WHERE profileId = :profileId AND monthKey < :currentMonth")
    suspend fun validatePastCheckingBalances(profileId: Int, currentMonth: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfile): Long

    @Query("DELETE FROM user_profiles WHERE id = :profileId")
    suspend fun deleteProfileOnly(profileId: Int)

    @Query("DELETE FROM categories WHERE profileId = :profileId")
    suspend fun deleteCategoriesByProfile(profileId: Int)

    @Query("DELETE FROM transactions WHERE profileId = :profileId")
    suspend fun deleteTransactionsByProfile(profileId: Int)

    @Query("DELETE FROM empirical_rules WHERE profileId = :profileId")
    suspend fun deleteEmpiricalRulesByProfile(profileId: Int)

    @Query("DELETE FROM accounts WHERE profileId = :profileId")
    suspend fun deleteAccountsByProfile(profileId: Int)

    @Query("DELETE FROM project_goals WHERE profileId = :profileId")
    suspend fun deleteProjectGoalsByProfile(profileId: Int)

    @Query("SELECT * FROM account_history WHERE profileId = :profileId ORDER BY date ASC")
    fun getAccountHistory(profileId: Int): Flow<List<AccountHistory>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccountHistory(history: AccountHistory)

    @Query("DELETE FROM account_history WHERE profileId = :profileId AND accountId = :accountId AND substr(date, 1, 7) = :yearMonth")
    suspend fun deleteAccountHistoryForMonth(profileId: Int, accountId: Int, yearMonth: String)

    @Update
    suspend fun updateAccountHistory(history: AccountHistory)

    @Query("DELETE FROM account_history WHERE id = :historyId")
    suspend fun deleteAccountHistoryEntry(historyId: Int)

    @Query("DELETE FROM account_history WHERE profileId = :profileId")
    suspend fun deleteAccountHistoryByProfile(profileId: Int)

    @Query("SELECT * FROM checking_balances WHERE profileId = :profileId ORDER BY monthKey DESC")
    fun getCheckingBalances(profileId: Int): Flow<List<CheckingBalance>>

    @Query("SELECT * FROM checking_balances WHERE profileId = :profileId ORDER BY monthKey DESC")
    suspend fun getCheckingBalancesList(profileId: Int): List<CheckingBalance>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckingBalance(balance: CheckingBalance)

    @Query("DELETE FROM checking_balances WHERE profileId = :profileId AND monthKey = :monthKey")
    suspend fun deleteCheckingBalance(profileId: Int, monthKey: String)

    @Query("DELETE FROM checking_balances WHERE profileId = :profileId")
    suspend fun deleteCheckingBalancesByProfile(profileId: Int)

    @Query("DELETE FROM categories")
    suspend fun deleteAllCategories()

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactions()

    @Query("DELETE FROM empirical_rules")
    suspend fun deleteAllRules()

    @Query("DELETE FROM accounts")
    suspend fun deleteAllAccounts()

    @Query("DELETE FROM account_history")
    suspend fun deleteAllAccountHistory()

    @Query("DELETE FROM project_goals")
    suspend fun deleteAllProjectGoals()

    @Query("DELETE FROM checking_balances")
    suspend fun deleteAllCheckingBalances()

    @Query("DELETE FROM user_profiles")
    suspend fun deleteAllProfiles()

    @Transaction
    suspend fun clearAllUserData() {
        deleteAllCategories()
        deleteAllTransactions()
        deleteAllRules()
        deleteAllAccounts()
        deleteAllAccountHistory()
        deleteAllProjectGoals()
        deleteAllCheckingBalances()
        deleteAllProfiles()
    }

    @Transaction
    suspend fun clearProfileChildren(profileId: Int) {
        deleteCategoriesByProfile(profileId)
        deleteTransactionsByProfile(profileId)
        deleteEmpiricalRulesByProfile(profileId)
        deleteAccountsByProfile(profileId)
        deleteAccountHistoryByProfile(profileId)
        deleteProjectGoalsByProfile(profileId)
        deleteCheckingBalancesByProfile(profileId)
    }

    @Transaction
    suspend fun deleteProfileAndAllData(profileId: Int) {
        clearProfileChildren(profileId)
        deleteProfileOnly(profileId)
    }
}

@Database(
    entities = [Category::class, BankTransaction::class, EmpiricalRule::class, Account::class, ProjectGoal::class, UserProfile::class, AccountHistory::class, CheckingBalance::class],
    version = 19,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun budgetDao(): BudgetDao
}

val MIGRATION_15_16 = object : Migration(15, 16) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE user_profiles ADD COLUMN enableSavings INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE user_profiles ADD COLUMN enableGoals INTEGER NOT NULL DEFAULT 1")
    }
}

val MIGRATION_16_17 = object : Migration(16, 17) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE checking_balances ADD COLUMN importedEndBalance REAL")
        db.execSQL("UPDATE checking_balances SET importedEndBalance = endBalance WHERE importedEndBalance IS NULL AND endBalance IS NOT NULL")
    }
}

val MIGRATION_17_18 = object : Migration(17, 18) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `checking_balances_new` (
                `monthKey` TEXT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `startBalance` REAL,
                `endBalance` REAL,
                `balanceDate` TEXT,
                `isValidatedMonth` INTEGER NOT NULL,
                `importedEndBalance` REAL,
                PRIMARY KEY(`profileId`, `monthKey`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT OR REPLACE INTO `checking_balances_new` (
                `monthKey`, `profileId`, `startBalance`, `endBalance`, `balanceDate`, `isValidatedMonth`, `importedEndBalance`
            )
            SELECT `monthKey`, `profileId`, `startBalance`, `endBalance`, `balanceDate`, `isValidatedMonth`, `importedEndBalance`
            FROM `checking_balances`
            """.trimIndent()
        )
        db.execSQL("DROP TABLE `checking_balances`")
        db.execSQL("ALTER TABLE `checking_balances_new` RENAME TO `checking_balances`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_checking_balances_profileId` ON `checking_balances` (`profileId`)")
    }
}

val MIGRATION_18_19 = object : Migration(18, 19) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `user_profiles` ADD COLUMN `profileUid` TEXT NOT NULL DEFAULT ''")
        val cursor = db.query("SELECT `id` FROM `user_profiles`")
        cursor.use {
            while (it.moveToNext()) {
                val id = it.getInt(0)
                val uid = java.util.UUID.randomUUID().toString()
                db.execSQL("UPDATE `user_profiles` SET `profileUid` = ? WHERE `id` = ?", arrayOf<Any>(uid, id))
            }
        }
    }
}
