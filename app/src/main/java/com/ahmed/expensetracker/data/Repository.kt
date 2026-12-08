package com.ahmed.expensetracker.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

sealed interface SmsImportResult {
    data class Added(val expense: Expense) : SmsImportResult
    data class Duplicate(val merchant: String, val amount: Double, val date: String) : SmsImportResult
    data class Unparsed(val line: String) : SmsImportResult
    data class UnknownCard(val last4: String) : SmsImportResult
}

data class ParsedSms(
    val last4: String,
    val amount: Double,
    val merchant: String,
    val date: String, // yyyy-MM-dd
    val time: String,
    val direction: String, // "out" / "in"
    val reference: String
)

data class SubscriptionSuggestion(val name: String, val amount: Double, val months: List<String>)

object SmsParser {
    private val dateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    private val arabicMonths = mapOf(
        "يناير" to 1, "فبراير" to 2, "مارس" to 3, "أبريل" to 4, "ابريل" to 4,
        "مايو" to 5, "يونيو" to 6, "يوليو" to 7, "أغسطس" to 8, "اغسطس" to 8,
        "سبتمبر" to 9, "أكتوبر" to 10, "اكتوبر" to 10, "نوفمبر" to 11,
        "ديسمبر" to 12, "جانفي" to 1
    )

    fun directionOf(text: String): String {
        val t = text
        return when {
            Regex("IPN\\s*Inward|Inward|تحويل وارد|تم استلام|وصل.*تحويل|credited|received|استلمت", RegexOption.IGNORE_CASE).containsMatchIn(t) -> "in"
            Regex("IPN\\s*Outward|Outward|تم خصم|تم سحب|charged|withdraw|debit|خصم", RegexOption.IGNORE_CASE).containsMatchIn(t) -> "out"
            else -> "out"
        }
    }

    fun parse(text: String): ParsedSms? {
        val t = text.trim()
        // رقم البطاقة / الحساب: ending with#7900 / رقم 9014 / المنتهية بـ 0495 / ending 7900 / *7900 / card 7900
        val cardMatch = Regex("""(?:ending with#?|ending|رقم|المنتهي(?:ة)? بـ|بطاقة[^0-9]{0,20}?|card[^0-9]{0,10}?)\s*\*?(\d{4})""").find(t)
            ?: Regex("""(\d{4})\s*(?:$|[^0-9])""").find(t)?.takeIf { false } // لا نخمّن رقمًا عشوائيًا
            ?: return null
        val last4 = cardMatch.groupValues[1]

        // المبلغ: EGP 120.00 / 45.00 EGP / 500 جنيه / مبلغ 500.00 جنيه / LE 120
        val amountMatch = Regex("""(?:EGP|LE|ج\.?م\.?|جنيه|مبلغ)\s*([\d,]+(?:\.\d{1,2})?)""").find(t)
            ?: Regex("""([\d,]+(?:\.\d{1,2})?)\s*(?:EGP|LE|ج\.?م\.?|جنيه)""").find(t)
            ?: return null
        val amount = amountMatch.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        if (amount <= 0) return null

        val merchant = extractMerchant(t)
        val date = extractDate(t)
        val timeMatch = Regex("""(?:at|الساعة)\s*(\d{1,2}:\d{2})""").find(t)
        val time = timeMatch?.groupValues?.get(1) ?: ""
        val ref = Regex("""(?:Ref(?:erence)?(?: No\.?|#|:)?|المرجع|رقم العملية|Ref:)\s*([A-Za-z0-9\-]{4,})""", RegexOption.IGNORE_CASE)
            .find(t)?.groupValues?.get(1)?.trim() ?: ""
        return ParsedSms(last4, amount, merchant, date, time, directionOf(t), ref)
    }

