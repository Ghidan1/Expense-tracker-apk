package com.ahmed.expensetracker.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.math.BigDecimal
import java.math.RoundingMode

/** الحسابات الجاهزة من أول تشغيل — بدون أي مصاريف، وأرصدة افتتاحية صفر. */
object SeedData {
    const val CIB_ACCOUNT_ID = 1L
    const val CREDIT_CARD_ID = 2L
    const val NBE_ACCOUNT_ID = 3L
    const val LINKED_DEBIT_CARD_LAST4 = "9014" // بطاقة الخصم المباشر لحساب 5037
}

/**
 * الفلوس كلها قروش صحيحة (Long) داخليًا — مفيش فروق تقريب أبدًا.
 * التحويل من جنيه عشري: round(amount * 100) بالضبط.
 */
fun egpToPiasters(amount: Double): Long =
    BigDecimal.valueOf(amount).movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong()

/** التصنيف القياسي للتحويل بين حسابات المستخدم (مستبعد من إحصائيات الصرف، داخل في الأرصدة). */
const val INTERNAL_TRANSFER_CATEGORY = "تحويل داخلي"

/** توحيد الأرقام العربية الهندية (٠-٩) والفارسية (۰-۹) لأرقام لاتينية (0-9). */
fun normalizeDigits(text: String): String {
    if (text.isEmpty()) return text
    val sb = StringBuilder(text.length)
    for (ch in text) {
        sb.append(
            when (ch) {
                in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
                in '۰'..'۹' -> ('0'.code + (ch.code - '۰'.code)).toChar()
                '٫' -> '.'
                '٬' -> ','
                else -> ch
            }
        )
    }
    return sb.toString()
}

/** تحويل نص مبلغ مكتوب (جنيه) لقروش — null لو النص مش رقم صالح. */
fun parseMoneyToPiasters(text: String): Long? {
    val cleaned = normalizeDigits(text).trim().replace(",", "")
    if (cleaned.isEmpty()) return null
    return runCatching {
        BigDecimal(cleaned).movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong()
    }.getOrNull()
}

/** قروش -> نص جنيه للعرض في خانات الإدخال (من غير أصفار زايدة). */
fun piastersToInput(piasters: Long): String {
    val sign = if (piasters < 0) "-" else ""
    val abs = kotlin.math.abs(piasters)
    val pounds = abs / 100
    val cents = (abs % 100).toInt()
    return when {
        cents == 0 -> "$sign$pounds"
        cents % 10 == 0 -> "$sign$pounds.${cents / 10}"
        else -> "$sign$pounds.${cents.toString().padStart(2, '0')}"
    }
}

@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey val id: Long,
    val name: String,
    val bank: String = "CIB",
    val kind: String,        // "debit" أو "credit"
    val last4: String,       // "5037" / "7900" / "0495"
    val linkedCardLast4: String? = null, // 9014 لحساب 5037، 0495 نفسه لحساب NBE
    val openingBalance: Long = 0L, // قروش — للخصم المباشر فقط؛ الكريديت لا رصيد له
    // اسم قصير لدايرة اختيار الحساب في القائمة الجانبية بس — الاسم الكامل زي ما هو في كل حتة تانية.
    @ColumnInfo(defaultValue = "") val shortName: String = "",
    // دورة كشف الحساب (للكريديت بس): يوم الإصدار / آخر ميعاد دفع / يوم تنبيه التأكيد.
    @ColumnInfo(defaultValue = "20") val statementDay: Int = 20,
    @ColumnInfo(defaultValue = "15") val statementDueDay: Int = 15,
    @ColumnInfo(defaultValue = "28") val statementConfirmDay: Int = 28
) {
    val statementConfig: StatementCycleConfig
        get() = StatementCycleConfig(statementDay, statementDueDay, statementConfirmDay)
    val isCredit: Boolean get() = kind == "credit"
    val isWallet: Boolean get() = kind == "wallet"
}

