package com.ahmed.expensetracker

import com.ahmed.expensetracker.data.Account
import com.ahmed.expensetracker.data.Expense
import com.ahmed.expensetracker.data.INTERNAL_TRANSFER_CATEGORY
import com.ahmed.expensetracker.data.SmsParser
import com.ahmed.expensetracker.data.formatExpensesCsv
import com.ahmed.expensetracker.data.normalizeDigits
import com.ahmed.expensetracker.data.parseMoneyToPiasters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V29FeaturesTest {

    @Test
    fun arabicIndicDigitsNormalizeInAmountsAndSms() {
        assertEquals("1234.50", normalizeDigits("١٢٣٤٫٥٠"))
        assertEquals(500_000L, parseMoneyToPiasters("٥٬٠٠٠"))
        val sms = "تم خصم مبلغ ٢٥٠.٥٠ جنيه من بطاقة رقم ٩٠١٤ عند Uber يوم ٢٤/١٢/٢٠٢٦"
        val parsed = SmsParser.parse(sms)
        assertNotNull(parsed)
        assertEquals("9014", parsed!!.last4)
        assertEquals(25_050L, parsed.amount)
        assertEquals("2026-12-24", parsed.date)
    }

    @Test
    fun csvExportIncludesUtf8BomAndEscapesSpecialChars() {
        val acc = Account(id = 1L, name = "حساب CIB", bank = "CIB", kind = "debit", last4 = "5037")
        val expenses = listOf(
            Expense(
                id = 1L, accountId = 1L, amount = 12_550L, direction = "out",
                category = "أكل وشرب", note = "Coffee, \"Cairo\"", date = "2026-12-24",
                time = "10:15", reference = "REF1"
            ),
            Expense(
                id = 2L, accountId = 1L, amount = 100_000L, direction = "out",
                category = INTERNAL_TRANSFER_CATEGORY, note = "=SUM(A1)", date = "2026-12-24"
            )
        )
        val csv = formatExpensesCsv(expenses, mapOf(1L to acc))
        assertTrue(csv.startsWith("\uFEFFDate,Time,Account,Direction,Category,Amount_EGP,Note,Reference"))
        assertTrue(csv.contains("\"Coffee, \"\"Cairo\"\"\""))
        assertTrue(csv.contains("'=SUM(A1)"))
        assertTrue(csv.contains("125.5"))
    }

    @Test
    fun internalTransferCategoryTranslatesInBothLanguages() {
        val prev = AppLanguage.current
        try {
            AppLanguage.current = AppLanguage.ENGLISH
            assertEquals("Internal transfer", displayCategory(INTERNAL_TRANSFER_CATEGORY))
            assertEquals(INTERNAL_TRANSFER_CATEGORY, canonicalCategory("Internal transfer"))
            AppLanguage.current = AppLanguage.ARABIC
            assertEquals(INTERNAL_TRANSFER_CATEGORY, displayCategory(INTERNAL_TRANSFER_CATEGORY))
        } finally {
            AppLanguage.current = prev
        }
    }
}