    private fun extractMerchant(t: String): String {
        Regex("""\bat\s+(.+?)\s+on\b""", RegexOption.IGNORE_CASE).find(t)?.let { return cleanMerchant(it.groupValues[1]) }
        Regex("""عند\s+(.+?)\s+(?:يوم|بتاريخ|في)""").find(t)?.let { return cleanMerchant(it.groupValues[1]) }
        Regex("""لدى\s+(.+?)\s+(?:يوم|بتاريخ|في|$)""").find(t)?.let { return cleanMerchant(it.groupValues[1]) }
        Regex("""من\s+(?:حسابك\s+)?(?:إلى|الى)\s+(.+?)\s+(?:يوم|بتاريخ|$)""").find(t)?.let { return cleanMerchant(it.groupValues[1]) }
        Regex("""(?:to|from)\s+([A-Z][A-Za-z0-9 &\-\.]{2,40})""", RegexOption.IGNORE_CASE).find(t)?.let { return cleanMerchant(it.groupValues[1]) }
        // NBE: "تم خصم ... عند التاجر X" أو اسم بعد المبلغ مباشرة
        Regex("""(?:IPN (?:Inward|Outward)[^\n]{0,80}?)([A-Z][A-Z0-9 \-]{3,30})""").find(t)?.let { return cleanMerchant(it.groupValues[1]) }
        return "غير معروف"
    }

    private fun cleanMerchant(s: String): String {
        var m = s.trim().trimEnd('.', ',', ';').trim()
        // قص أي ذيل فيه تاريخ/وقت/مبلغ
        m = m.split(Regex("""\s+on\s+|\s+يوم\s+|\s+بتاريخ\s+""")).first().trim()
        return if (m.length > 40) m.substring(0, 40).trim() else m.ifBlank { "غير معروف" }
    }

    private fun extractDate(t: String): String {
        Regex("""(\d{1,2})/(\d{1,2})/(\d{2,4})""").find(t)?.let {
            val (d, m, yRaw) = it.destructured
            val y = if (yRaw.length == 2) "20$yRaw" else yRaw
            return runCatching { LocalDate.of(y.toInt(), m.toInt(), d.toInt()).format(dateFmt) }.getOrNull()
                ?: LocalDate.now().format(dateFmt)
        }
        Regex("""(\d{1,2})-(\d{1,2})-(\d{2,4})""").find(t)?.let {
            val (d, m, yRaw) = it.destructured
            val y = if (yRaw.length == 2) "20$yRaw" else yRaw
            return runCatching { LocalDate.of(y.toInt(), m.toInt(), d.toInt()).format(dateFmt) }.getOrNull()
                ?: LocalDate.now().format(dateFmt)
        }
        for ((name, mo) in arabicMonths) {
            Regex("""(\d{1,2})\s+$name\s+(\d{4})""").find(t)?.let {
                val (d, y) = it.destructured
                return runCatching { LocalDate.of(y.toInt(), mo, d.toInt()).format(dateFmt) }.getOrNull()
                    ?: LocalDate.now().format(dateFmt)
            }
        }
        Regex("""(\d{4})-(\d{2})-(\d{2})""").find(t)?.let {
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
        val blocks = text.split(Regex("""\n\s*\n""")).map { it.trim() }.filter { it.isNotBlank() }
        if (blocks.size > 1) return blocks
        return text.lines().map { it.trim() }.filter { it.isNotBlank() }
    }
}

class Repository(private val dao: ExpenseDao) {
    fun accounts() = dao.accounts()
    fun allExpensesFlow() = dao.allExpensesFlow()
    fun expenses(accountId: Long) = dao.expensesForAccount(accountId)
    fun budgets(accountId: Long) = dao.budgetsForAccount(accountId)
    fun subscriptions(accountId: Long) = dao.subscriptionsForAccount(accountId)
    fun installments(accountId: Long) = dao.installmentsForAccount(accountId)

    suspend fun addExpense(expense: Expense) = dao.insertExpense(expense)
    suspend fun updateExpense(expense: Expense) = dao.updateExpense(expense)
    suspend fun deleteExpense(expense: Expense) = dao.deleteExpense(expense)
    suspend fun updateAccount(a: Account) = dao.updateAccount(a)
    suspend fun upsertBudget(budget: Budget) = dao.upsertBudget(budget)
    suspend fun deleteBudget(budget: Budget) = dao.deleteBudget(budget)
    suspend fun addSubscription(s: Subscription) = dao.insertSubscription(s)
    suspend fun updateSubscription(s: Subscription) = dao.updateSubscription(s)
    suspend fun deleteSubscription(s: Subscription) = dao.deleteSubscription(s)
    suspend fun addInstallment(i: Installment) = dao.insertInstallment(i)
    suspend fun updateInstallment(i: Installment) = dao.updateInstallment(i)
    suspend fun deleteInstallment(i: Installment) = dao.deleteInstallment(i)

