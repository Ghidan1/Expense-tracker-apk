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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields

enum class HomeTab { EXPENSES, INSTALLMENTS }

/** إجماليات حساب واحد — تُحسب مرة واحدة في الخلفية، مش في الـ Compose. */
data class AccountTotals(val out: Double, val inn: Double) {
    fun remaining(openingBalance: Double): Double = openingBalance + inn - out
}

data class DayBar(val date: LocalDate, val out: Double, val frac: Float)
data class CatSpend(val category: String, val amount: Double, val pct: Int)

/** كل أرقام "نظرة عامة" جاهزة — بتمريرة واحدة على الحركات في خيط خلفية. */
data class OverviewData(
    val monthOut: Double,
    val monthIn: Double,
    val count: Int,
    val avg: Double,
    val todayOut: Double,
    val weekOut: Double,
    val weekIn: Double,
    val weekStart: LocalDate,
    val weekEnd: LocalDate,
    val weekBars: List<DayBar>,
    val ranked: List<CatSpend>
)

sealed interface MovementRow {
    data class Header(val date: LocalDate, val out: Double, val inn: Double) : MovementRow
    data class Item(val expense: Expense) : MovementRow
}

data class FilteredMovements(val rows: List<MovementRow>, val totalOut: Double, val totalIn: Double)

/** حساب نظرة عامة كاملة من قايمة حركات — بتمريرة واحدة، وparse للتاريخ مرة واحدة بس. */
fun computeOverview(list: List<Expense>): OverviewData {
    val today = LocalDate.now()
    val monthPrefix = today.toString().substring(0, 7)
    var monthOut = 0.0
    var monthIn = 0.0
    var count = 0
    var todayOut = 0.0
    val weekFields = WeekFields.of(DayOfWeek.SATURDAY, 1)
    val weekStart = today.with(weekFields.dayOfWeek(), 1)
    val weekEnd = weekStart.plusDays(6)
    var weekOut = 0.0
    var weekIn = 0.0
    val dayOut = DoubleArray(7)
    val catMap = mutableMapOf<String, Double>()
    for (e in list) {
        val d = runCatching { LocalDate.parse(e.date) }.getOrNull() ?: continue
        if (e.date.startsWith(monthPrefix)) {
            count++
            if (e.direction == "out") {
                monthOut += e.amount
                catMap[e.category] = (catMap[e.category] ?: 0.0) + e.amount
            } else monthIn += e.amount
        }
        if (d == today && e.direction == "out") todayOut += e.amount
        if (!d.isBefore(weekStart) && !d.isAfter(weekEnd)) {
            if (e.direction == "out") weekOut += e.amount else weekIn += e.amount
        }
        val idx = 6 - ChronoUnit.DAYS.between(d, today).toInt()
        if (idx in 0..6 && e.direction == "out") dayOut[idx] += e.amount
    }
    val maxVal = dayOut.maxOrNull() ?: 0.0
    val bars = (0..6).map { i ->
        DayBar(today.minusDays((6 - i).toLong()), dayOut[i], if (maxVal > 0) (dayOut[i] / maxVal).toFloat() else 0f)
    }
    val ranked = catMap.entries.sortedByDescending { it.value }
        .map { CatSpend(it.key, it.value, if (monthOut > 0) (it.value / monthOut * 100).toInt() else 0) }
    return OverviewData(
        monthOut, monthIn, count,
        if (today.dayOfMonth > 0) monthOut / today.dayOfMonth else 0.0,
        todayOut, weekOut, weekIn, weekStart, weekEnd, bars, ranked
    )
}

