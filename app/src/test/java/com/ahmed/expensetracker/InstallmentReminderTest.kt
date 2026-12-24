package com.ahmed.expensetracker

import com.ahmed.expensetracker.work.InstallmentReminderWorker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class InstallmentReminderTest {

    @Test
    fun windowMatchesTodayThroughTwoDaysAhead() {
        val today = LocalDate.of(2026, 12, 24)
        assertFalse(InstallmentReminderWorker.isInstallmentDueInWindow(today.minusDays(1), today))
        assertTrue(InstallmentReminderWorker.isInstallmentDueInWindow(today, today))
        assertTrue(InstallmentReminderWorker.isInstallmentDueInWindow(today.plusDays(1), today))
        assertTrue(InstallmentReminderWorker.isInstallmentDueInWindow(today.plusDays(2), today))
        assertFalse(InstallmentReminderWorker.isInstallmentDueInWindow(today.plusDays(3), today))
    }

    @Test
    fun pruneNotifiedKeysDropsPastAndMalformedEntries() {
        val today = LocalDate.of(2026, 12, 24)
        val keys = setOf(
            InstallmentReminderWorker.reminderKey(1L, today.minusDays(1)),
            InstallmentReminderWorker.reminderKey(2L, today),
            InstallmentReminderWorker.reminderKey(3L, today.plusDays(2)),
            "bad-key"
        )
        val pruned = InstallmentReminderWorker.pruneNotifiedKeys(keys, today)
        assertEquals(
            setOf("2:2026-12-24", "3:2026-12-26"),
            pruned
        )
    }
}
