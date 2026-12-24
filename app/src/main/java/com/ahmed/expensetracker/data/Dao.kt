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

    @Query("DELETE FROM statement_payments WHERE accountId = :accountId")
    suspend fun deleteStatementPaymentsForAccount(accountId: Long)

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
        deleteStatementPaymentsForAccount(accountId)
        deleteLinkedDigitsForAccount(accountId)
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
            "COUNT(*) AS count FROM expenses WHERE accountId = :accountId AND date LIKE :monthPrefix || '%' " +
            "AND category != 'تحويل داخلي'"
    )
    fun monthTotalsFlow(accountId: Long, monthPrefix: String): Flow<MonthTotalsRow>

    @Query(
        "SELECT COALESCE(SUM(CASE WHEN direction = 'out' THEN amount ELSE 0 END), 0) AS outTotal, " +
            "COALESCE(SUM(CASE WHEN direction = 'in' THEN amount ELSE 0 END), 0) AS inTotal, " +
            "COUNT(*) AS count FROM expenses WHERE accountId = :accountId AND date LIKE :monthPrefix || '%' " +
            "AND category != 'تحويل داخلي'"
    )
    suspend fun monthTotals(accountId: Long, monthPrefix: String): MonthTotalsRow

    @Query(
        "SELECT COALESCE(SUM(CASE WHEN direction = 'out' THEN amount ELSE 0 END), 0) AS outTotal, " +
            "COALESCE(SUM(CASE WHEN direction = 'in' THEN amount ELSE 0 END), 0) AS inTotal " +
            "FROM expenses WHERE accountId = :accountId AND date BETWEEN :fromDate AND :toDate " +
            "AND category != 'تحويل داخلي'"
    )
    fun rangeTotalsFlow(accountId: Long, fromDate: String, toDate: String): Flow<RangeTotalsRow>

    @Query(
        "SELECT COALESCE(SUM(CASE WHEN direction = 'out' THEN amount ELSE 0 END), 0) AS outTotal, " +
            "COALESCE(SUM(CASE WHEN direction = 'in' THEN amount ELSE 0 END), 0) AS inTotal " +
            "FROM expenses WHERE accountId = :accountId AND date BETWEEN :fromDate AND :toDate " +
            "AND category != 'تحويل داخلي'"
    )
    suspend fun rangeTotalsList(accountId: Long, fromDate: String, toDate: String): RangeTotalsRow

    @Query(
        "SELECT date, COALESCE(SUM(amount), 0) AS outTotal FROM expenses " +
            "WHERE accountId = :accountId AND direction = 'out' AND date >= :fromDate " +
            "AND category != 'تحويل داخلي' " +
            "GROUP BY date ORDER BY date"
    )
    fun dailyOutFlow(accountId: Long, fromDate: String): Flow<List<DayOutRow>>

    @Query(
        "SELECT category, COALESCE(SUM(amount), 0) AS total FROM expenses " +
            "WHERE accountId = :accountId AND direction = 'out' AND date LIKE :monthPrefix || '%' " +
            "AND category != 'تحويل داخلي' " +
            "GROUP BY category ORDER BY total DESC"
    )
    fun categoryMonthFlow(accountId: Long, monthPrefix: String): Flow<List<CategorySpendRow>>

    @Query(
        "SELECT category, COALESCE(SUM(amount), 0) AS total FROM expenses " +
            "WHERE accountId = :accountId AND direction = 'out' AND date LIKE :monthPrefix || '%' " +
            "AND category != 'تحويل داخلي' " +
            "GROUP BY category ORDER BY total DESC"
    )
    suspend fun categoryMonth(accountId: Long, monthPrefix: String): List<CategorySpendRow>

    @Query("SELECT DISTINCT category FROM expenses WHERE accountId = :accountId ORDER BY category")
    fun usedCategoriesFlow(accountId: Long): Flow<List<String>>

    @Query(
        "SELECT note, amount, substr(date, 1, 7) AS month FROM expenses " +
            "WHERE accountId = :accountId AND direction = 'out' AND length(date) >= 7 AND trim(note) != '' " +
            "AND category != 'تحويل داخلي' " +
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

    // ---------- سداد كشوفات الكريديت ----------
    @Query("SELECT * FROM statement_payments WHERE accountId = :accountId ORDER BY statementMonth DESC")
    fun statementPaymentsFlow(accountId: Long): Flow<List<StatementPayment>>

    @Query("SELECT * FROM statement_payments ORDER BY accountId, statementMonth")
    suspend fun allStatementPayments(): List<StatementPayment>

    @Query("SELECT * FROM statement_payments WHERE accountId = :accountId")
    suspend fun statementPaymentsForAccount(accountId: Long): List<StatementPayment>

    /** تأكيد دفع كشف — IGNORE عشان الدوس مرتين/التنبيه والزرار مع بعض ميكرروش. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertStatementPayment(payment: StatementPayment): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertStatementPayments(payments: List<StatementPayment>)

    @Query("DELETE FROM statement_payments WHERE accountId = :accountId AND statementMonth = :statementMonth")
    suspend fun deleteStatementPayment(accountId: Long, statementMonth: String)

    @Query("DELETE FROM statement_payments")
    suspend fun deleteAllStatementPayments()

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
        merchantRules: List<MerchantRule>,
        linkedDigits: List<LinkedDigit> = emptyList(),
        pending: List<PendingTransaction> = emptyList(),
        statementPayments: List<StatementPayment> = emptyList(),
        savingsGoals: List<SavingsGoal> = emptyList(),
        debts: List<DebtItem> = emptyList()
    ) {
        // الحسابات نفسها بتستبدل بالكامل — حسابات صاحب الملف بتتنشأ زي ما هي
        // بنفس الـ ids، فكل الحركات/الأقساط/الميزانيات بتفضل مربوطة صح.
        deleteAllExpenses()
        deleteAllBudgets()
        deleteAllSubscriptions()
        deleteAllInstallments()
        deleteAllMerchantRules()
        deleteAllStatementPayments()
        deleteAllLinkedDigits()
        deleteAllPending()
        deleteAllSavingsGoals()
        deleteAllDebts()
        deleteAllAccounts()
        if (accounts.isNotEmpty()) insertAccounts(accounts)
        if (expenses.isNotEmpty()) insertExpenses(expenses)
        if (budgets.isNotEmpty()) upsertBudgets(budgets)
        if (subscriptions.isNotEmpty()) insertSubscriptions(subscriptions)
        if (installments.isNotEmpty()) insertInstallments(installments)
        if (merchantRules.isNotEmpty()) upsertMerchantRules(merchantRules)
        // ربط/وارد بيشاور على حسابات مش في الملف بيترمي — مفيش بيانات يتيمة
        val accountIds = accounts.map { it.id }.toSet()
        val validPayments = statementPayments.filter { it.accountId in accountIds }
        if (validPayments.isNotEmpty()) {
            insertStatementPayments(validPayments.map { it.copy(id = 0) })
        }
        val validLinks = linkedDigits.filter { it.accountId in accountIds }
        if (validLinks.isNotEmpty()) upsertLinkedDigits(validLinks)
        if (pending.isNotEmpty()) insertPending(pending.map { it.copy(id = 0) })
        if (savingsGoals.isNotEmpty()) insertSavingsGoals(savingsGoals.map { it.copy(id = 0) })
        if (debts.isNotEmpty()) insertDebts(debts.map { it.copy(id = 0) })
    }


    // ---------- ربط أرقام دائم + وارد محتاج تصنيف ----------
    @Query("SELECT * FROM linked_digits")
    fun linkedDigitsFlow(): Flow<List<LinkedDigit>>

    @Query("SELECT * FROM linked_digits")
    suspend fun allLinkedDigits(): List<LinkedDigit>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLinkedDigit(digit: LinkedDigit)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLinkedDigits(digits: List<LinkedDigit>)

    @Query("DELETE FROM linked_digits WHERE accountId = :accountId")
    suspend fun deleteLinkedDigitsForAccount(accountId: Long)

    @Query("DELETE FROM linked_digits")
    suspend fun deleteAllLinkedDigits()

    @Query("SELECT * FROM pending_transactions ORDER BY createdAt DESC, id DESC")
    fun pendingFlow(): Flow<List<PendingTransaction>>

    @Query("SELECT * FROM pending_transactions ORDER BY createdAt DESC, id DESC")
    suspend fun allPending(): List<PendingTransaction>

    @Query("SELECT COUNT(*) FROM pending_transactions")
    fun pendingCountFlow(): Flow<Int>

    @Insert
    suspend fun insertPending(items: List<PendingTransaction>)

    @Query("DELETE FROM pending_transactions WHERE id IN (:ids)")
    suspend fun deletePendingByIds(ids: List<Long>)

    @Query("SELECT COUNT(*) FROM pending_transactions WHERE rawSms = :rawSms")
    suspend fun countPendingByRawSms(rawSms: String): Int

    @Query("DELETE FROM pending_transactions WHERE rawSms = :rawSms")
    suspend fun deletePendingByRawSms(rawSms: String)

    @Query("DELETE FROM pending_transactions")
    suspend fun deleteAllPending()

    /**
     * حفظ ذكي ذرّي: إنشاء حسابات جديدة (من أرقام مش معروفة) + ربط دائم +
     * إدخال عمليات + وارد لاحقًا — الكل في معاملة واحدة، إما كله أو لا شيء.
     * [newAccounts] بمفتاح آخر 4 أرقام، و[expenses] بحساب موجود أو بمفتاح حساب جديد.
     */
    @Transaction
    suspend fun applySmartSave(
        newAccounts: Map<String, NewAccountSpec>,
        permanentLinks: List<LinkedDigit>,
        expenses: List<ExpenseDraft>,
        pending: List<PendingTransaction>
    ): Map<String, Long> {
        val createdIds = mutableMapOf<String, Long>()
        for ((last4, spec) in newAccounts) {
            val account = createAccount(
                name = spec.name, bank = spec.bank, kind = spec.kind,
                last4 = last4, linkedCardLast4 = null,
                openingBalance = spec.openingBalance, shortName = spec.shortName
            )
            createdIds[last4] = account.id
        }
        if (permanentLinks.isNotEmpty()) upsertLinkedDigits(permanentLinks)
        val resolved = expenses.mapNotNull { draft ->
            val accountId = draft.accountId
                ?: draft.newAccountLast4?.let { createdIds[it] }
                ?: return@mapNotNull null
            draft.expense.copy(accountId = accountId)
        }
        if (resolved.isNotEmpty()) insertExpenses(resolved)
        if (pending.isNotEmpty()) insertPending(pending)
        return createdIds
    }

    /**
     * تعيين عمليات وارد لحساب (موجود أو جديد يتنشأ هنا) في معاملة واحدة:
     * إدخال العمليات + حذفها من الوارد + ربط دائم اختياري.
     */
    @Transaction
    suspend fun assignPending(
        pendingIds: List<Long>,
        expenses: List<ExpenseDraft>,
        newAccountLast4: String?,
        newAccount: NewAccountSpec?,
        permanentLink: LinkedDigit?
    ): Long? {
        var createdId: Long? = null
        if (newAccount != null && newAccountLast4 != null) {
            createdId = createAccount(
                name = newAccount.name, bank = newAccount.bank, kind = newAccount.kind,
                last4 = newAccountLast4, linkedCardLast4 = null,
                openingBalance = newAccount.openingBalance, shortName = newAccount.shortName
            ).id
        }
        val resolved = expenses.mapNotNull { draft ->
            val accountId = draft.accountId ?: createdId ?: return@mapNotNull null
            draft.expense.copy(accountId = accountId)
        }
        if (resolved.isNotEmpty()) insertExpenses(resolved)
        if (permanentLink != null) {
            upsertLinkedDigit(
                if (createdId != null) permanentLink.copy(accountId = createdId) else permanentLink
            )
        }
        if (pendingIds.isNotEmpty()) deletePendingByIds(pendingIds)
        return createdId
    }

    /** إدخال دفعة SMS في معاملة واحدة — إما الكل أو لا شيء. */
    @Transaction
    suspend fun insertSmsBatch(expenses: List<Expense>) {
        if (expenses.isNotEmpty()) insertExpenses(expenses)
    }

    /** تحويل داخلي بين حسابين في معاملة واحدة (صرف من الأول + وارد للتاني). */
    @Transaction
    suspend fun insertTransfer(outExpense: Expense, inExpense: Expense) {
        insertExpense(outExpense)
        insertExpense(inExpense)
    }

    @Query("DELETE FROM merchant_rules WHERE id = :id")
    suspend fun deleteMerchantRuleById(id: Long)

    @Query("DELETE FROM linked_digits WHERE last4 = :last4")
    suspend fun deleteLinkedDigit(last4: String)

    // ---------- أهداف الادخار (v3.0.0) ----------
    @Query("SELECT * FROM savings_goals ORDER BY createdAt DESC, id DESC")
    fun savingsGoalsFlow(): Flow<List<SavingsGoal>>

    @Query("SELECT * FROM savings_goals ORDER BY createdAt DESC, id DESC")
    suspend fun allSavingsGoals(): List<SavingsGoal>

    @Insert
    suspend fun insertSavingsGoal(goal: SavingsGoal): Long

    @Insert
    suspend fun insertSavingsGoals(goals: List<SavingsGoal>)

    @Query("UPDATE savings_goals SET savedAmount = MAX(0, savedAmount + :delta) WHERE id = :id")
    suspend fun addGoalContribution(id: Long, delta: Long)

    @Delete
    suspend fun deleteSavingsGoal(goal: SavingsGoal)

    @Query("DELETE FROM savings_goals")
    suspend fun deleteAllSavingsGoals()

    // ---------- ليّا وعليّا — الديون والسلف (v3.0.0) ----------
    @Query("SELECT * FROM debts ORDER BY settled ASC, createdAt DESC, id DESC")
    fun debtsFlow(): Flow<List<DebtItem>>

    @Query("SELECT * FROM debts ORDER BY settled ASC, createdAt DESC, id DESC")
    suspend fun allDebts(): List<DebtItem>

    @Insert
    suspend fun insertDebt(debt: DebtItem): Long

    @Insert
    suspend fun insertDebts(debts: List<DebtItem>)

    @Query("UPDATE debts SET settled = :settled WHERE id = :id")
    suspend fun setDebtSettled(id: Long, settled: Boolean)

    @Delete
    suspend fun deleteDebt(debt: DebtItem)

    @Query("DELETE FROM debts")
    suspend fun deleteAllDebts()
}
