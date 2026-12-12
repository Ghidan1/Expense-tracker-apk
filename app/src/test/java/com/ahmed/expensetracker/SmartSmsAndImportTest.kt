package com.ahmed.expensetracker

import com.ahmed.expensetracker.data.Account
import com.ahmed.expensetracker.data.SmsParser
import com.ahmed.expensetracker.data.parseImportJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** توجيه رسايل SMS للحسابات + إنشاء الحسابات من ملف الاستيراد. */
class SmartSmsAndImportTest {

    private val cib = Account(1, "حساب CIB", "CIB", "debit", "5037", "9014", 0)
    private val credit = Account(2, "كريديت كارد CIB", "CIB", "credit", "7900", null, 0)
    private val nbe = Account(3, "حساب البنك الأهلي", "NBE", "debit", "0495", "0495", 0)
    private val qnb = Account(7, "حساب QNB", "QNB", "debit", "1234", "5678", 0)
    private val accounts = listOf(cib, credit, nbe, qnb)

    private fun route(raw: String): Long? {
        val parsed = SmsParser.parseAny(raw)
        assertNotNull("should parse: $raw", parsed)
        return SmsParser.resolveAccountId(parsed!!, accounts, raw)
    }

    @Test fun creditByLast4() {
        assertEquals(2L, route("Your credit card ending with#7900 was charged for EGP 120.00 at PAYMOB-swvl on 19/11/26 at 08:24. Ref: 5cc4cc02"))
    }

    @Test fun cibByLinkedCardAndByAccountLast4() {
        assertEquals(1L, route("تم خصم مبلغ 250.00 جنيه من بطاقة رقم 9014 عند التاجر AMAZON يوم 01/12/2026"))
        assertEquals(1L, route("IPN Outward EGP 160.00 from account ending 5037 Ref: abc12345"))
    }

    @Test fun nbeByLast4() {
        assertEquals(3L, route("تم خصم 500 جنيه من البطاقة المنتهية بـ 0495 عند كارفور"))
    }

    @Test fun userAddedAccountRoutesByLast4AndLinked() {
        assertEquals(7L, route("Your card ending 1234 was charged EGP 75.50 at NOON on 02/12/2026"))
        assertEquals(7L, route("تم سحب 1000 جنيه ببطاقة رقم 5678"))
    }

    @Test fun unknownCardNeedsManualPick() {
        assertNull(route("Your card ending 9999 was charged EGP 50.00 at SHOP on 02/12/2026"))
    }

    @Test fun noCardDigitsStillParsesAndNeedsManualPick() {
        val parsed = SmsParser.parseAny("تم خصم مبلغ 300 جنيه عند التاجر كارفور يوم 01/12/2026")
        assertNotNull(parsed)
        assertEquals(30000L, parsed!!.amount)
        assertNull(SmsParser.resolveAccountId(parsed, accounts, "تم خصم مبلغ 300 جنيه عند التاجر كارفور يوم 01/12/2026"))
    }

    @Test fun ambiguousLast4NeedsManualPick() {
        val twin = Account(9, "حساب تاني", "X", "debit", "1234", null, 0)
        val raw = "Your card ending 1234 was charged EGP 10.00 at SHOP"
        val parsed = SmsParser.parseAny(raw)!!
        assertNull(SmsParser.resolveAccountId(parsed, accounts + twin, raw))
    }

    @Test fun digitsInMessageRouteWhenNoCardPattern() {
        // مفيش نمط بطاقة مقروء، بس أرقام الحساب ظاهرة في النص
        assertEquals(7L, route("خصم 200 جنيه من حسابك 1234 لدى QNB"))
    }

    @Test fun inwardDirection() {
        val parsed = SmsParser.parseAny("IPN Inward EGP 1000.00 to account ending 5037 Ref: zz112233")!!
        assertEquals("in", parsed.direction)
        assertEquals(1L, SmsParser.resolveAccountId(parsed, accounts, ""))
    }

    @Test fun importCreatesUserAccountsWithIdsPreserved() {
        val json = """
        {"app":"expense-tracker","version":2,"amountUnit":"piasters",
         "accounts":[
           {"id":7,"name":"حساب QNB","bank":"QNB","kind":"debit","last4":"1234","linkedCardLast4":"5678","openingBalance":150000},
           {"id":8,"name":"كريديت QNB","bank":"QNB","kind":"credit","last4":"4321","linkedCardLast4":null,"openingBalance":999}
         ],
         "expenses":[
           {"accountId":7,"amount":2500,"direction":"out","category":"أكل وشرب","note":"كارفور","date":"2026-12-01","time":"","reference":"r1"},
           {"accountId":8,"amount":12000,"direction":"out","category":"تسوق","note":"نون","date":"2026-12-02","time":"","reference":""}
         ],
         "budgets":[{"accountId":7,"category":"أكل وشرب","monthlyLimit":200000}],
         "subscriptions":[],
         "installments":[{"accountId":8,"itemName":"موبايل","monthlyAmount":50000,"totalMonths":12,"monthsPaid":2,"firstInstallmentDate":"2026-11-15","note":""}],
         "merchantRules":[]}
        """.trimIndent()
        val data = parseImportJson(json)
        assertNotNull(data)
        assertEquals(listOf(7L, 8L), data!!.accounts.map { it.id })
        assertEquals("حساب QNB", data.accounts[0].name)
        assertEquals("5678", data.accounts[0].linkedCardLast4)
        assertEquals(150000L, data.accounts[0].openingBalance)
        // الكريديت ملوش رصيد افتتاحي أبدًا
        assertEquals(0L, data.accounts[1].openingBalance)
        assertTrue(data.accounts[1].isCredit)
        assertEquals(7L, data.expenses[0].accountId)
        assertEquals(8L, data.installments[0].accountId)
        assertEquals(7L, data.budgets[0].accountId)
    }

    @Test fun importV1DecimalAmountsAndSynthesizedAccounts() {
        // ملف v1 من غير قسم حسابات: الحسابات المذكورة في البيانات بتتنشأ بديلة
        val json = """
        {"app":"expense-tracker","version":1,
         "expenses":[{"accountId":1,"amount":120.50,"direction":"out","category":"مواصلات","note":"أوبر","date":"2026-11-19"}],
         "installments":[{"accountId":2,"itemName":"لابتوب","monthlyAmount":1000.0,"totalMonths":10,"monthsPaid":1,"firstInstallmentDate":"2026-11-01"}]}
        """.trimIndent()
        val data = parseImportJson(json)
        assertNotNull(data)
        assertEquals(12050L, data!!.expenses[0].amount)
        assertEquals(setOf(1L, 2L), data.accounts.map { it.id }.toSet())
        // اللي عليه أقساط بيتنشأ كريديت، والباقي خصم
        assertEquals("credit", data.accounts.first { it.id == 2L }.kind)
        assertEquals("debit", data.accounts.first { it.id == 1L }.kind)
    }

    @Test fun importRejectsGarbageAndEmpty() {
        assertNull(parseImportJson("not json"))
        assertNull(parseImportJson("""{"app":"other","version":2}"""))
        assertNull(parseImportJson("""{"app":"expense-tracker","version":2,"accounts":[],"expenses":[]}"""))
    }
}
