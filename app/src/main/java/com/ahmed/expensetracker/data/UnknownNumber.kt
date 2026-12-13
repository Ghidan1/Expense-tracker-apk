package com.ahmed.expensetracker.data

/**
 * ذكاء الرقم المش معروف في "إضافة من رسالة": لما رسالة بنكية تيجي بآخر 4 أرقام
 * مش موجودة في أي حساب ولا مربوطة، التطبيق ما يقفلش الحفظ — بيقترح اسم بنك
 * ونوع من قاموس محلي، والمستخدم يختار: إنشاء حساب جديد، ربط بحساب موجود
 * (دائم أو مرة واحدة)، أو مراجعة لاحقًا. مفيش اختيار افتراضي أبدًا.
 */

/** اقتراح حساب جديد من نص الرسالة — كله قابل للتعديل قبل الحفظ. */
data class AccountSuggestion(
    val bank: String,        // اسم البنك/المحفظة المقترح ("" = مش معروف)
    val kind: String,        // "debit" / "credit" / "wallet"
    val name: String,        // اسم الحساب المقترح
    val shortName: String    // اسم الدايرة القصير المقترح
)

private data class BankEntry(
    val bank: String,
    val kind: String,
    val shortName: String,
    val patterns: List<String>
)

// قاموس محلي بسيط — ترتيبه مهم: المحافظ قبل البنوك العامة، وInstaPay مش بنك.
private val bankDictionary = listOf(
    BankEntry("Vodafone Cash", "wallet", "VF Cash", listOf("vodafone cash", "فودافون كاش", "vf cash")),
    BankEntry("Orange Cash", "wallet", "Orange", listOf("orange cash", "أورانج كاش", "اورنج كاش")),
    BankEntry("e& money", "wallet", "e&", listOf("e& money", "etisalat cash", "اتصالات كاش", "e money")),
    BankEntry("CIB", "debit", "CIB", listOf("cib", "البنك التجاري الدولي", "التجاري الدولي")),
    BankEntry("NBE", "debit", "NBE", listOf("nbe", "البنك الأهلي", "البنك الاهلي", "الأهلي المصري", "الاهلي المصري")),
    BankEntry("Banque Misr", "debit", "BM", listOf("banque misr", "بنك مصر")),
    BankEntry("QNB", "debit", "QNB", listOf("qnb", "قطر الوطني")),
    BankEntry("AlexBank", "debit", "Alex", listOf("alexbank", "alex bank", "بنك الإسكندرية", "بنك الاسكندرية")),
    BankEntry("HSBC", "debit", "HSBC", listOf("hsbc")),
    BankEntry("AAIB", "debit", "AAIB", listOf("aaib", "العربي الأفريقي", "العربي الافريقي")),
    BankEntry("FABMISR", "debit", "FAB", listOf("fabmisr", "fab misr", "أبوظبي الأول", "ابوظبي الاول")),
    BankEntry("ADIB", "debit", "ADIB", listOf("adib", "أبوظبي الإسلامي", "ابوظبي الاسلامي")),
    BankEntry("Al Baraka", "debit", "Baraka", listOf("al baraka", "البركة")),
    BankEntry("Mashreq", "debit", "Mashreq", listOf("mashreq", "المشرق")),
    BankEntry("Banque du Caire", "debit", "BDC", listOf("banque du caire", "بنك القاهرة")),
    BankEntry("Credit Agricole", "debit", "CA", listOf("credit agricole", "كريدي أجريكول", "كريدي اجريكول")),
    BankEntry("saib", "debit", "saib", listOf("saib", "المصرف المتحد"))
)

private val creditWords = listOf("credit card", "كريديت كارد", "بطاقة ائتمان", "بطاقة ائتمانية", "كارت ائتمان")

/**
 * اقتراح بنك/نوع/اسم من نص الرسالة. InstaPay وسيلة تحويل مش بنك — وجودها
 * لوحدها ما يقترحش بنك. "تحويل لحظي" لوحده ما يحددش نوع أبدًا.
 */
