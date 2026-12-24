package com.ahmed.expensetracker

import com.ahmed.expensetracker.work.BankNotificationListener
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class V31NotificationCaptureTest {

    @Test
    fun capturesValidBankNotificationAndIgnoresRegularChat() {
        val bankText = BankNotificationListener.buildNotificationText(
            "CIB",
            "Your card ending with#7900 was charged EGP 240.00 at Talabat on 24/12/2026"
        )
        val parsed = BankNotificationListener.extractBankNotification(bankText)
        assertNotNull(parsed)
        assertEquals("7900", parsed!!.last4)
        assertEquals(24_000L, parsed.amount)
        assertEquals("out", parsed.direction)

        // Regular chat message with a number but no bank card pattern must be ignored
        val chatText = BankNotificationListener.buildNotificationText(
            "Ahmed",
            "Hey, can we meet at 5pm? Bring 200 EGP"
        )
        assertNull(BankNotificationListener.extractBankNotification(chatText))
    }

    @Test
    fun capturesCibIpnInwardAccountWithMultipleAsterisks() {
        val cibSms = "Kindly note your account ********5037 was credited with IPN Inward with amount EGP 10.00 on 24-12-2026 at 18:18 from AHMED GHIDAN with reference ae069726 For more information, please contact 19666."
        val parsed = BankNotificationListener.extractBankNotification(cibSms)
        assertNotNull(parsed)
        assertEquals("5037", parsed!!.last4)
        assertEquals(1_000L, parsed.amount)
        assertEquals("in", parsed.direction)
        assertEquals("2026-12-24", parsed.date)
        assertEquals("18:18", parsed.time)
        assertEquals("ae069726", parsed.reference)
        assertEquals("AHMED GHIDAN", parsed.merchant)
    }

    @Test
    fun deduplicatesTitleWhenBodyAlreadyContainsIt() {
        assertEquals(
            "CIB: EGP 100.00 charged",
            BankNotificationListener.buildNotificationText("CIB", "CIB: EGP 100.00 charged")
        )
    }
}