    suspend fun importSmsBatch(text: String, fallbackAccountId: Long): List<SmsImportResult> {
        val accounts = listOfNotNull(
            dao.accountById(SeedData.CIB_ACCOUNT_ID),
            dao.accountById(SeedData.CREDIT_CARD_ID),
            dao.accountById(SeedData.NBE_ACCOUNT_ID)
        )
        val results = mutableListOf<SmsImportResult>()
        for (raw in SmsParser.splitMessages(text)) {
            val parsed = SmsParser.parse(raw)
            if (parsed == null) { results += SmsImportResult.Unparsed(raw.take(120)); continue }
            val accountId = SmsParser.resolveAccountId(parsed, accounts)
            if (accountId == null) { results += SmsImportResult.UnknownCard(parsed.last4); continue }
            val dup = if (parsed.reference.isNotBlank() && dao.countDuplicateByRef(accountId, parsed.reference) > 0) true
                else dao.countDuplicate(accountId, parsed.amount, parsed.date, parsed.merchant) > 0
            if (dup) { results += SmsImportResult.Duplicate(parsed.merchant, parsed.amount, parsed.date); continue }
            val expense = Expense(
                accountId = accountId, amount = parsed.amount,
                direction = parsed.direction,
                category = if (parsed.direction == "in") guessIncomeCategory(parsed.merchant) else guessCategory(parsed.merchant),
                note = parsed.merchant, date = parsed.date, time = parsed.time,
                reference = parsed.reference
            )
            dao.insertExpense(expense)
            results += SmsImportResult.Added(expense)
        }
        return results
    }

