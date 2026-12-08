package com.ahmed.expensetracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** الحسابات الجاهزة من أول تشغيل — بدون أي مصاريف، وأرصدة افتتاحية صفر. */
object SeedData {
    const val CIB_ACCOUNT_ID = 1L
    const val CREDIT_CARD_ID = 2L
    const val NBE_ACCOUNT_ID = 3L
    const val LINKED_DEBIT_CARD_LAST4 = "9014" // بطاقة الخصم المباشر لحساب 5037
}

@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey val id: Long,
    val name: String,
    val bank: String = "CIB",
    val kind: String,        // "debit" أو "credit"
    val last4: String,       // "5037" / "7900" / "0495"
    val linkedCardLast4: String? = null, // 9014 لحساب 5037، 0495 نفسه لحساب NBE
    val openingBalance: Double = 0.0 // للخصم المباشر فقط؛ الكريديت لا رصيد له
) {
    val isCredit: Boolean get() = kind == "credit"
}

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val amount: Double,
    val direction: String,   // "out" صرف / "in" دخل
    val category: String,
    val note: String = "",
    val date: String,        // yyyy-MM-dd
    val time: String = "",
    val reference: String = "" // مرجع SMS مثل IPN ref عند توفره
)

@Entity(tableName = "budgets")
data class Budget(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val category: String,
    val monthlyLimit: Double
)

@Entity(tableName = "subscriptions")
data class Subscription(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val name: String,
    val amount: Double,
    val cycle: String,       // "monthly" / "yearly"
    val nextRenewalDate: String // yyyy-MM-dd
)

@Entity(tableName = "installments")
data class Installment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,     // دائمًا كريديت 7900
    val itemName: String,
    val monthlyAmount: Double,
    val totalMonths: Int,
    val monthsPaid: Int = 0,
    val firstInstallmentDate: String, // yyyy-MM-dd
    val note: String = ""
) {
    val totalAmount: Double get() = monthlyAmount * totalMonths
    val paidAmount: Double get() = monthlyAmount * monthsPaid
    val remainingAmount: Double get() = monthlyAmount * (totalMonths - monthsPaid)
    val remainingMonths: Int get() = (totalMonths - monthsPaid).coerceAtLeast(0)
    val progress: Float
        get() = if (totalMonths == 0) 0f else monthsPaid.toFloat() / totalMonths
    val isDone: Boolean get() = monthsPaid >= totalMonths
}
