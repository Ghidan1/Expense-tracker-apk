package com.ahmed.expensetracker

import com.ahmed.expensetracker.data.Account
import com.ahmed.expensetracker.data.LinkedDigit
import com.ahmed.expensetracker.data.ParsedSms
import com.ahmed.expensetracker.data.SmsParser
import com.ahmed.expensetracker.data.SmsPreviewRow
import com.ahmed.expensetracker.data.accountOwningLast4
import com.ahmed.expensetracker.data.groupUnknownRows
import com.ahmed.expensetracker.data.last4Taken
import com.ahmed.expensetracker.data.openingBalanceFor
import com.ahmed.expensetracker.data.parseImportJson
import com.ahmed.expensetracker.data.similarAccountName
import com.ahmed.expensetracker.data.suggestAccount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** مسار الرقم المش معروف: اكتشاف، تجميع، اقتراح بنك، ربط دائم، منع التكرار. */
class UnknownNumberTest {

    private val cib = Account(1, "حساب CIB", "CIB", "debit", "5037", "9014", 0)
    private val credit = Account(2, "كريديت كارد CIB", "CIB", "credit", "7900", null, 0)
    private val nbe = Account(3, "حساب البنك الأهلي", "NBE", "debit", "0495", "0495", 0)
    private val accounts = listOf(cib, credit, nbe)

    // رسالة أحمد الحقيقية اللي كشفت المشكلة: حساب جديد آخره 5335
    private val ahmedMsg =
        "تم تنفيذ تحويل لحظي من حسابكم 5335 بمبلغ 120.00 جم في 16:15 يوم 12/13/26 " +
            "رقم المعاملة d390c41c للمزيد أتصل ب 16990"

    @Test fun ahmedNewAccountMessageParsesUnknownLast4() {
        val parsed = SmsParser.parseAny(ahmedMsg)
        assertNotNull(parsed)
        assertEquals("5335", parsed!!.last4)
        assertEquals(12000L, parsed.amount)
        assertEquals("out", parsed.direction)
        assertEquals("2026-12-13", parsed.date) // MM/DD/YY بتتظبط
        assertEquals("16:15", parsed.time)
        assertEquals("d390c41c", parsed.reference)
        // الرقم مش معروف: مفيش توجيه تلقائي ومفيش افتراضي
        assertNull(SmsParser.resolveAccountId(parsed, accounts, ahmedMsg))
        assertTrue(!last4Taken("5335", accounts, emptyList()))
    }

    @Test fun permanentLinkRoutesFutureMessages() {
        val linked = listOf(LinkedDigit("5335", accountId = 1L))
        val parsed = SmsParser.parseAny(ahmedMsg)!!
        assertEquals(1L, SmsParser.resolveAccountId(parsed, accounts, ahmedMsg, linked))
        assertTrue(last4Taken("5335", accounts, linked))
        assertEquals(1L, accountOwningLast4("5335", accounts, linked)?.id)
    }

    @Test fun duplicateLast4BlockedAndOwnerFound() {
        // 5037 بتاع CIB و9014 بطاقته المرتبطة — إنشاء حساب بنفس الرقم ممنوع
        assertTrue(last4Taken("5037", accounts, emptyList()))
        assertTrue(last4Taken("9014", accounts, emptyList()))
        assertEquals(1L, accountOwningLast4("9014", accounts, emptyList())?.id)
        assertEquals(2L, accountOwningLast4("7900", accounts, emptyList())?.id)
        assertNull(accountOwningLast4("5335", accounts, emptyList()))
    }

    @Test fun groupingUnknownByLast4() {
        fun row(last4: String?, accountId: Long?) = SmsPreviewRow(
            raw = "x",
            parsed = ParsedSms(last4 ?: "", 1000, "SHOP", "2026-12-13", "", "out", ""),
            category = "أخرى", accountId = accountId, duplicate = false,
            unknownLast4 = last4
        )
        val rows = listOf(
            row("5335", null), row(null, 1L), row("5335", null),
            row("7777", null), row(null, null)
        )
        val groups = groupUnknownRows(rows)
        assertEquals(listOf(0, 2), groups["5335"])
        assertEquals(listOf(3), groups["7777"])
        assertEquals(2, groups.size)
    }

    @Test fun bankDictionarySuggestions() {
        val misr = suggestAccount("تم خصم 200 جنيه من حسابك 5335 لدى بنك مصر", "5335")
        assertEquals("Banque Misr", misr.bank)
        assertEquals("debit", misr.kind)
        assertEquals("حساب Banque Misr", misr.name)

        val vf = suggestAccount("Vodafone Cash: تم تحويل 100 جنيه من محفظتك 1234", "1234")
        assertEquals("wallet", vf.kind)
        assertEquals("Vodafone Cash", vf.bank)

        val cibCredit = suggestAccount("Your CIB credit card ending 4321 was charged EGP 50", "4321")
        assertEquals("CIB", cibCredit.bank)
        assertEquals("credit", cibCredit.kind)

        // InstaPay وسيلة تحويل مش بنك، وتحويل لحظي لوحده ما يحددش نوع
        val instapay = suggestAccount("InstaPay: تم تنفيذ تحويل لحظي من حسابكم 5335 بمبلغ 120 جم", "5335")
        assertEquals("", instapay.bank)
        assertEquals("debit", instapay.kind)
        assertEquals("حساب •••• 5335", instapay.name)
    }

    @Test fun similarNameWarning() {
        assertEquals(1L, similarAccountName("حساب cib", accounts)?.id)
        assertEquals(3L, similarAccountName("حساب البنك الاهلي", accounts)?.id)
        assertNull(similarAccountName("حساب بنك مصر", accounts))
    }

    @Test fun openingBalanceFromCurrentBalance() {
        // رصيد حالي 1000 بعد صرف 120: الافتتاحي 1120 عشان الباقي يطلع 1000
        assertEquals(
            112000L,
            openingBalanceFor(100000L, listOf(12000L to "out"))
        )
        // دخل 500 وصرف 120 ورصيد حالي 1000: الافتتاحي 620
        assertEquals(
            62000L,
            openingBalanceFor(100000L, listOf(50000L to "in", 12000L to "out"))
        )
        // من غير رصيد حالي: صفر، ما بنخترعش
        assertEquals(0L, openingBalanceFor(null, listOf(12000L to "out")))
    }

    @Test fun importLinkedDigitsAndPendingBackwardCompatible() {
        val json = """
        {"app":"expense-tracker","version":2,"amountUnit":"piasters",
         "accounts":[{"id":1,"name":"حساب CIB","bank":"CIB","kind":"debit","last4":"5037",
                      "linkedCardLast4":"9014","openingBalance":0,"shortName":"CIB"}],
         "expenses":[],
         "linkedDigits":[{"last4":"5335","accountId":1},{"last4":"9999","accountId":42}],
         "pendingTransactions":[{"last4":"7777","amount":5000,"direction":"out",
           "category":"أخرى","note":"SHOP","date":"2026-12-13","time":"",
           "reference":"r9","rawSms":"raw text","createdAt":123}]}
        """.trimIndent()
        val data = parseImportJson(json)
        assertNotNull(data)
        // ربط بيشاور على حساب مش في الملف بيترمي
        assertEquals(listOf("5335"), data!!.linkedDigits.map { it.last4 })
        assertEquals(1, data.pending.size)
        assertEquals("7777", data.pending[0].last4)
        assertEquals("raw text", data.pending[0].rawSms)
    }
}