    /** تصنيف حسب التاجر — نفس قواعد نسخة الويب. */
    fun guessCategory(merchant: String): String {
        val m = merchant.uppercase()
        return when {
            "UBER" in m || "SWVL" in m || "CAREEM" in m || "DIDI" in m || "INDRIVE" in m -> "مواصلات"
            "FAWRY" in m || "فوري" in merchant -> "فواتير"
            "AMAZON" in m || "NOON" in m || "JUMIA" in m -> "تسوق"
            "GOOGLE" in m || "NETFLIX" in m || "SPOTIFY" in m || "SHAHID" in m || "APPLE" in m -> "اشتراكات"
            "BEANOS" in m || "BUTLERS" in m || "KFC" in m || "MCDONALD" in m || "STARBUCKS" in m ||
                "CARREFOUR" in m || "SPINNEYS" in m || "HYPER" in m || "KAZYON" in m || "BIM" in m ||
                "TALABAT" in m || "ELMENUS" in m -> "أكل وشرب"
            "VODAFONE" in m || "ORANGE" in m || "ETISALAT" in m || "WE " in m -> "فواتير"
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
        val list = dao.expensesForMonth(accountId, month.toString())
        val out = list.filter { it.direction == "out" }.sumOf { it.amount }
        val inn = list.filter { it.direction == "in" }.sumOf { it.amount }
        val top = list.filter { it.direction == "out" }
            .groupBy { it.category }.maxByOrNull { it.value.sumOf { e -> e.amount } }
        return MonthSummary(out, inn, inn - out, list.size, top?.key, top?.value?.sumOf { it.amount } ?: 0.0)
    }

    suspend fun compareMonths(accountId: Long, a: YearMonth, b: YearMonth): Pair<MonthSummary, MonthSummary> =
        monthSummary(accountId, a) to monthSummary(accountId, b)

    fun nextInstallmentDate(i: Installment): String {
        val first = runCatching { LocalDate.parse(i.firstInstallmentDate, DateTimeFormatter.ISO_DATE) }.getOrNull()
            ?: return i.firstInstallmentDate
        return first.plusMonths(i.monthsPaid.toLong()).format(DateTimeFormatter.ISO_DATE)
    }

    fun renewsSoon(s: Subscription, today: LocalDate = LocalDate.now()): Boolean {
        val next = runCatching { LocalDate.parse(s.nextRenewalDate) }.getOrNull() ?: return false
        return !next.isBefore(today) && next <= today.plusDays(7)
    }

    /** اكتشاف اشتراكات محتملة: نفس التاجر+المبلغ في شهرين مختلفين على الأقل، وغير متتبَّعة بعد. */
    suspend fun detectSubscriptions(accountId: Long): List<SubscriptionSuggestion> {
        val all = dao.allExpenses().filter { it.accountId == accountId && it.direction == "out" }
        val tracked = dao.allSubscriptions().filter { it.accountId == accountId }
            .map { it.name.trim().lowercase() to it.amount }.toSet()
        return all.groupBy { it.note.trim().lowercase() to it.amount }
            .mapNotNull { (key, list) ->
                val months = list.map { it.date.substring(0, 7) }.distinct()
                if (months.size < 2) return@mapNotNull null
                val name = list.first().note.trim()
                if (tracked.any { it.first == name.lowercase() && it.second == key.second }) return@mapNotNull null
                SubscriptionSuggestion(name, key.second, months.sorted())
            }
            .sortedByDescending { it.months.size }
    }

    // ---------- JSON export / import ----------
    suspend fun exportJson(): String {
        val accounts = listOfNotNull(
            dao.accountById(SeedData.CIB_ACCOUNT_ID),
            dao.accountById(SeedData.CREDIT_CARD_ID),
            dao.accountById(SeedData.NBE_ACCOUNT_ID)
        )
        val root = JSONObject()
        root.put("app", "expense-tracker")
        root.put("version", 1)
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
        fun expArr(list: List<Expense>) = JSONArray().apply {
            for (e in list) put(JSONObject().apply {
                put("id", e.id); put("accountId", e.accountId); put("amount", e.amount)
                put("direction", e.direction); put("category", e.category); put("note", e.note)
                put("date", e.date); put("time", e.time); put("reference", e.reference)
            })
        }
        root.put("expenses", expArr(dao.allExpenses()))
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
        return root.toString(2)
    }

    /** يستبدل كل البيانات المحلية بمحتوى ملف JSON. يرجع true عند النجاح. */
    suspend fun importJson(json: String): Boolean {
        return try {
            val root = JSONObject(json)
            if (root.optString("app") != "expense-tracker") return false
            dao.deleteAllExpenses(); dao.deleteAllBudgets()
            dao.deleteAllSubscriptions(); dao.deleteAllInstallments()
            // أرصدة افتتاحية من الملف
            root.optJSONArray("accounts")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.optLong("id", -1)
                    if (id <= 0) continue
                    dao.accountById(id)?.let { acc ->
                        dao.updateAccount(acc.copy(openingBalance = o.optDouble("openingBalance", acc.openingBalance)))
                    }
                }
            }
            root.optJSONArray("expenses")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    dao.insertExpense(Expense(
                        accountId = o.optLong("accountId"), amount = o.optDouble("amount"),
                        direction = o.optString("direction", "out"),
                        category = o.optString("category", "أخرى"),
                        note = o.optString("note", ""), date = o.optString("date", LocalDate.now().toString()),
                        time = o.optString("time", ""), reference = o.optString("reference", "")
                    ))
                }
            }
            root.optJSONArray("budgets")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    dao.upsertBudget(Budget(accountId = o.optLong("accountId"), category = o.optString("category"), monthlyLimit = o.optDouble("monthlyLimit")))
                }
            }
            root.optJSONArray("subscriptions")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    dao.insertSubscription(Subscription(
                        accountId = o.optLong("accountId"), name = o.optString("name"),
                        amount = o.optDouble("amount"), cycle = o.optString("cycle", "monthly"),
                        nextRenewalDate = o.optString("nextRenewalDate", LocalDate.now().toString())
                    ))
                }
            }
            root.optJSONArray("installments")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    dao.insertInstallment(Installment(
                        accountId = o.optLong("accountId", SeedData.CREDIT_CARD_ID),
                        itemName = o.optString("itemName"), monthlyAmount = o.optDouble("monthlyAmount"),
                        totalMonths = o.optInt("totalMonths"), monthsPaid = o.optInt("monthsPaid"),
                        firstInstallmentDate = o.optString("firstInstallmentDate", LocalDate.now().toString()),
                        note = o.optString("note", "")
                    ))
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}

data class MonthSummary(
    val totalOut: Double,
    val totalIn: Double,
    val net: Double, // دخل − صرف
    val count: Int,
    val topCategory: String?,
    val topCategoryAmount: Double
)
