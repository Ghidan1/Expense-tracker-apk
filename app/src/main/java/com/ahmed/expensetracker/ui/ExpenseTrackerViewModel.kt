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
import com.ahmed.expensetracker.data.SmsPreviewRow
import com.ahmed.expensetracker.data.PendingTransaction
import com.ahmed.expensetracker.data.SmartSaveOutcome
import com.ahmed.expensetracker.data.SmsSaveResult
import com.ahmed.expensetracker.data.UnknownDecision
import com.ahmed.expensetracker.data.Subscription
import com.ahmed.expensetracker.data.StatementCycle
import com.ahmed.expensetracker.data.StatementPayment
import com.ahmed.expensetracker.data.StatementPeriod
import com.ahmed.expensetracker.data.SubscriptionSuggestion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields

/** Navigation tabs (v3.0.0). INSTALLMENTS is only shown for credit accounts. */
enum class HomeTab { OVERVIEW, MOVEMENTS, BUDGETS_SUBS, GOALS, INSTALLMENTS }

/** صافي رصيد كل الحسابات (الكل) — قروش. */
data class NetWorthSummary(
    val totalDebitWallet: Long,
    val totalCreditSpent: Long
) {
    val netBalance: Long get() = totalDebitWallet - totalCreditSpent
}

/** إجماليات حساب واحد (قروش) — من SQL مباشرة. */
data class AccountTotals(val out: Long, val inn: Long) {
    fun remaining(openingBalance: Long): Long = openingBalance + inn - out
}

data class DayBar(val date: LocalDate, val out: Long, val frac: Float)
data class CatSpend(val category: String, val amount: Long, val pct: Int)

/** كل أرقام "نظرة عامة" جاهزة — من استعلامات SQL مجمّعة، مش مسح في Kotlin. */
data class OverviewData(
    val monthOut: Long,
    val monthIn: Long,
    val count: Int,
    val avg: Long,
    val todayOut: Long,
    val weekOut: Long,
    val weekIn: Long,
    val weekStart: LocalDate,
    val weekEnd: LocalDate,
    val weekBars: List<DayBar>,
    val ranked: List<CatSpend>
)

/** توقّع الأقساط: ملتزم بيه الشهر الجاي والـ 3 شهور الجايين (قروش). */
data class InstallmentForecast(
    val nextMonthAmount: Long,
    val next3MonthsAmount: Long,
    val activeCount: Int,
    val nextItemName: String?,
    val nextDueDate: LocalDate?,
    val nextAmount: Long
)

/**
 * عدّادا كشف الكريديت: كشف صدر ومستني الدفع + دورة بتتراكم لكشف الشهر الجاي.
 * المبالغ صرف صافي (بره − جوه) في فترة كل كشف، قروش.
 */
data class CreditStatementUi(
    val issued: StatementPeriod,
    val issuedAmount: Long,
    val issuedPaid: Boolean,
    val accumulating: StatementPeriod,
    val accumulatingAmount: Long
)

sealed interface MovementRow {
    data class Header(val date: LocalDate, val out: Long, val inn: Long) : MovementRow
    data class Item(val expense: Expense) : MovementRow
}

data class FilteredMovements(val rows: List<MovementRow>, val totalOut: Long, val totalIn: Long)

