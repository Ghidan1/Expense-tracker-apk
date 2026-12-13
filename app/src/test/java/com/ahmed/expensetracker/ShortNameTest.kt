package com.ahmed.expensetracker

import com.ahmed.expensetracker.data.Account
import com.ahmed.expensetracker.data.accountCircleLabel
import com.ahmed.expensetracker.data.defaultShortName
import org.junit.Assert.assertEquals
import org.junit.Test

/** الاسم القصير لدايرة الحساب: الافتراضيات المعروفة + التوليد التلقائي. */
class ShortNameTest {

    @Test
    fun seedAccountsGetKnownShortNames() {
        assertEquals("CIB", defaultShortName("حساب CIB", "CIB", "debit", "5037"))
        assertEquals("Noon", defaultShortName("كريديت كارد CIB", "CIB", "credit", "7900"))
        assertEquals("NBE", defaultShortName("حساب البنك الأهلي", "NBE", "debit", "0495"))
    }

    @Test
    fun storedShortNameWinsOverDefault() {
        val acc = Account(
            id = 2, name = "كريديت كارد CIB", bank = "CIB", kind = "credit",
            last4 = "7900", shortName = "Noon"
        )
        assertEquals("Noon", accountCircleLabel(acc))
        // الاسم الكامل المخزّن مبيتغيرش — Noon على الدايرة بس
        assertEquals("كريديت كارد CIB", acc.name)
    }

    @Test
    fun blankShortNameFallsBackToDefault() {
        val acc = Account(id = 2, name = "كريديت كارد CIB", bank = "CIB", kind = "credit", last4 = "7900")
        assertEquals("Noon", accountCircleLabel(acc))
    }

    @Test
    fun longNewAccountNameIsShortened() {
        // بنك قصير بيكسب
        assertEquals("QNB", defaultShortName("حساب التوفير الكبير جدًا", "QNB", "debit", "1234"))
        // من غير بنك: أول كلمة غير عامة، بحد أقصى 5 حروف
        assertEquals("التوف", defaultShortName("حساب التوفير الكبير", "", "debit", "1234"))
        assertEquals("Savin", defaultShortName("Savings account for travel", "", "debit", "1234"))
    }

    @Test
    fun customShortNameIsKeptAsTyped() {
        val acc = Account(
            id = 9, name = "محفظة البيت", bank = "", kind = "debit",
            last4 = "5555", shortName = "بيت"
        )
        assertEquals("بيت", accountCircleLabel(acc))
    }
}
