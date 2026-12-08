package com.ahmed.expensetracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmed.expensetracker.data.Account
import com.ahmed.expensetracker.data.Budget
import com.ahmed.expensetracker.data.Expense
import com.ahmed.expensetracker.data.Installment
import com.ahmed.expensetracker.data.MonthSummary
import com.ahmed.expensetracker.data.Repository
import com.ahmed.expensetracker.data.SeedData
import com.ahmed.expensetracker.data.SmsImportResult
import com.ahmed.expensetracker.data.Subscription
import com.ahmed.expensetracker.data.SubscriptionSuggestion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

enum class HomeTab { EXPENSES, INSTALLMENTS }

class ExpenseTrackerViewModel(private val repo: Repository) : ViewModel() {

    val accounts: StateFlow<List<Account>> =
        repo.accounts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    var selectedAccountId = MutableStateFlow(SeedData.CIB_ACCOUNT_ID)
    var homeTab = MutableStateFlow(HomeTab.EXPENSES)
    var expenses = MutableStateFlow<List<Expense>>(emptyList())
    var budgets = MutableStateFlow<List<Budget>>(emptyList())
    var subscriptions = MutableStateFlow<List<Subscription>>(emptyList())
    var installments = MutableStateFlow<List<Installment>>(emptyList())
    var monthSummary = MutableStateFlow<MonthSummary?>(null)
    var importResult = MutableStateFlow<List<SmsImportResult>?>(null)
    var message = MutableStateFlow<String?>(null)
    var suggestions = MutableStateFlow<List<SubscriptionSuggestion>>(emptyList())
    var exportJson = MutableStateFlow<String?>(null)
    var isDarkTheme = MutableStateFlow(false)

    private var jobs = mutableListOf<kotlinx.coroutines.Job>()

    fun selectAccount(id: Long) {
        selectedAccountId.value = id
        // الأقساط تظهر فقط مع كريديت 7900؛ التبديل لأي حساب آخر يرجّع لعرض المصاريف
        if (id != SeedData.CREDIT_CARD_ID) homeTab.value = HomeTab.EXPENSES
        jobs.forEach { it.cancel() }
        jobs = mutableListOf(
            viewModelScope.launch { repo.expenses(id).collect { expenses.value = it } },
            viewModelScope.launch { repo.budgets(id).collect { budgets.value = it } },
            viewModelScope.launch { repo.subscriptions(id).collect { subscriptions.value = it } },
            viewModelScope.launch { repo.installments(id).collect { installments.value = it } }
        )
        refreshMonthSummary()
        refreshSuggestions()
    }

    fun refreshMonthSummary(month: YearMonth = YearMonth.now()) {
        viewModelScope.launch {
            monthSummary.value = repo.monthSummary(selectedAccountId.value, month)
        }
    }

    fun refreshSuggestions() {
        viewModelScope.launch {
            suggestions.value = repo.detectSubscriptions(selectedAccountId.value)
        }
    }

    suspend fun compareMonths(a: YearMonth, b: YearMonth): Pair<MonthSummary, MonthSummary> =
        repo.compareMonths(selectedAccountId.value, a, b)

    fun nextInstallmentDate(i: Installment): String = repo.nextInstallmentDate(i)

    fun addExpense(e: Expense) {
        viewModelScope.launch { repo.addExpense(e); refreshMonthSummary(); refreshSuggestions() }
    }

    fun updateExpense(e: Expense) {
        viewModelScope.launch { repo.updateExpense(e); refreshMonthSummary(); refreshSuggestions() }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch { repo.deleteExpense(expense); refreshMonthSummary(); refreshSuggestions() }
    }

    fun updateOpeningBalance(account: Account, balance: Double) {
        viewModelScope.launch { repo.updateAccount(account.copy(openingBalance = balance)) }
    }

    fun saveBudget(category: String, limit: Double) {
        viewModelScope.launch { repo.upsertBudget(Budget(accountId = selectedAccountId.value, category = category, monthlyLimit = limit)) }
    }

    fun deleteBudget(b: Budget) {
        viewModelScope.launch { repo.deleteBudget(b) }
    }

    fun addSubscription(s: Subscription) {
        viewModelScope.launch { repo.addSubscription(s); refreshSuggestions() }
    }

    fun updateSubscription(s: Subscription) {
        viewModelScope.launch { repo.updateSubscription(s) }
    }

    fun deleteSubscription(s: Subscription) {
        viewModelScope.launch { repo.deleteSubscription(s); refreshSuggestions() }
    }

    fun addInstallment(i: Installment) {
        viewModelScope.launch { repo.addInstallment(i) }
    }

    fun updateInstallment(i: Installment) {
        viewModelScope.launch { repo.updateInstallment(i) }
    }

    fun markInstallmentPaid(installment: Installment) {
        if (installment.isDone) return
        viewModelScope.launch { repo.updateInstallment(installment.copy(monthsPaid = installment.monthsPaid + 1)) }
    }

    fun deleteInstallment(installment: Installment) {
        viewModelScope.launch { repo.deleteInstallment(installment) }
    }

    fun importSms(text: String) {
        viewModelScope.launch {
            val results = repo.importSmsBatch(text, selectedAccountId.value)
            importResult.value = results
            refreshMonthSummary(); refreshSuggestions()
        }
    }

    fun prepareExport() {
        viewModelScope.launch { exportJson.value = repo.exportJson() }
    }

    fun importJsonText(json: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = repo.importJson(json)
            if (ok) { refreshMonthSummary(); refreshSuggestions() }
            onDone(ok)
        }
    }

    init {
        selectAccount(SeedData.CIB_ACCOUNT_ID)
    }

    companion object {
        fun today(): String = LocalDate.now().toString()
    }
}