/** فلترة + تجميع الحركات باليوم — في خيط خلفية، والبحث مهدّى بـ debounce. */
fun computeFilteredMovements(
    expenses: List<Expense>,
    query: String,
    dirFilter: String,
    period: String,
    catFilter: String,
    fromDate: LocalDate,
    toDate: LocalDate,
    today: LocalDate = LocalDate.now()
): FilteredMovements {
    val weekFields = WeekFields.of(DayOfWeek.SATURDAY, 1)
    val weekStart = today.with(weekFields.dayOfWeek(), 1)
    val weekEnd = weekStart.plusDays(6)
    val monthPrefix = today.toString().substring(0, 7)
    val filtered = ArrayList<Expense>(expenses.size)
    var totalOut = 0L
    var totalIn = 0L
    for (e in expenses) {
        if (query.isNotBlank() &&
            !e.note.contains(query, ignoreCase = true) &&
            !e.category.contains(query, ignoreCase = true) &&
            !com.ahmed.expensetracker.displayCategory(e.category).contains(query, ignoreCase = true) &&
            !com.ahmed.expensetracker.displayNote(e.note).contains(query, ignoreCase = true)
        ) continue
        when (dirFilter) {
            "transfer" -> if (e.category != com.ahmed.expensetracker.data.INTERNAL_TRANSFER_CATEGORY) continue
            "out", "in" -> if (e.direction != dirFilter) continue
        }
        if (catFilter.isNotEmpty() && e.category != catFilter) continue // "" = all categories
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
    // الحركات جاية من Room مرتبة تاريخ تنازلي — التجميع بيحافظ على الترتيب.
    val rows = ArrayList<MovementRow>(filtered.size + 8)
    var currentDate = ""
    var dayOut = 0L
    var dayIn = 0L
    var dayItems = ArrayList<Expense>()
    fun flush() {
        if (dayItems.isEmpty()) return
        val d = runCatching { LocalDate.parse(currentDate) }.getOrNull() ?: LocalDate.now()
        rows.add(MovementRow.Header(d, dayOut, dayIn))
        for (e in dayItems) rows.add(MovementRow.Item(e))
        dayItems = ArrayList()
        dayOut = 0L
        dayIn = 0L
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

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class ExpenseTrackerViewModel(private val repo: Repository) : ViewModel() {

    val accounts: StateFlow<List<Account>> =
        repo.accounts()
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedAccountId = MutableStateFlow(SeedData.CIB_ACCOUNT_ID)
    val selectedAccountId: StateFlow<Long> = _selectedAccountId

    private val _homeTab = MutableStateFlow(HomeTab.OVERVIEW)
    val homeTab: StateFlow<HomeTab> = _homeTab

    // تاريخ اليوم الحي — بيتحدّث مع onResume عشان لو التطبيق فضل مفتوح لتاني يوم/شهر.
    private val _today = MutableStateFlow(LocalDate.now())
    val today: StateFlow<LocalDate> = _today

    fun refreshToday() {
        val now = LocalDate.now()
        if (_today.value != now) _today.value = now
    }

    init {
        // لو الحساب المختار اتحذف أو الاستيراد بدّل الحسابات، ننقل الاختيار
        // لأول حساب موجود بدل ما الشاشة تفضل مربوطة بـ id مش موجود.
        viewModelScope.launch {
            accounts.collect { list ->
                if (list.isNotEmpty() && list.none { it.id == _selectedAccountId.value }) {
                    _selectedAccountId.value = list.first().id
                    _homeTab.value = HomeTab.OVERVIEW
                }
            }
        }
    }


    private val _importResult = MutableStateFlow<List<SmsImportResult>?>(null)
    val importResult: StateFlow<List<SmsImportResult>?> = _importResult

    private val _exportJson = MutableStateFlow<String?>(null)
    val exportJson: StateFlow<String?> = _exportJson

    private val _isDarkTheme = MutableStateFlow(false)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme

    // حالة البحث والفلاتر
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery
    private val _dirFilter = MutableStateFlow("all")
    val dirFilter: StateFlow<String> = _dirFilter
    private val _periodFilter = MutableStateFlow("all")
    val periodFilter: StateFlow<String> = _periodFilter
    private val _catFilter = MutableStateFlow("") // "" = all categories
    val catFilter: StateFlow<String> = _catFilter
    private val _fromDate = MutableStateFlow(LocalDate.now().minusDays(30))
    val fromDate: StateFlow<LocalDate> = _fromDate
    private val _toDate = MutableStateFlow(LocalDate.now())
    val toDate: StateFlow<LocalDate> = _toDate

    fun setHomeTab(tab: HomeTab) { _homeTab.value = tab }
    fun setDarkTheme(dark: Boolean) { _isDarkTheme.value = dark }
    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun setDirFilter(v: String) { _dirFilter.value = v }
    fun setPeriodFilter(v: String) { _periodFilter.value = v }
    fun setCatFilter(v: String) { _catFilter.value = v }
    fun setFromDate(d: LocalDate) { _fromDate.value = d }
    fun setToDate(d: LocalDate) { _toDate.value = d }
    fun clearExport() { _exportJson.value = null }
    fun clearImportResult() { _importResult.value = null }

    // كل بيانات الحساب المختار مشتقة بـ flatMapLatest — تبديل الحساب بيلغي الاشتراك القديم
    // فورًا، فمفيش سباق بيانات حساب قديم يظهر على حساب جديد.
    val expenses: StateFlow<List<Expense>> = _selectedAccountId
        .flatMapLatest { repo.expenses(it) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val budgets: StateFlow<List<Budget>> = _selectedAccountId
        .flatMapLatest { repo.budgets(it) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subscriptions: StateFlow<List<Subscription>> = _selectedAccountId
        .flatMapLatest { repo.subscriptions(it) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val installments: StateFlow<List<Installment>> = _selectedAccountId
        .flatMapLatest { repo.installments(it) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** أقساط كل حسابات الكريديت دايمًا (للتوقّع على الرئيسية) بغض النظر عن الحساب المختار. */
    val creditInstallments: StateFlow<List<Installment>> = repo.creditInstallments()
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val usedCategories: StateFlow<List<String>> = _selectedAccountId
        .flatMapLatest { repo.usedCategories(it) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** إنفاق الشهر الحالي لكل تصنيف (للميزانيات) — SQL GROUP BY. */
    val categorySpendThisMonth: StateFlow<Map<String, Long>> =
        combine(_selectedAccountId, _today) { id, today -> id to YearMonth.from(today).toString() }
            .distinctUntilChanged()
            .flatMapLatest { (id, ym) -> repo.categoryMonthFlow(id, ym) }
            .map { rows -> rows.associate { it.category to it.total } }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** إجماليات كل حساب — SUM/GROUP BY في SQL، مصدر واحد لكل الكروت. */
    val accountTotals: StateFlow<Map<Long, AccountTotals>> = repo.accountTotalsFlow()
        .map { rows -> rows.associate { it.accountId to AccountTotals(it.outTotal, it.inTotal) } }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** نظرة عامة من استعلامات SQL مجمّعة للحساب المختار. */
    val overview: StateFlow<OverviewData?> = combine(_selectedAccountId, _today) { id, today -> id to today }
        .flatMapLatest { (accountId, today) ->
            val weekFields = WeekFields.of(DayOfWeek.SATURDAY, 1)
            val weekStart = today.with(weekFields.dayOfWeek(), 1)
            val weekEnd = weekStart.plusDays(6)
            val monthPrefix = YearMonth.from(today).toString()
            combine(
                repo.monthTotalsFlow(accountId, monthPrefix),
                repo.rangeTotalsFlow(accountId, weekStart.toString(), weekEnd.toString()),
                repo.rangeTotalsFlow(accountId, today.toString(), today.toString()),
                repo.dailyOutFlow(accountId, today.minusDays(6).toString()),
                repo.categoryMonthFlow(accountId, monthPrefix)
            ) { month, week, todayTotals, daily, cats ->
                val byDate = daily.associate { it.date to it.outTotal }
                val dayValues = (0..6).map { i ->
                    val d = today.minusDays((6 - i).toLong())
                    d to (byDate[d.toString()] ?: 0L)
                }
                val maxVal = dayValues.maxOfOrNull { it.second } ?: 0L
                OverviewData(
                    monthOut = month.outTotal,
                    monthIn = month.inTotal,
                    count = month.count,
                    avg = if (today.dayOfMonth > 0) month.outTotal / today.dayOfMonth else 0L,
                    todayOut = todayTotals.outTotal,
                    weekOut = week.outTotal,
                    weekIn = week.inTotal,
                    weekStart = weekStart,
                    weekEnd = weekEnd,
                    weekBars = dayValues.map { (d, v) ->
                        DayBar(d, v, if (maxVal > 0) v.toFloat() / maxVal.toFloat() else 0f)
                    },
                    ranked = cats.map { row ->
                        CatSpend(
                            row.category, row.total,
                            if (month.outTotal > 0) (row.total * 100 / month.outTotal).toInt() else 0
                        )
                    }
                )
            }
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** ملخص الشهر الحالي — مشتق من SQL، بيتبدل مع الحساب من غير سباق. */
    val monthSummary: StateFlow<MonthSummary?> =
        combine(_selectedAccountId, _today) { id, today -> id to YearMonth.from(today).toString() }
            .distinctUntilChanged()
            .flatMapLatest { (accountId, monthPrefix) ->
                combine(
                    repo.monthTotalsFlow(accountId, monthPrefix),
                    repo.categoryMonthFlow(accountId, monthPrefix)
                ) { totals, cats ->
                    val top = cats.firstOrNull()
                    MonthSummary(
                        totalOut = totals.outTotal, totalIn = totals.inTotal,
                        net = totals.inTotal - totals.outTotal, count = totals.count,
                        topCategory = top?.category, topCategoryAmount = top?.total ?: 0L
                    )
                }
            }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** اقتراحات اشتراكات مشتقة بـ combine — من غير تحديث يدوي بعد كل تعديل. */
    val suggestions: StateFlow<List<SubscriptionSuggestion>> = _selectedAccountId.flatMapLatest { accountId ->
        combine(
            repo.subscriptionCandidates(accountId),
            repo.subscriptions(accountId)
        ) { candidates, tracked -> repo.subscriptionSuggestions(candidates, tracked) }
    }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** سدادات كشوفات الحساب المختار. */
    val statementPayments: StateFlow<List<StatementPayment>> = _selectedAccountId
        .flatMapLatest { repo.statementPayments(it) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * عدّادا الكشف للحساب المختار لو كريديت (null لغير الكريديت).
     * بيتحسب من حركات الحساب المحملة أصلًا + سدادات الكشوفات.
     */
    val creditStatement: StateFlow<CreditStatementUi?> = combine(
        accounts, _selectedAccountId, expenses, statementPayments, _today
    ) { accountList, selectedId, expenseList, payments, today ->
        val account = accountList.firstOrNull { it.id == selectedId }
        if (account == null || !account.isCredit) {
            null
        } else {
            val config = account.statementConfig
            val issued = StatementCycle.periodFor(
                StatementCycle.issuedMonth(today, config), config
            )
            val accumulating = StatementCycle.periodFor(
                StatementCycle.accumulatingMonth(today, config), config
            )
            fun amountIn(period: StatementPeriod): Long {
                var total = 0L
                for (e in expenseList) {
                    val d = runCatching { LocalDate.parse(e.date) }.getOrNull() ?: continue
                    if (d.isBefore(period.start) || d.isAfter(period.end)) continue
                    total += if (e.direction == "out") e.amount else -e.amount
                }
                return total.coerceAtLeast(0L)
            }
            CreditStatementUi(
                issued = issued,
                issuedAmount = amountIn(issued),
                issuedPaid = payments.any { it.statementMonth == issued.key },
                accumulating = accumulating,
                accumulatingAmount = amountIn(accumulating)
            )
        }
    }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** تأكيد دفع الكشف الصادر — بيصفر عدّاده بس، العمليات زي ما هي. */
    fun markStatementPaid(accountId: Long, statementMonth: String, amount: Long) {
        viewModelScope.launch { repo.markStatementPaid(accountId, statementMonth, amount) }
    }

    fun unmarkStatementPaid(accountId: Long, statementMonth: String) {
        viewModelScope.launch { repo.unmarkStatementPaid(accountId, statementMonth) }
    }

    /** توقّع الأقساط للشهر الجاي والـ 3 شهور الجايين. */
    val installmentForecast: StateFlow<InstallmentForecast?> =
        combine(creditInstallments, _today) { list, today -> computeForecast(list, today) }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private fun computeForecast(list: List<Installment>, today: LocalDate): InstallmentForecast? {
        val active = list.filter { !it.isDone }
        if (active.isEmpty()) return null
        val ymNow = YearMonth.from(today)
        val nextMonth = ymNow.plusMonths(1)
        val horizon3 = ymNow.plusMonths(3).atEndOfMonth()
        var nextMonthAmount = 0L
        var next3Amount = 0L
        var nextItem: String? = null
        var nextDue: LocalDate? = null
        var nextAmount = 0L
        for (inst in active) {
            val first = runCatching { LocalDate.parse(inst.firstInstallmentDate) }.getOrNull() ?: continue
            for (k in inst.monthsPaid until inst.totalMonths) {
                val due = first.plusMonths(k.toLong())
                if (YearMonth.from(due) == nextMonth) nextMonthAmount += inst.monthlyAmount
                if (!due.isBefore(today) && !due.isAfter(horizon3)) next3Amount += inst.monthlyAmount
                if (k == inst.monthsPaid && (nextDue == null || due.isBefore(nextDue))) {
                    nextDue = due; nextItem = inst.itemName; nextAmount = inst.monthlyAmount
                }
            }
        }
        return InstallmentForecast(
            nextMonthAmount = nextMonthAmount,
            next3MonthsAmount = next3Amount,
            activeCount = active.size,
            nextItemName = nextItem,
            nextDueDate = nextDue,
            nextAmount = nextAmount
        )
    }

    /** الحركات المفلترة ومجمّعة باليوم — بحث مهدّى 200ms. */
    val filteredMovements: StateFlow<FilteredMovements> =
        combine(
            expenses,
            _searchQuery.debounce(200).distinctUntilChanged(),
            _dirFilter, _periodFilter, _catFilter, _fromDate, _toDate, _today
        ) { args ->
            @Suppress("UNCHECKED_CAST")
            val list = args[0] as List<Expense>
            computeFilteredMovements(
                list,
                args[1] as String, args[2] as String, args[3] as String, args[4] as String,
                args[5] as LocalDate, args[6] as LocalDate, args[7] as LocalDate
            )
        }
            .flowOn(Dispatchers.Default)
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FilteredMovements(emptyList(), 0L, 0L))

    /** Clears search + all movement filters (on account switch). */
    fun clearFilters() {
        _searchQuery.value = ""
        _dirFilter.value = "all"
        _periodFilter.value = "all"
        _catFilter.value = ""
        _fromDate.value = LocalDate.now().minusDays(30)
        _toDate.value = LocalDate.now()
    }

    fun selectAccount(id: Long) {
        _selectedAccountId.value = id
        // تبديل الحساب بيرجع دايمًا لتبويب نظرة عامة ويمسح البحث والفلاتر
        _homeTab.value = HomeTab.OVERVIEW
        clearFilters()
    }

    /** تبديل الحساب عند سحب Flash Card من غير تغيير التبويب الحالي. */
    fun selectAccountKeepingTab(id: Long) {
        if (_selectedAccountId.value == id) return
        _selectedAccountId.value = id
        clearFilters()
    }

    // ---------- إدارة الحسابات ----------

    fun addAccount(
        name: String, bank: String, kind: String,
        last4: String, linkedCardLast4: String?, openingBalance: Long,
        shortName: String = "",
        onDone: (Account) -> Unit
    ) {
        viewModelScope.launch {
            val account = repo.addAccount(name, bank, kind, last4, linkedCardLast4, openingBalance, shortName)
            selectAccount(account.id)
            onDone(account)
        }
    }

    fun editAccount(account: Account, onDone: () -> Unit) {
        viewModelScope.launch {
            repo.updateAccount(
                if (account.isCredit) account.copy(openingBalance = 0L) else account
            )
            // لو النوع اتغيّر من كريديت لخصم وإحنا على تبويب الأقساط، ارجع للمصاريف
            if (_selectedAccountId.value == account.id && !account.isCredit &&
                _homeTab.value == HomeTab.INSTALLMENTS
            ) {
                _homeTab.value = HomeTab.OVERVIEW
            }
            onDone()
        }
    }

    /** حذف حساب بكل بياناته؛ onDone(false) لو ده آخر حساب ومينفعش يتحذف. */
    fun deleteAccount(account: Account, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val wasSelected = _selectedAccountId.value == account.id
            val ok = repo.deleteAccount(account.id)
            if (ok && wasSelected) {
                // الاختيار بينتقل لأول حساب فاضل (مراقب الحسابات بيأكد ده كمان)
                accounts.value.firstOrNull { it.id != account.id }?.let { selectAccount(it.id) }
            }
            onDone(ok)
        }
    }

    suspend fun compareMonths(a: YearMonth, b: YearMonth): Triple<MonthSummary, MonthSummary, Map<String, Pair<Long, Long>>> =
        withContext(Dispatchers.Default) {
            val accountId = _selectedAccountId.value
            val summaryA = repo.monthSummary(accountId, a)
            val summaryB = repo.monthSummary(accountId, b)
            val catsA = repo.categoryMonth(accountId, a).associate { it.category to it.total }
            val catsB = repo.categoryMonth(accountId, b).associate { it.category to it.total }
            val table = (catsA.keys + catsB.keys).associateWith { c ->
                (catsA[c] ?: 0L) to (catsB[c] ?: 0L)
            }
            Triple(summaryA, summaryB, table)
        }

    fun nextInstallmentDate(i: Installment): String = repo.nextInstallmentDate(i)

    fun addExpense(e: Expense) {
        viewModelScope.launch {
            repo.addExpense(e)
            if (e.note.isNotBlank()) repo.learnCategory(e.note, e.category)
        }
    }

    fun updateExpense(e: Expense, previousCategory: String? = null) {
        viewModelScope.launch {
            repo.updateExpense(e)
            // تصحيح تصنيف = قاعدة متعلَّمة للتاجر ده بعد كده
            if (e.note.isNotBlank() && previousCategory != null && previousCategory != e.category) {
                repo.learnCategory(e.note, e.category)
            }
        }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch { repo.deleteExpense(expense) }
    }

    /** تراجع عن حذف — بيرجع نفس الصف بنفس الـ id. */
    fun restoreExpense(expense: Expense) {
        viewModelScope.launch { repo.restoreExpense(expense) }
    }

    fun updateOpeningBalance(account: Account, balance: Long) {
        viewModelScope.launch { repo.updateAccount(account.copy(openingBalance = balance)) }
    }

    fun saveBudget(category: String, limit: Long) {
        viewModelScope.launch {
            repo.upsertBudget(Budget(accountId = _selectedAccountId.value, category = category, monthlyLimit = limit))
        }
    }

    fun deleteBudget(b: Budget) {
        viewModelScope.launch { repo.deleteBudget(b) }
    }

    fun addSubscription(s: Subscription) {
        viewModelScope.launch { repo.addSubscription(s) }
    }

    fun updateSubscription(s: Subscription) {
        viewModelScope.launch { repo.updateSubscription(s) }
    }

    fun deleteSubscription(s: Subscription) {
        viewModelScope.launch { repo.deleteSubscription(s) }
    }

    fun addInstallment(i: Installment) {
        viewModelScope.launch { repo.addInstallment(i) }
    }

    fun updateInstallment(i: Installment) {
        viewModelScope.launch { repo.updateInstallment(i) }
    }

    fun markInstallmentPaid(installment: Installment) {
        if (installment.isDone) return
        viewModelScope.launch { repo.markInstallmentPaid(installment.id) }
    }

    fun deleteInstallment(installment: Installment) {
        viewModelScope.launch { repo.deleteInstallment(installment) }
    }

    private val _smsPreview = MutableStateFlow<List<SmsPreviewRow>?>(null)
    val smsPreview: StateFlow<List<SmsPreviewRow>?> = _smsPreview

    fun clearSmsPreview() { _smsPreview.value = null }

    fun previewSms(text: String) {
        viewModelScope.launch(Dispatchers.Default) {
            _smsPreview.value = repo.previewSms(text)
        }
    }

    fun saveSmsPreview(expenses: List<Expense>, onDone: (SmsSaveResult) -> Unit) {
        viewModelScope.launch(Dispatchers.Default) {
            val result = repo.saveSmsPreview(expenses)
            withContext(Dispatchers.Main) { onDone(result) }
        }
    }

    /** الحفظ الذكي مع قرارات الأرقام المش معروفة (إنشاء/ربط/لاحقًا) في معاملة واحدة. */
    fun saveSmartPreview(
        rows: List<SmsPreviewRow>,
        chosenAccount: Map<Int, Long?>,
        included: Set<Int>,
        decisions: Map<String, UnknownDecision>,
        onDone: (SmartSaveOutcome) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.Default) {
            val outcome = repo.saveSmartPreview(rows, chosenAccount, included, decisions)
            withContext(Dispatchers.Main) { onDone(outcome) }
        }
    }

    /** وارد "محتاج تصنيف" — عمليات برقم مش معروف اختار المستخدم يراجعها لاحقًا. */
    val pendingTransactions: StateFlow<List<PendingTransaction>> = repo.pendingTransactions()
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingCount: StateFlow<Int> = repo.pendingCount()
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun assignPendingGroup(
        items: List<PendingTransaction>,
        decision: UnknownDecision,
        onDone: () -> Unit
    ) {
        viewModelScope.launch(Dispatchers.Default) {
            repo.assignPendingGroup(items, decision)
            withContext(Dispatchers.Main) { onDone() }
        }
    }

    fun deletePending(items: List<PendingTransaction>) {
        viewModelScope.launch(Dispatchers.Default) { repo.deletePending(items) }
    }

    fun importSms(text: String) {
        viewModelScope.launch(Dispatchers.Default) {
            _importResult.value = repo.importSmsBatch(text, _selectedAccountId.value)
        }
    }

    fun prepareExport() {
        viewModelScope.launch(Dispatchers.Default) { _exportJson.value = repo.exportJson() }
    }

    fun importJsonText(json: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch(Dispatchers.Default) {
            val ok = repo.importJson(json)
            withContext(Dispatchers.Main) { onDone(ok) }
        }
    }

    val merchantRules: StateFlow<List<com.ahmed.expensetracker.data.MerchantRule>> = repo.merchantRules()
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val linkedDigits: StateFlow<List<com.ahmed.expensetracker.data.LinkedDigit>> = repo.linkedDigits()
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun transferBetweenAccounts(
        from: Account,
        to: Account,
        amount: Long,
        date: String = today(),
        note: String = "",
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.transferBetweenAccounts(from, to, amount, date, note)
            onDone()
        }
    }

    fun deleteMerchantRule(id: Long) {
        viewModelScope.launch { repo.deleteMerchantRule(id) }
    }

    fun deleteLinkedDigit(last4: String) {
        viewModelScope.launch { repo.deleteLinkedDigit(last4) }
    }

    fun exportCsv(accountId: Long? = null, onDone: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.Default) {
            val csv = repo.exportCsv(accountId)
            withContext(Dispatchers.Main) { onDone(csv) }
        }
    }

    // ---------- وضع "الكل" (صافي الرصيد) + أهداف الادخار + ليّا وعليّا (v3.0.0) ----------
    private val _showAllAccounts = MutableStateFlow(false)
    val showAllAccounts: StateFlow<Boolean> = _showAllAccounts

    fun setShowAllAccounts(showAll: Boolean) {
        _showAllAccounts.value = showAll
        if (showAll && _homeTab.value == HomeTab.INSTALLMENTS) {
            _homeTab.value = HomeTab.OVERVIEW
        }
    }

    /** يفتح شاشة الحركات مفلترة بتصنيف معين (عند الضغط على شريحة في الـ Donut Chart). */
    fun openCategoryMovements(category: String) {
        clearFilters()
        _catFilter.value = category
        _showAllAccounts.value = false
        _homeTab.value = HomeTab.MOVEMENTS
    }

    val netWorthSummary: StateFlow<NetWorthSummary> = combine(accounts, accountTotals) { accs, tots ->
        var debitWallet = 0L
        var creditSpent = 0L
        for (a in accs) {
            val t = tots[a.id] ?: AccountTotals(0L, 0L)
            if (a.isCredit) {
                creditSpent += t.out
            } else {
                debitWallet += t.remaining(a.openingBalance)
            }
        }
        NetWorthSummary(totalDebitWallet = debitWallet, totalCreditSpent = creditSpent)
    }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NetWorthSummary(0L, 0L))

    val savingsGoals: StateFlow<List<com.ahmed.expensetracker.data.SavingsGoal>> = repo.savingsGoals()
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val debts: StateFlow<List<com.ahmed.expensetracker.data.DebtItem>> = repo.debts()
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addSavingsGoal(name: String, targetAmount: Long, savedInitial: Long, icon: String = "🎯") {
        if (name.isBlank() || targetAmount <= 0L) return
        viewModelScope.launch {
            repo.addSavingsGoal(
                com.ahmed.expensetracker.data.SavingsGoal(
                    name = name.trim(),
                    targetAmount = targetAmount,
                    savedAmount = savedInitial.coerceAtLeast(0L),
                    icon = icon,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun contributeToGoal(goalId: Long, delta: Long) {
        if (delta == 0L) return
        viewModelScope.launch { repo.addGoalContribution(goalId, delta) }
    }

    fun deleteSavingsGoal(goal: com.ahmed.expensetracker.data.SavingsGoal) {
        viewModelScope.launch { repo.deleteSavingsGoal(goal) }
    }

    fun addDebt(personName: String, amount: Long, kind: String, note: String = "") {
        if (personName.isBlank() || amount <= 0L) return
        viewModelScope.launch {
            repo.addDebt(
                com.ahmed.expensetracker.data.DebtItem(
                    personName = personName.trim(),
                    amount = amount,
                    kind = if (kind == "borrowed") "borrowed" else "lent",
                    note = note.trim(),
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun settleDebt(debt: com.ahmed.expensetracker.data.DebtItem, recordAccount: Account? = null) {
        viewModelScope.launch {
            repo.setDebtSettled(debt.id, true)
            if (recordAccount != null) {
                repo.addExpense(
                    Expense(
                        accountId = recordAccount.id,
                        amount = debt.amount,
                        direction = if (debt.isLent) "in" else "out",
                        category = if (debt.isLent) "تحويل وارد" else "أخرى",
                        note = if (debt.isLent) "استرداد سلفة من ${debt.personName}"
                        else "سداد دين لـ ${debt.personName}",
                        date = today()
                    )
                )
            }
        }
    }

    fun deleteDebt(debt: com.ahmed.expensetracker.data.DebtItem) {
        viewModelScope.launch { repo.deleteDebt(debt) }
    }

    companion object {
        fun today(): String = LocalDate.now().toString()
    }
}