fun suggestAccount(raw: String, last4: String): AccountSuggestion {
    val text = raw.lowercase()
    val entry = bankDictionary.firstOrNull { e -> e.patterns.any { it in text } }
    val isCredit = creditWords.any { it in text }
    val kind = when {
        entry?.kind == "wallet" -> "wallet"
        isCredit -> "credit"
        else -> "debit"
    }
    val bank = entry?.bank ?: ""
    val name = when {
        bank.isNotBlank() && kind == "credit" -> "كريديت كارد $bank"
        bank.isNotBlank() && kind == "wallet" -> bank
        bank.isNotBlank() -> "حساب $bank"
        last4.isNotBlank() -> "حساب •••• $last4"
        else -> "حساب جديد"
    }
    val shortName = entry?.shortName
        ?: defaultShortName(name, bank, kind, last4)
    return AccountSuggestion(bank = bank, kind = kind, name = name, shortName = shortName)
}

/** هل آخر 4 أرقام دي مستخدمة أصلًا (حساب أو بطاقة مرتبطة أو ربط دائم)؟ */
fun last4Taken(last4: String, accounts: List<Account>, linked: List<LinkedDigit>): Boolean {
    if (last4.isBlank()) return false
    return accounts.any { it.last4 == last4 || it.linkedCardLast4 == last4 } ||
        linked.any { it.last4 == last4 }
}

/** الحساب اللي الرقم ده يخصه أصلًا لو موجود — لعرض خيار الربط بدل الإنشاء المكرر. */
fun accountOwningLast4(
    last4: String, accounts: List<Account>, linked: List<LinkedDigit>
): Account? {
    accounts.firstOrNull { it.last4 == last4 || it.linkedCardLast4 == last4 }?.let { return it }
    val linkedId = linked.firstOrNull { it.last4 == last4 }?.accountId ?: return null
    return accounts.firstOrNull { it.id == linkedId }
}

/** تحذير اسم مشابه: حساب موجود بنفس الاسم تقريبًا (بعد توحيد بسيط). */
fun similarAccountName(name: String, accounts: List<Account>): Account? {
    val normalized = normalizeAccountName(name)
    if (normalized.isBlank()) return null
    return accounts.firstOrNull { normalizeAccountName(it.name) == normalized }
}

fun normalizeAccountName(name: String): String =
    name.trim().lowercase()
        .replace(Regex("[•·\\-_]"), " ")
        .replace(Regex("\\s+"), " ")
        .replace("أ", "ا").replace("إ", "ا").replace("آ", "ا")
        .replace("ة", "ه").replace("ى", "ي")
        .trim()

/** قرار المستخدم لمجموعة عمليات بنفس الرقم المش معروف. */
sealed interface UnknownDecision {
    /** إنشاء حساب جديد بالمواصفات دي وحفظ العمليات فيه. */
    data class Create(
        val name: String,
        val bank: String,
        val kind: String,
        val shortName: String,
        /** رصيد حالي بعد العملية اختياري — null يعني افتتاحي صفر. */
        val currentBalance: Long? = null
    ) : UnknownDecision

    /** تعيين لحساب موجود؛ permanent = ربط الرقم دايمًا (بتأكيد صريح بس). */
    data class Link(val accountId: Long, val permanent: Boolean) : UnknownDecision

    /** مراجعة لاحقًا — العمليات بتروح وارد "محتاج تصنيف". */
    data object Later : UnknownDecision
}

/**
 * تجميع صفوف المعاينة المش معروفة حسب آخر 4 أرقام: قرار واحد لكل رقم
 * يتطبق على كل عملياته. الصفوف المعروفة/المكررة/غير المقروءة مش هنا.
 */
fun groupUnknownRows(rows: List<SmsPreviewRow>): Map<String, List<Int>> {
    val groups = linkedMapOf<String, MutableList<Int>>()
    rows.forEachIndexed { index, row ->
        val last4 = row.unknownLast4
        if (row.parsed != null && row.accountId == null && !last4.isNullOrBlank()) {
            groups.getOrPut(last4) { mutableListOf() } += index
        }
    }
    return groups
}

/**
 * الرصيد الافتتاحي لحساب جديد اتعمل من رسالة: لو المستخدم قال الرصيد الحالي
 * بعد العمليات، الافتتاحي = الحالي − صافي العمليات (دخل − صرف)، عشان الباقي
 * يطلع صح. من غير رصيد حالي: افتتاحي صفر — ما بنخترعش أرقام.
 */
fun openingBalanceFor(currentBalance: Long?, movements: List<Pair<Long, String>>): Long {
    if (currentBalance == null) return 0L
    val net = movements.sumOf { (amount, direction) ->
        if (direction == "in") amount else -amount
    }
    return currentBalance - net
}