/**
 * الاسم القصير الافتراضي لدايرة الحساب: الحسابات الجاهزة ليها أسماء معروفة
 * (CIB / Noon للكريديت / NBE)، وغيرها بيتولّد من البنك أو اسم الحساب.
 */
fun defaultShortName(name: String, bank: String, kind: String, last4: String): String {
    when {
        last4 == "5037" -> return "CIB"
        kind == "credit" && last4 == "7900" -> return "Noon"
        last4 == "0495" -> return "NBE"
    }
    val bankClean = bank.trim()
    if (bankClean.isNotEmpty() && bankClean.length <= 5) return bankClean
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    val generic = setOf("حساب", "كريديت", "كارد", "بطاقة", "account", "card", "credit")
    val pick = words.firstOrNull { it.lowercase() !in generic } ?: words.firstOrNull() ?: bankClean
    return pick.take(5).ifBlank { last4.take(4) }
}

/** اللي بيظهر جوه دايرة الحساب: الاسم القصير المحفوظ، أو الافتراضي لو فاضي. */
fun accountCircleLabel(account: Account): String =
    account.shortName.trim().ifBlank {
        defaultShortName(account.name, account.bank, account.kind, account.last4)
    }

@Entity(
    tableName = "expenses",
    indices = [
        Index(value = ["accountId", "date"]),
        Index(value = ["accountId", "reference"])
    ]
)
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val amount: Long,        // قروش
    val direction: String,   // "out" صرف / "in" دخل
    val category: String,
    val note: String = "",
    val date: String,        // yyyy-MM-dd
    val time: String = "",
    val reference: String = "", // مرجع SMS مثل IPN ref عند توفره
    // نص رسالة البنك الأصلي كما وصل — للمراجعة لو التوجيه اتصحح بعدين.
    @ColumnInfo(defaultValue = "") val rawSms: String = ""
)

@Entity(
    tableName = "budgets",
    indices = [Index(value = ["accountId", "category"], unique = true)]
)
data class Budget(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val category: String,
    val monthlyLimit: Long // قروش
)

@Entity(
    tableName = "subscriptions",
    indices = [Index(value = ["accountId"])]
)
data class Subscription(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val name: String,
    val amount: Long,        // قروش
    val cycle: String,       // "monthly" / "yearly"
    val nextRenewalDate: String // yyyy-MM-dd
)

@Entity(
    tableName = "installments",
    indices = [Index(value = ["accountId"])]
)
data class Installment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,     // دائمًا كريديت 7900
    val itemName: String,
    val monthlyAmount: Long, // قروش
    val totalMonths: Int,
    val monthsPaid: Int = 0,
    val firstInstallmentDate: String, // yyyy-MM-dd
    val note: String = ""
) {
    val totalAmount: Long get() = monthlyAmount * totalMonths
    val paidAmount: Long get() = monthlyAmount * monthsPaid
    val remainingAmount: Long get() = monthlyAmount * (totalMonths - monthsPaid).coerceAtLeast(0)
    val remainingMonths: Int get() = (totalMonths - monthsPaid).coerceAtLeast(0)
    val progress: Float
        get() = if (totalMonths == 0) 0f else monthsPaid.toFloat() / totalMonths
    val isDone: Boolean get() = monthsPaid >= totalMonths
}

/** قاعدة تصنيف متعلَّمة: مفتاح تاجر موحّد -> تصنيف اختاره أحمد بنفسه. */
@Entity(
    tableName = "merchant_rules",
    indices = [Index(value = ["merchantKey"], unique = true)]
)
data class MerchantRule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val merchantKey: String,
    val category: String,
    val updatedAt: Long = 0L
)

/**
 * ربط دائم لآخر 4 أرقام بحساب موجود: رقم كارت/حساب ظهر في رسالة واختار
 * المستخدم صراحةً إنه يتربط دايمًا بالحساب ده — أي رسالة جاية بنفس الرقم
 * بتتوجه تلقائيًا. الربط عمره ما بيحصل صامت؛ لازم تأكيد المستخدم.
 */
