package com.ahmed.expensetracker.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

sealed interface SmsImportResult {
    data class Added(val expense: Expense) : SmsImportResult
    data class Duplicate(val merchant: String, val amount: Long, val date: String) : SmsImportResult
    data class Unparsed(val line: String) : SmsImportResult
    data class UnknownCard(val last4: String) : SmsImportResult
}

data class ParsedSms(
    val last4: String,
    val amount: Long, // قروش
    val merchant: String,
    val date: String, // yyyy-MM-dd
    val time: String,
    val direction: String, // "out" / "in"
    val reference: String
)

data class SubscriptionSuggestion(val name: String, val amount: Long, val months: List<String>)

/**
 * توحيد اسم التاجر لمفتاح ثابت: شيل بادئات البنك والرموز، وحّد المسافات والحالة،
 * ووحّد الصيغ المعروفة (AMAZON / أمازون / Amazon.eg -> amazon).
 */
fun canonicalMerchantKey(raw: String): String {
    var m = raw.trim().lowercase()
    // بادئات بنكية شائعة في رسايل SMS
    val prefixes = listOf(
        "paymob-", "paymob ", "fawry-", "pos ", "purchase at ", "payment to ",
        "شراء من ", "خصم عند ", "عند التاجر ", "التاجر "
    )
    for (p in prefixes) if (m.startsWith(p)) m = m.removePrefix(p).trim()
    m = m.replace(Regex("[^\\p{L}\\p{N} ]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    val aliases = mapOf(
        "amazon eg" to "amazon", "amazon com" to "amazon", "أمازون" to "amazon",
        "noon com" to "noon", "نون" to "noon",
        "uber eg" to "uber", "أوبر" to "uber",
        "netflix com" to "netflix", "نتفليكس" to "netflix",
        "google play" to "google", "جوجل" to "google",
        "vodafone eg" to "vodafone", "فودافون" to "vodafone",
        "orange eg" to "orange", "أورانج" to "orange",
        "etisalat eg" to "etisalat", "اتصالات" to "etisalat"
    )
    return aliases[m] ?: m
}

object SmsParser {
    private val dateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    private val arabicMonths = mapOf(
        "يناير" to 1, "فبراير" to 2, "مارس" to 3, "أبريل" to 4, "ابريل" to 4,
        "مايو" to 5, "يونيو" to 6, "يوليو" to 7, "أغسطس" to 8, "اغسطس" to 8,
        "سبتمبر" to 9, "أكتوبر" to 10, "اكتوبر" to 10, "نوفمبر" to 11,
        "ديسمبر" to 12, "جانفي" to 1
    )

    // كل الأنماط مترجمة مرة واحدة — مش مع كل رسالة.
    private val inwardRegex = Regex("IPN\\s*Inward|Inward|تحويل وارد|تم استلام|وصل.*تحويل|credited|received|استلمت", RegexOption.IGNORE_CASE)
    private val outwardRegex = Regex("IPN\\s*Outward|Outward|تم خصم|تم سحب|charged|withdraw|debit|خصم", RegexOption.IGNORE_CASE)
    private val cardRegex = Regex("""(?:ending with#?|ending|رقم|المنتهي(?:ة)? بـ|بطاقة[^0-9]{0,20}?|card[^0-9]{0,10}?)\s*\*?(\d{4})""")
    private val amountBeforeRegex = Regex("""(?:EGP|LE|ج\.?م\.?|جنيه|مبلغ)\s*([\d,]+(?:\.\d{1,2})?)""")
    private val amountAfterRegex = Regex("""([\d,]+(?:\.\d{1,2})?)\s*(?:EGP|LE|ج\.?م\.?|جنيه)""")
    private val timeRegex = Regex("""(?:at|الساعة)\s*(\d{1,2}:\d{2})""")
    private val refRegex = Regex("""(?:Ref(?:erence)?(?: No\.?|#|:)?|المرجع|رقم العملية|Ref:)\s*([A-Za-z0-9\-]{4,})""", RegexOption.IGNORE_CASE)
    private val merchantAtRegex = Regex("""\bat\s+(.+?)\s+on\b""", RegexOption.IGNORE_CASE)
    private val merchantIndRegex = Regex("""عند\s+(.+?)\s+(?:يوم|بتاريخ|في)""")
    private val merchantLadaRegex = Regex("""لدى\s+(.+?)\s+(?:يوم|بتاريخ|في|$)""")
    private val merchantTransferRegex = Regex("""من\s+(?:حسابك\s+)?(?:إلى|الى)\s+(.+?)\s+(?:يوم|بتاريخ|$)""")
    private val merchantToFromRegex = Regex("""(?:to|from)\s+([A-Z][A-Za-z0-9 &\-\.]{2,40})""", RegexOption.IGNORE_CASE)
    private val merchantIpnRegex = Regex("""(?:IPN (?:Inward|Outward)[^\n]{0,80}?)([A-Z][A-Z0-9 \-]{3,30})""")
    private val merchantTailRegex = Regex("""\s+on\s+|\s+يوم\s+|\s+بتاريخ\s+""")
    private val slashDateRegex = Regex("""(\d{1,2})/(\d{1,2})/(\d{2,4})""")
    private val dashDateRegex = Regex("""(\d{1,2})-(\d{1,2})-(\d{2,4})""")
    private val isoDateRegex = Regex("""(\d{4})-(\d{2})-(\d{2})""")
    private val arabicMonthRegexes: List<Pair<Int, Regex>> =
        arabicMonths.map { (name, mo) -> mo to Regex("""(\d{1,2})\s+$name\s+(\d{4})""") }
    private val blankLineRegex = Regex("""\n\s*\n""")

    fun directionOf(text: String): String = when {
        inwardRegex.containsMatchIn(text) -> "in"
        outwardRegex.containsMatchIn(text) -> "out"
        else -> "out"
    }

    fun parse(text: String): ParsedSms? {
        val t = text.trim()
        // رقم البطاقة / الحساب: ending with#7900 / رقم 9014 / المنتهية بـ 0495 / ending 7900 / *7900 / card 7900
        val cardMatch = cardRegex.find(t) ?: return null // لا نخمّن رقمًا عشوائيًا
        val last4 = cardMatch.groupValues[1]

        // المبلغ: EGP 120.00 / 45.00 EGP / 500 جنيه / مبلغ 500.00 جنيه / LE 120
        val amountText = (amountBeforeRegex.find(t) ?: amountAfterRegex.find(t))
            ?.groupValues?.get(1) ?: return null
        val amount = parseMoneyToPiasters(amountText) ?: return null
        if (amount <= 0) return null

        val merchant = extractMerchant(t)
        val date = extractDate(t)
        val time = timeRegex.find(t)?.groupValues?.get(1) ?: ""
        val ref = refRegex.find(t)?.groupValues?.get(1)?.trim() ?: ""
        return ParsedSms(last4, amount, merchant, date, time, directionOf(t), ref)
    }

    private fun extractMerchant(t: String): String {
        merchantAtRegex.find(t)?.let { return cleanMerchant(it.groupValues[1]) }
        merchantIndRegex.find(t)?.let { return cleanMerchant(it.groupValues[1]) }
        merchantLadaRegex.find(t)?.let { return cleanMerchant(it.groupValues[1]) }
        merchantTransferRegex.find(t)?.let { return cleanMerchant(it.groupValues[1]) }
        merchantToFromRegex.find(t)?.let { return cleanMerchant(it.groupValues[1]) }
        // NBE: "تم خصم ... عند التاجر X" أو اسم بعد المبلغ مباشرة
        merchantIpnRegex.find(t)?.let { return cleanMerchant(it.groupValues[1]) }
        return "غير معروف"
    }

    private fun cleanMerchant(s: String): String {
        var m = s.trim().trimEnd('.', ',', ';').trim()
        // قص أي ذيل فيه تاريخ/وقت/مبلغ
        m = m.split(merchantTailRegex).first().trim()
        return if (m.length > 40) m.substring(0, 40).trim() else m.ifBlank { "غير معروف" }
    }

    private fun extractDate(t: String): String {
        slashDateRegex.find(t)?.let {
            val (d, m, yRaw) = it.destructured
            val y = if (yRaw.length == 2) "20$yRaw" else yRaw
            return runCatching { LocalDate.of(y.toInt(), m.toInt(), d.toInt()).format(dateFmt) }.getOrNull()
                ?: LocalDate.now().format(dateFmt)
        }
        dashDateRegex.find(t)?.let {
            val (d, m, yRaw) = it.destructured
            val y = if (yRaw.length == 2) "20$yRaw" else yRaw
            return runCatching { LocalDate.of(y.toInt(), m.toInt(), d.toInt()).format(dateFmt) }.getOrNull()
                ?: LocalDate.now().format(dateFmt)
        }
        for ((mo, regex) in arabicMonthRegexes) {
            regex.find(t)?.let {
                val (d, y) = it.destructured
                return runCatching { LocalDate.of(y.toInt(), mo, d.toInt()).format(dateFmt) }.getOrNull()
                    ?: LocalDate.now().format(dateFmt)
            }
        }
        isoDateRegex.find(t)?.let {
            return runCatching { LocalDate.parse(it.value).format(dateFmt) }.getOrNull()
                ?: LocalDate.now().format(dateFmt)
        }
        return LocalDate.now().format(dateFmt)
    }

    /** توجيه: 7900→كريديت، 5037 أو 9014→CIB، 0495→NBE. */
    fun resolveAccountId(parsed: ParsedSms, accounts: List<Account>): Long? {
        accounts.firstOrNull { it.linkedCardLast4 == parsed.last4 }?.let { return it.id }
        return accounts.firstOrNull { it.last4 == parsed.last4 }?.id
    }

    /** قسّم النص الملصوق إلى رسائل: سطر فارغ يفصل رسالتين، وإلا كل سطر رسالة. */
    fun splitMessages(text: String): List<String> {
        val blocks = text.split(blankLineRegex).map { it.trim() }.filter { it.isNotBlank() }
        if (blocks.size > 1) return blocks
        return text.lines().map { it.trim() }.filter { it.isNotBlank() }
    }
}

class Repository(private val dao: ExpenseDao) {
    fun accounts() = dao.accounts()
    fun accountTotalsFlow() = dao.accountTotalsFlow()
    fun expenses(accountId: Long) = dao.expensesForAccount(accountId)
    fun budgets(accountId: Long) = dao.budgetsForAccount(accountId)
    fun subscriptions(accountId: Long) = dao.subscriptionsForAccount(accountId)
    fun installments(accountId: Long) = dao.installmentsForAccount(accountId)
    fun merchantRules() = dao.merchantRulesFlow()
    fun usedCategories(accountId: Long) = dao.usedCategoriesFlow(accountId)
    fun monthTotalsFlow(accountId: Long, monthPrefix: String) = dao.monthTotalsFlow(accountId, monthPrefix)
    fun rangeTotalsFlow(accountId: Long, from: String, to: String) = dao.rangeTotalsFlow(accountId, from, to)
    fun dailyOutFlow(accountId: Long, from: String) = dao.dailyOutFlow(accountId, from)
    fun categoryMonthFlow(accountId: Long, monthPrefix: String) = dao.categoryMonthFlow(accountId, monthPrefix)
    fun subscriptionCandidates(accountId: Long) = dao.subscriptionCandidatesFlow(accountId)

    suspend fun addExpense(expense: Expense) = dao.insertExpense(expense)
    suspend fun updateExpense(expense: Expense) = dao.updateExpense(expense)
    suspend fun deleteExpense(expense: Expense) = dao.deleteExpense(expense)
    /** استرجاع حركة محذوفة بنفس الـ id بالضبط (Undo). */
    suspend fun restoreExpense(expense: Expense) = dao.insertExpense(expense)
    suspend fun updateAccount(a: Account) = dao.updateAccount(a)
    suspend fun upsertBudget(budget: Budget) = dao.upsertBudget(budget)
    suspend fun deleteBudget(budget: Budget) = dao.deleteBudget(budget)
    suspend fun addSubscription(s: Subscription) = dao.insertSubscription(s)
    suspend fun updateSubscription(s: Subscription) = dao.updateSubscription(s)
    suspend fun deleteSubscription(s: Subscription) = dao.deleteSubscription(s)
    suspend fun addInstallment(i: Installment) = dao.insertInstallment(i)
    suspend fun updateInstallment(i: Installment) = dao.updateInstallment(i)
    suspend fun deleteInstallment(i: Installment) = dao.deleteInstallment(i)

    /** دفع قسط: زيادة ذرّية في SQL مع حارس totalMonths — الدوس مرتين مبيعدّيش الحد. */
    suspend fun markInstallmentPaid(id: Long): Boolean = dao.incrementInstallmentPaid(id) > 0

    /** حفظ تصحيح تصنيف: التاجر ده دايمًا في التصنيف ده بعد كده. */
    suspend fun learnCategory(merchant: String, category: String) {
        val key = canonicalMerchantKey(merchant)
        if (key.isBlank() || category.isBlank()) return
        dao.upsertMerchantRule(
            MerchantRule(merchantKey = key, category = category, updatedAt = System.currentTimeMillis())
        )
    }

    /**
     * استيراد دفعة SMS: تحليل وفحص تكرار في خيط خلفية، والإدخال كله في معاملة واحدة.
     * فحص التكرار: بالمرجع لو موجود، ولو المرجع مش موجود في قاعدة البيانات
     * نكمل لفحص المبلغ+التاريخ+التاجر (مش بنتخطاه).
     */
    suspend fun importSmsBatch(text: String, fallbackAccountId: Long): List<SmsImportResult> =
        withContext(Dispatchers.Default) {
            val accounts = dao.accountsList()
            val learned = dao.allMerchantRules().associate { it.merchantKey to it.category }
            val results = mutableListOf<SmsImportResult>()
            val toInsert = mutableListOf<Expense>()
            // مفاتيح داخل الدفعة نفسها عشان رسالة مكررة في نفس اللصقة متدخلش مرتين
            val batchRefs = mutableSetOf<String>()
            val batchKeys = mutableSetOf<String>()
            for (raw in SmsParser.splitMessages(text)) {
                val parsed = SmsParser.parse(raw)
                if (parsed == null) { results += SmsImportResult.Unparsed(raw.take(120)); continue }
                val accountId = SmsParser.resolveAccountId(parsed, accounts)
                if (accountId == null) { results += SmsImportResult.UnknownCard(parsed.last4); continue }
                val refKey = "$accountId|${parsed.reference}"
                val dupKey = "$accountId|${parsed.amount}|${parsed.date}|${parsed.merchant}"
                val dupByRef = parsed.reference.isNotBlank() &&
                    (refKey in batchRefs || dao.countDuplicateByRef(accountId, parsed.reference) > 0)
                val dup = dupByRef || dupKey in batchKeys ||
                    dao.countDuplicate(accountId, parsed.amount, parsed.date, parsed.merchant) > 0
                if (dup) { results += SmsImportResult.Duplicate(parsed.merchant, parsed.amount, parsed.date); continue }
                val expense = Expense(
                    accountId = accountId, amount = parsed.amount,
                    direction = parsed.direction,
                    category = if (parsed.direction == "in") guessIncomeCategory(parsed.merchant)
                        else guessCategory(parsed.merchant, learned),
                    note = parsed.merchant, date = parsed.date, time = parsed.time,
                    reference = parsed.reference
                )
                toInsert += expense
                if (parsed.reference.isNotBlank()) batchRefs += refKey
                batchKeys += dupKey
                results += SmsImportResult.Added(expense)
            }
            dao.insertSmsBatch(toInsert)
            results
        }

    /** تصنيف حسب التاجر — القواعد المتعلَّمة أولًا، بعدين قواعد الكلمات. */
    fun guessCategory(merchant: String, learned: Map<String, String> = emptyMap()): String {
        learned[canonicalMerchantKey(merchant)]?.let { return it }
        val m = merchant.uppercase()
        return when {
            "UBER" in m || "SWVL" in m || "CAREEM" in m || "DIDI" in m || "INDRIVE" in m -> "مواصلات"
            "FAWRY" in m || "فوري" in merchant -> "فواتير"
            "AMAZON" in m || "NOON" in m || "JUMIA" in m || "أمازون" in merchant -> "تسوق"
            "GOOGLE" in m || "NETFLIX" in m || "SPOTIFY" in m || "SHAHID" in m || "APPLE" in m -> "اشتراكات"
            "BEANOS" in m || "BUTLERS" in m || "KFC" in m || "MCDONALD" in m || "STARBUCKS" in m ||
                "CARREFOUR" in m || "SPINNEYS" in m || "HYPER" in m || "KAZYON" in m || "BIM" in m ||
                "TALABAT" in m || "ELMENUS" in m -> "أكل وشرب"
            "VODAFONE" in m || "ORANGE" in m || "ETISALAT" in m ||
                Regex("""\bWE\b""").containsMatchIn(m) -> "فواتير"
            else -> "أخرى"
        }
    }

    fun guessIncomeCategory(merchant: String): String {
        val m = merchant.uppercase()
        return when {
            "SALARY" in m || "مرتب" in merchant -> "مرتب"
            "IPN" in m || "تحويل" in merchant -> "تحويل وارد"
            else -> "تحويل وارد"
        }
    }

    suspend fun monthSummary(accountId: Long, month: YearMonth): MonthSummary {
        val totals = dao.monthTotals(accountId, month.toString())
        val top = dao.categoryMonth(accountId, month.toString()).firstOrNull()
        return MonthSummary(
            totalOut = totals.outTotal, totalIn = totals.inTotal,
            net = totals.inTotal - totals.outTotal, count = totals.count,
            topCategory = top?.category, topCategoryAmount = top?.total ?: 0L
        )
    }

    suspend fun compareMonths(accountId: Long, a: YearMonth, b: YearMonth): Pair<MonthSummary, MonthSummary> =
        monthSummary(accountId, a) to monthSummary(accountId, b)

    suspend fun categoryMonth(accountId: Long, month: YearMonth): List<CategorySpendRow> =
        dao.categoryMonth(accountId, month.toString())

    fun nextInstallmentDate(i: Installment): String {
        val first = runCatching { LocalDate.parse(i.firstInstallmentDate, DateTimeFormatter.ISO_DATE) }.getOrNull()
            ?: return i.firstInstallmentDate
        return first.plusMonths(i.monthsPaid.toLong()).format(DateTimeFormatter.ISO_DATE)
    }

    fun renewsSoon(s: Subscription, today: LocalDate = LocalDate.now()): Boolean {
        val next = runCatching { LocalDate.parse(s.nextRenewalDate) }.getOrNull() ?: return false
        return !next.isBefore(today) && next <= today.plusDays(7)
    }

    /**
     * تجميع مرشحي الاشتراكات (من استعلام SQL) لاقتراحات: نفس التاجر+المبلغ
     * في شهرين مختلفين على الأقل، وغير متتبَّعة بعد. تواريخ قصيرة/تالفة متعملش crash.
     */
    fun subscriptionSuggestions(
        candidates: List<SubscriptionCandidateRow>,
        tracked: List<Subscription>
    ): List<SubscriptionSuggestion> {
        val trackedKeys = tracked.map { canonicalMerchantKey(it.name) to it.amount }.toSet()
        return candidates
            .filter { it.month.length >= 7 }
            .groupBy { canonicalMerchantKey(it.note) to it.amount }
            .mapNotNull { (key, rows) ->
                val months = rows.map { it.month }.distinct().sorted()
                if (months.size < 2) return@mapNotNull null
                if (key in trackedKeys) return@mapNotNull null
                SubscriptionSuggestion(rows.first().note.trim(), key.second, months)
            }
            .sortedByDescending { it.months.size }
    }

    // ---------- JSON export / import ----------
    /** تصدير v2: المبالغ قروش صحيحة. الاستيراد بيقبل v1 (جنيه عشري) وv2. */
    suspend fun exportJson(): String = withContext(Dispatchers.Default) {
        val accounts = dao.accountsList()
        val root = JSONObject()
        root.put("app", "expense-tracker")
        root.put("version", 2)
        root.put("amountUnit", "piasters")
        val accArr = JSONArray()
        for (a in accounts) {
            accArr.put(JSONObject().apply {
                put("id", a.id); put("name", a.name); put("bank", a.bank)
                put("kind", a.kind); put("last4", a.last4)
                put("linkedCardLast4", a.linkedCardLast4 ?: JSONObject.NULL)
                put("openingBalance", a.openingBalance)
            })
        }
        root.put("accounts", accArr)
        root.put("expenses", JSONArray().apply {
            for (e in dao.allExpenses()) put(JSONObject().apply {
                put("id", e.id); put("accountId", e.accountId); put("amount", e.amount)
                put("direction", e.direction); put("category", e.category); put("note", e.note)
                put("date", e.date); put("time", e.time); put("reference", e.reference)
            })
        })
        root.put("budgets", JSONArray().apply {
            for (b in dao.allBudgets()) put(JSONObject().apply {
                put("accountId", b.accountId); put("category", b.category); put("monthlyLimit", b.monthlyLimit)
            })
        })
        root.put("subscriptions", JSONArray().apply {
            for (s in dao.allSubscriptions()) put(JSONObject().apply {
                put("accountId", s.accountId); put("name", s.name); put("amount", s.amount)
                put("cycle", s.cycle); put("nextRenewalDate", s.nextRenewalDate)
            })
        })
        root.put("installments", JSONArray().apply {
            for (i in dao.allInstallments()) put(JSONObject().apply {
                put("accountId", i.accountId); put("itemName", i.itemName)
                put("monthlyAmount", i.monthlyAmount); put("totalMonths", i.totalMonths)
                put("monthsPaid", i.monthsPaid); put("firstInstallmentDate", i.firstInstallmentDate)
                put("note", i.note)
            })
        })
        root.put("merchantRules", JSONArray().apply {
            for (r in dao.allMerchantRules()) put(JSONObject().apply {
                put("merchantKey", r.merchantKey); put("category", r.category)
            })
        })
        root.toString(2)
    }

    /**
     * استبدال كل البيانات بمحتوى JSON: التحليل والتحقق بالكامل الأول،
     * وبعدين الاستبدال في معاملة واحدة — ملف تالف ميمسش البيانات الحالية.
     * يقبل v1 (مبالغ جنيه عشرية) وv2 (قروش).
     */
    suspend fun importJson(json: String): Boolean = withContext(Dispatchers.Default) {
        try {
            val root = JSONObject(json)
            if (root.optString("app") != "expense-tracker") return@withContext false
            val version = root.optInt("version", 1)
            fun money(o: JSONObject, field: String): Long =
                if (version >= 2) o.optLong(field, 0L) else egpToPiasters(o.optDouble(field, 0.0))

            val openingBalances = mutableMapOf<Long, Long>()
            root.optJSONArray("accounts")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.optLong("id", -1)
                    if (id > 0 && o.has("openingBalance")) openingBalances[id] = money(o, "openingBalance")
                }
            }
            val expenses = mutableListOf<Expense>()
            root.optJSONArray("expenses")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val accountId = o.optLong("accountId", -1)
                    require(accountId > 0) { "expense without accountId" }
                    expenses += Expense(
                        accountId = accountId, amount = money(o, "amount"),
                        direction = o.optString("direction", "out").let { if (it == "in") "in" else "out" },
                        category = o.optString("category", "أخرى"),
                        note = o.optString("note", ""),
                        date = o.optString("date", LocalDate.now().toString()),
                        time = o.optString("time", ""), reference = o.optString("reference", "")
                    )
                }
            }
            val budgets = mutableListOf<Budget>()
            root.optJSONArray("budgets")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    budgets += Budget(
                        accountId = o.optLong("accountId"),
                        category = o.optString("category"),
                        monthlyLimit = money(o, "monthlyLimit")
                    )
                }
            }
            val subscriptions = mutableListOf<Subscription>()
            root.optJSONArray("subscriptions")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    subscriptions += Subscription(
                        accountId = o.optLong("accountId"), name = o.optString("name"),
                        amount = money(o, "amount"), cycle = o.optString("cycle", "monthly"),
                        nextRenewalDate = o.optString("nextRenewalDate", LocalDate.now().toString())
                    )
                }
            }
            val installments = mutableListOf<Installment>()
            root.optJSONArray("installments")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val totalMonths = o.optInt("totalMonths")
                    installments += Installment(
                        accountId = o.optLong("accountId", SeedData.CREDIT_CARD_ID),
                        itemName = o.optString("itemName"), monthlyAmount = money(o, "monthlyAmount"),
                        totalMonths = totalMonths,
                        monthsPaid = o.optInt("monthsPaid").coerceIn(0, totalMonths.coerceAtLeast(0)),
                        firstInstallmentDate = o.optString("firstInstallmentDate", LocalDate.now().toString()),
                        note = o.optString("note", "")
                    )
                }
            }
            val rules = mutableListOf<MerchantRule>()
            root.optJSONArray("merchantRules")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val key = o.optString("merchantKey")
                    val cat = o.optString("category")
                    if (key.isNotBlank() && cat.isNotBlank()) {
                        rules += MerchantRule(merchantKey = key, category = cat, updatedAt = System.currentTimeMillis())
                    }
                }
            }
            // كل حاجة اتحللت واتحقق منها — دلوقتي بس نستبدل، في معاملة واحدة.
            dao.replaceAllData(openingBalances, expenses, budgets, subscriptions, installments, rules)
            true
        } catch (_: Exception) {
            false
        }
    }
}

data class MonthSummary(
    val totalOut: Long,
    val totalIn: Long,
    val net: Long, // دخل − صرف (قروش)
    val count: Int,
    val topCategory: String?,
    val topCategoryAmount: Long
)
