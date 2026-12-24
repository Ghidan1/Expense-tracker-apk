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
    fun deduplicatesTitleWhenBodyAlreadyContainsIt() {
        assertEquals(
            "CIB: EGP 100.00 charged",
            BankNotificationListener.buildNotificationText("CIB", "CIB: EGP 100.00 charged")
        )
    }
}