@Entity(
    tableName = "linked_digits",
    indices = [Index(value = ["accountId"])]
)
data class LinkedDigit(
    @PrimaryKey val last4: String,
    val accountId: Long,
    val createdAt: Long = 0L
)

/**
 * عملية من رسالة بنكية برقم مش معروف، اختار المستخدم "مراجعة لاحقًا":
 * بتتحفظ في وارد "محتاج تصنيف" بنص الرسالة الأصلي، وتتعيّن لحساب بعدين
 * (موجود أو جديد) أو تتحذف — عمرها ما بتضيع ولا بتروح حساب غلط.
 */
@Entity(
    tableName = "pending_transactions",
    indices = [Index(value = ["last4"])]
)
data class PendingTransaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val last4: String,       // الرقم المش معروف (ممكن فاضية لو الرسالة من غير رقم)
    val amount: Long,        // قروش
    val direction: String,   // "out" / "in"
    val category: String,
    val note: String = "",
    val date: String,        // yyyy-MM-dd
    val time: String = "",
    val reference: String = "",
    val rawSms: String = "",
    val createdAt: Long = 0L
)

/**
 * سداد كشف حساب كريديت: صف واحد لكل كشف اتدفع. التصفير للعدّاد والعرض بس —
 * العمليات نفسها عمرها ما بتتمسح ولا بتتعدل. [amount] لقطة المبلغ وقت التأكيد.
 */
@Entity(
    tableName = "statement_payments",
    indices = [
        Index(value = ["accountId", "statementMonth"], unique = true),
        Index(value = ["accountId"])
    ]
)
data class StatementPayment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val statementMonth: String, // yyyy-MM لشهر الإصدار
    val amount: Long = 0L,      // قروش — مبلغ الكشف وقت ما اتأكد الدفع
    val paidDate: String = "",  // yyyy-MM-dd
    val createdAt: Long = 0L
)

/** مواصفات حساب جديد بيتنشأ من رسالة برقم مش معروف — الـ id بيتولد في المعاملة. */
data class NewAccountSpec(
    val name: String,
    val bank: String,
    val kind: String,
    val shortName: String,
    val openingBalance: Long
)

/**
 * عملية جاهزة للحفظ: يا بحساب موجود [accountId]، يا بمفتاح حساب جديد
 * [newAccountLast4] هيتنشأ في نفس المعاملة. [expense.accountId] بيتبدل عند الحل.
 */
data class ExpenseDraft(
    val accountId: Long?,
    val newAccountLast4: String?,
    val expense: Expense
)

/** هدف ادخار (v3.0.0) — المبالغ بالقروش الصحيحة. */
@Entity(tableName = "savings_goals")
data class SavingsGoal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetAmount: Long,     // قروش
    val savedAmount: Long = 0L, // قروش
    val targetDate: String = "", // yyyy-MM-dd اختياري
    val icon: String = "🎯",
    val createdAt: Long = 0L
) {
    val progress: Float
        get() = if (targetAmount <= 0L) 0f else (savedAmount.toFloat() / targetAmount.toFloat()).coerceIn(0f, 1f)
    val remainingAmount: Long get() = (targetAmount - savedAmount).coerceAtLeast(0L)
    val isCompleted: Boolean get() = targetAmount > 0L && savedAmount >= targetAmount
}

/** متابعة "ليّا وعليّا" — سلف وديون وجمعيات (v3.0.0). kind = "lent" (ليّا) أو "borrowed" (عليّا). */
@Entity(tableName = "debts")
data class DebtItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personName: String,
    val amount: Long,            // قروش
    val kind: String,            // "lent" (ليّا) أو "borrowed" (عليّا)
    val note: String = "",
    val dueDate: String = "",    // yyyy-MM-dd اختياري
    val settled: Boolean = false,
    val createdAt: Long = 0L
) {
    val isLent: Boolean get() = kind == "lent"
}
