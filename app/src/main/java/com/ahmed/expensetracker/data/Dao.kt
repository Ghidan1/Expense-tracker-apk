package com.ahmed.expensetracker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** إجماليات حساب واحد من SQL مباشرة — المبالغ قروش. */
data class AccountTotalsRow(val accountId: Long, val outTotal: Long, val inTotal: Long)

data class MonthTotalsRow(val outTotal: Long, val inTotal: Long, val count: Int)

data class RangeTotalsRow(val outTotal: Long, val inTotal: Long)

data class DayOutRow(val date: String, val outTotal: Long)

data class CategorySpendRow(val category: String, val total: Long)

/** مرشح اشتراك: تاجر+مبلغ+شهر واحد — التجميع النهائي في Kotlin على نتيجة صغيرة. */
data class SubscriptionCandidateRow(val note: String, val amount: Long, val month: String)

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM accounts ORDER BY id")
    fun accounts(): Flow<List<Account>>

    @Query("SELECT * FROM accounts ORDER BY id")
    suspend fun accountsList(): List<Account>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun accountById(id: Long): Account?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAccount(account: Account)

    @Update
    suspend fun updateAccount(account: Account)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccounts(accounts: List<Account>)

    @Query("DELETE FROM accounts")
    suspend fun deleteAllAccounts()

    @Query("SELECT COUNT(*) FROM accounts")
    suspend fun countAccounts(): Int

    @Query("SELECT MAX(id) FROM accounts")
    suspend fun maxAccountId(): Long?

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteAccountById(id: Long)

    @Query("DELETE FROM expenses WHERE accountId = :accountId")
    suspend fun deleteExpensesForAccount(accountId: Long)

    @Query("DELETE FROM budgets WHERE accountId = :accountId")
    suspend fun deleteBudgetsForAccount(accountId: Long)

    @Query("DELETE FROM subscriptions WHERE accountId = :accountId")
    suspend fun deleteSubscriptionsForAccount(accountId: Long)

    @Query("DELETE FROM installments WHERE accountId = :accountId")
    suspend fun deleteInstallmentsForAccount(accountId: Long)

    /** أقساط كل حسابات الكريديت (للتوقّع) — مش مربوطة بحساب بعينه. */
    @Query(
        "SELECT i.* FROM installments i JOIN accounts a ON i.accountId = a.id " +
            "WHERE a.kind = 'credit' ORDER BY i.firstInstallmentDate"
    )
    fun creditInstallmentsFlow(): Flow<List<Installment>>

    /** تكرار بالمرجع في أي حساب (لمعاينة SMS قبل اختيار الحساب). */
    @Query("SELECT COUNT(*) FROM expenses WHERE reference != '' AND reference = :ref")
    suspend fun countDuplicateByRefAny(ref: String): Int

    @Query("SELECT COUNT(*) FROM expenses WHERE amount = :amount AND date = :date AND note = :note")
    suspend fun countDuplicateAny(amount: Long, date: String, note: String): Int

    /** إنشاء حساب جديد: الـ id = أكبر id موجود + 1، جوه معاملة واحدة. */
    @Transaction
    suspend fun createAccount(
        name: String, bank: String, kind: String,
        last4: String, linkedCardLast4: String?, openingBalance: Long,
        shortName: String = ""
    ): Account {
        val account = Account(
            id = (maxAccountId() ?: 0L) + 1L,
            name = name, bank = bank, kind = kind, last4 = last4,
            linkedCardLast4 = linkedCardLast4,
            openingBalance = if (kind == "credit") 0L else openingBalance,
            shortName = shortName.trim().ifBlank { defaultShortName(name, bank, kind, last4) }
        )
        insertAccount(account)
        return account
    }

    /**
     * حذف حساب وكل اللي يخصه (حركات/ميزانيات/اشتراكات/أقساط) في معاملة واحدة.
     * بيرجع false لو ده آخر حساب فاضل — التطبيق لازم يفضل فيه حساب واحد على الأقل.
     */
    @Transaction
    suspend fun deleteAccountCascade(accountId: Long): Boolean {
        if (countAccounts() <= 1) return false
        if (accountById(accountId) == null) return false
        deleteExpensesForAccount(accountId)
        deleteBudgetsForAccount(accountId)
        deleteSubscriptionsForAccount(accountId)
        deleteInstallmentsForAccount(accountId)
        deleteAccountById(accountId)
        return true
    }

    @Query("SELECT * FROM expenses WHERE accountId = :accountId ORDER BY date DESC, id DESC")
    fun expensesForAccount(accountId: Long): Flow<List<Expense>>

    @Query("SELECT * FROM expenses ORDER BY date DESC, id DESC")
    suspend fun allExpenses(): List<Expense>

    // ---------- SQL aggregates (قروش) ----------
    @Query(
        "SELECT accountId, " +
            "COALESCE(SUM(CASE WHEN direction = 'out' THEN amount ELSE 0 END), 0) AS outTotal, " +
            "COALESCE(SUM(CASE WHEN direction = 'in' THEN amount ELSE 0 END), 0) AS inTotal " +
            "FROM expenses GROUP BY accountId"
    )
    fun accountTotalsFlow(): Flow<List<AccountTotalsRow>>

    @Query(
        "SELECT accountId, " +
            "COALESCE(SUM(CASE WHEN direction = 'out' THEN amount ELSE 0 END), 0) AS outTotal, " +
            "COALESCE(SUM(CASE WHEN direction = 'in' THEN amount ELSE 0 END), 0) AS inTotal " +
            "FROM expenses GROUP BY accountId"
    )
    suspend fun accountTotalsList(): List<AccountTotalsRow>

    @Query(
        "SELECT COALESCE(SUM(CASE WHEN direction = 'out' THEN amount ELSE 0 END), 0) AS outTotal, " +
            "COALESCE(SUM(CASE WHEN direction = 'in' THEN amount ELSE 0 END), 0) AS inTotal, " +
            "COUNT(*) AS count FROM expenses WHERE accountId = :accountId AND date LIKE :monthPrefix || '%'"
    )
    fun monthTotalsFlow(accountId: Long, monthPrefix: String): Flow<MonthTotalsRow>

    @Query(
        "SELECT COALESCE(SUM(CASE WHEN direction = 'out' THEN amount ELSE 0 END), 0) AS outTotal, " +
            "COALESCE(SUM(CASE WHEN direction = 'in' THEN amount ELSE 0 END), 0) AS inTotal, " +
            "COUNT(*) AS count FROM expenses WHERE accountId = :accountId AND date LIKE :monthPrefix || '%'"
    )
    suspend fun monthTotals(accountId: Long, monthPrefix: String): MonthTotalsRow

    @Query(
        "SELECT COALESCE(SUM(CASE WHEN direction = 'out' THEN amount ELSE 0 END), 0) AS outTotal, " +
            "COALESCE(SUM(CASE WHEN direction = 'in' THEN amount ELSE 0 END), 0) AS inTotal " +
            "FROM expenses WHERE accountId = :accountId AND date BETWEEN :fromDate AND :toDate"
    )
    fun rangeTotalsFlow(accountId: Long, fromDate: String, toDate: String): Flow<RangeTotalsRow>

    @Query(
        "SELECT date, COALESCE(SUM(amount), 0) AS outTotal FROM expenses " +
            "WHERE accountId = :accountId AND direction = 'out' AND date >= :fromDate " +
            "GROUP BY date ORDER BY date"
    )
    fun dailyOutFlow(accountId: Long, fromDate: String): Flow<List<DayOutRow>>

    @Query(
        "SELECT category, COALESCE(SUM(amount), 0) AS total FROM expenses " +
            "WHERE accountId = :accountId AND direction = 'out' AND date LIKE :monthPrefix || '%' " +
            "GROUP BY category ORDER BY total DESC"
    )
    fun categoryMonthFlow(accountId: Long, monthPrefix: String): Flow<List<CategorySpendRow>>

    @Query(
        "SELECT category, COALESCE(SUM(amount), 0) AS total FROM expenses " +
            "WHERE accountId = :accountId AND direction = 'out' AND date LIKE :monthPrefix || '%' " +
            "GROUP BY category ORDER BY total DESC"
    )
    suspend fun categoryMonth(accountId: Long, monthPrefix: String): List<CategorySpendRow>

    @Query("SELECT DISTINCT category FROM expenses WHERE accountId = :accountId ORDER BY category")
    fun usedCategoriesFlow(accountId: Long): Flow<List<String>>

    @Query(
        "SELECT note, amount, substr(date, 1, 7) AS month FROM expenses " +
            "WHERE accountId = :accountId AND direction = 'out' AND length(date) >= 7 AND trim(note) != '' " +
            "GROUP BY lower(trim(note)), amount, substr(date, 1, 7)"
    )
    fun subscriptionCandidatesFlow(accountId: Long): Flow<List<SubscriptionCandidateRow>>

    @Query("SELECT COUNT(*) FROM expenses WHERE accountId = :accountId AND amount = :amount AND date = :date AND note = :note")
    suspend fun countDuplicate(accountId: Long, amount: Long, date: String, note: String): Int

    @Query("SELECT COUNT(*) FROM expenses WHERE accountId = :accountId AND reference != '' AND reference = :ref")
    suspend fun countDuplicateByRef(accountId: Long, ref: String): Int

    @Insert
    suspend fun insertExpense(expense: Expense): Long

    @Insert
    suspend fun insertExpenses(expenses: List<Expense>)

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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudgets(budgets: List<Budget>)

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

    @Insert
    suspend fun insertSubscriptions(subscriptions: List<Subscription>)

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

    @Insert
    suspend fun insertInstallments(installments: List<Installment>)

    @Update
    suspend fun updateInstallment(installment: Installment)

    /** زيادة ذرّية لشهر مدفوع — من غير قراءة/تعديل/كتابة، ومع حارس الحد الكلي. */
    @Query("UPDATE installments SET monthsPaid = monthsPaid + 1 WHERE id = :id AND monthsPaid < totalMonths")
    suspend fun incrementInstallmentPaid(id: Long): Int

    @Delete
    suspend fun deleteInstallment(installment: Installment)

    @Query("DELETE FROM installments")
    suspend fun deleteAllInstallments()

    // ---------- قواعد التصنيف المتعلَّمة ----------
    @Query("SELECT * FROM merchant_rules")
    fun merchantRulesFlow(): Flow<List<MerchantRule>>

    @Query("SELECT * FROM merchant_rules")
    suspend fun allMerchantRules(): List<MerchantRule>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMerchantRule(rule: MerchantRule)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMerchantRules(rules: List<MerchantRule>)

    @Query("DELETE FROM merchant_rules")
    suspend fun deleteAllMerchantRules()

    /**
     * استبدال كل البيانات في معاملة واحدة: لو أي خطوة فشلت، البيانات القديمة تفضل زي ما هي.
     * الـ JSON بيتحلّل ويتحقق منه بالكامل قبل ما نوصل هنا أصلًا.
     */
    @Transaction
    suspend fun replaceAllData(
        accounts: List<Account>,
        expenses: List<Expense>,
        budgets: List<Budget>,
        subscriptions: List<Subscription>,
        installments: List<Installment>,
        merchantRules: List<MerchantRule>
    ) {
        // الحسابات نفسها بتستبدل بالكامل — حسابات صاحب الملف بتتنشأ زي ما هي
        // بنفس الـ ids، فكل الحركات/الأقساط/الميزانيات بتفضل مربوطة صح.
        deleteAllExpenses()
        deleteAllBudgets()
        deleteAllSubscriptions()
        deleteAllInstallments()
        deleteAllMerchantRules()
        deleteAllAccounts()
        if (accounts.isNotEmpty()) insertAccounts(accounts)
        if (expenses.isNotEmpty()) insertExpenses(expenses)
        if (budgets.isNotEmpty()) upsertBudgets(budgets)
        if (subscriptions.isNotEmpty()) insertSubscriptions(subscriptions)
        if (installments.isNotEmpty()) insertInstallments(installments)
        if (merchantRules.isNotEmpty()) upsertMerchantRules(merchantRules)
    }

    /** إدخال دفعة SMS في معاملة واحدة — إما الكل أو لا شيء. */
    @Transaction
    suspend fun insertSmsBatch(expenses: List<Expense>) {
        if (expenses.isNotEmpty()) insertExpenses(expenses)
    }
}