/** فلترة + تجميع الحركات باليوم — بتتحسب في خيط خلفية، فالكتابة في البحث متعلّقش الواجهة. */
fun computeFilteredMovements(
    expenses: List<Expense>,
    query: String,
    dirFilter: String,
    period: String,
    catFilter: String,
    fromDate: LocalDate,
    toDate: LocalDate
): FilteredMovements {
    val today = LocalDate.now()
    val weekFields = WeekFields.of(DayOfWeek.SATURDAY, 1)
    val weekStart = today.with(weekFields.dayOfWeek(), 1)
    val weekEnd = weekStart.plusDays(6)
    val monthPrefix = today.toString().substring(0, 7)
    val filtered = ArrayList<Expense>(expenses.size)
    var totalOut = 0.0
    var totalIn = 0.0
    for (e in expenses) {
        if (query.isNotBlank() && !e.note.contains(query, ignoreCase = true) && !e.category.contains(query, ignoreCase = true)) continue
        if (dirFilter != "all" && e.direction != dirFilter) continue
        if (catFilter != "كل التصنيفات" && e.category != catFilter) continue
        val d = runCatching { LocalDate.parse(e.date) }.getOrNull() ?: continue
        val inPeriod = when (period) {
            "today" -> d == today
            "week" -> !d.isBefore(weekStart) && !d.isAfter(weekEnd)
            "month" -> e.date.startsWith(monthPrefix)
            "custom" -> !d.isBefore(fromDate) && !d.isAfter(toDate)
            else -> true
        }
        if (!inPeriod) continue
        filtered.add(e)
        if (e.direction == "out") totalOut += e.amount else totalIn += e.amount
    }
    // الحركات جاية من Room مرتبة تاريخ تنازلي — groupBy بيحافظ على الترتيب.
    val rows = ArrayList<MovementRow>(filtered.size + 8)
    var currentDate = ""
    var dayOut = 0.0
    var dayIn = 0.0
    var dayItems = ArrayList<Expense>()
    fun flush() {
        if (dayItems.isEmpty()) return
        val d = runCatching { LocalDate.parse(currentDate) }.getOrNull() ?: LocalDate.now()
        rows.add(MovementRow.Header(d, dayOut, dayIn))
        for (e in dayItems) rows.add(MovementRow.Item(e))
        dayItems = ArrayList()
        dayOut = 0.0
        dayIn = 0.0
    }
    for (e in filtered) {
        if (e.date != currentDate) {
            flush()
            currentDate = e.date
        }
        dayItems.add(e)
        if (e.direction == "out") dayOut += e.amount else dayIn += e.amount
    }
    flush()
    return FilteredMovements(rows, totalOut, totalIn)
}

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

    // حالة البحث والفلاتر — في الـ ViewModel عشان الفلترة تتحسب في خيط خلفية.
    var searchQuery = MutableStateFlow("")
    var dirFilter = MutableStateFlow("all") // all / out / in
    var periodFilter = MutableStateFlow("all") // all / today / week / month / custom
    var catFilter = MutableStateFlow("كل التصنيفات")
    var fromDate = MutableStateFlow(LocalDate.now().minusDays(30))
    var toDate = MutableStateFlow(LocalDate.now())

    /** إجماليات كل حساب — مصدر واحد لكل الكروت، بدل ما كل كارت يحسب لوحده. */
    val accountTotals: StateFlow<Map<Long, AccountTotals>> =
        repo.allExpensesFlow()
            .map { list ->
                val map = mutableMapOf<Long, AccountTotals>()
                for (e in list) {
                    val cur = map[e.accountId] ?: AccountTotals(0.0, 0.0)
                    map[e.accountId] = if (e.direction == "out") cur.copy(out = cur.out + e.amount)
                    else cur.copy(inn = cur.inn + e.amount)
                }
                map
            }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** نظرة عامة جاهزة للحساب المختار — بتتحسب في الخلفية عند كل تغيير. */
    val overview: StateFlow<OverviewData?> =
        combine(expenses, selectedAccountId) { list, _ -> computeOverview(list) }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** الحركات المفلترة ومجمّعة باليوم — جاهزة للعرض في LazyColumn بمفاتيح ثابتة. */
    val filteredMovements: StateFlow<FilteredMovements> =
        combine(expenses, searchQuery, dirFilter, periodFilter, catFilter, fromDate, toDate) { args ->
            @Suppress("UNCHECKED_CAST")
            val list = args[0] as List<Expense>
            computeFilteredMovements(
                list,
                args[1] as String, args[2] as String, args[3] as String, args[4] as String,
                args[5] as LocalDate, args[6] as LocalDate
            )
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FilteredMovements(emptyList(), 0.0, 0.0))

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
        viewModelScope.launch(Dispatchers.Default) {
            monthSummary.value = repo.monthSummary(selectedAccountId.value, month)
        }
    }

    fun refreshSuggestions() {
        viewModelScope.launch(Dispatchers.Default) {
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
