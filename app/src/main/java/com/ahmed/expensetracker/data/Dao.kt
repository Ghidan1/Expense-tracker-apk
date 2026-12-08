package com.ahmed.expensetracker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM accounts ORDER BY id")
    fun accounts(): Flow<List<Account>>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun accountById(id: Long): Account?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAccount(account: Account)

    @Update
    suspend fun updateAccount(account: Account)

    @Query("SELECT * FROM expenses WHERE accountId = :accountId ORDER BY date DESC, id DESC")
    fun expensesForAccount(accountId: Long): Flow<List<Expense>>

    @Query("SELECT * FROM expenses ORDER BY date DESC, id DESC")
    suspend fun allExpenses(): List<Expense>

    @Query("SELECT * FROM expenses ORDER BY date DESC, id DESC")
    fun allExpensesFlow(): Flow<List<Expense>>

    @Query("SELECT * FROM expenses WHERE accountId = :accountId AND date LIKE :monthPrefix || '%' ORDER BY date DESC")
    suspend fun expensesForMonth(accountId: Long, monthPrefix: String): List<Expense>

    @Query("SELECT COUNT(*) FROM expenses WHERE accountId = :accountId AND amount = :amount AND date = :date AND note = :note")
    suspend fun countDuplicate(accountId: Long, amount: Double, date: String, note: String): Int

    @Query("SELECT COUNT(*) FROM expenses WHERE accountId = :accountId AND reference != '' AND reference = :ref")
    suspend fun countDuplicateByRef(accountId: Long, ref: String): Int

    @Insert
    suspend fun insertExpense(expense: Expense): Long

    @Update
    suspend fun updateExpense(expense: Expense)

    @Delete
    suspend fun deleteExpense(expense: Expense)

    @Query("DELETE FROM expenses")
    suspend fun deleteAllExpenses()

    @Query("SELECT * FROM budgets WHERE accountId = :accountId")
    fun budgetsForAccount(accountId: Long): Flow<List<Budget>>

    @Query("SELECT * FROM budgets")
    suspend fun allBudgets(): List<Budget>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudget(budget: Budget)

    @Delete
    suspend fun deleteBudget(budget: Budget)

    @Query("DELETE FROM budgets")
    suspend fun deleteAllBudgets()

    @Query("SELECT * FROM subscriptions WHERE accountId = :accountId ORDER BY nextRenewalDate")
    fun subscriptionsForAccount(accountId: Long): Flow<List<Subscription>>

    @Query("SELECT * FROM subscriptions")
    suspend fun allSubscriptions(): List<Subscription>

    @Insert
    suspend fun insertSubscription(subscription: Subscription): Long

    @Update
    suspend fun updateSubscription(subscription: Subscription)

    @Delete
    suspend fun deleteSubscription(subscription: Subscription)

    @Query("DELETE FROM subscriptions")
    suspend fun deleteAllSubscriptions()

    @Query("SELECT * FROM installments WHERE accountId = :accountId ORDER BY firstInstallmentDate")
    fun installmentsForAccount(accountId: Long): Flow<List<Installment>>

    @Query("SELECT * FROM installments")
    suspend fun allInstallments(): List<Installment>

    @Insert
    suspend fun insertInstallment(installment: Installment): Long

    @Update
    suspend fun updateInstallment(installment: Installment)

    @Delete
    suspend fun deleteInstallment(installment: Installment)

    @Query("DELETE FROM installments")
    suspend fun deleteAllInstallments()
}
