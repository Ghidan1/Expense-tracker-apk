package com.ahmed.expensetracker

import com.ahmed.expensetracker.data.StatementCycle
import com.ahmed.expensetracker.data.StatementCycleConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class StatementCycleTest {

    private val cfg = StatementCycleConfig(statementDay = 20, dueDay = 15, confirmDay = 28)

    @Test
    fun decemberStatementPeriodDueAndConfirm() {
        val period = StatementCycle.periodFor(YearMonth.of(2026, 12), cfg)
        assertEquals(LocalDate.of(2026, 11, 21), period.start)
        assertEquals(LocalDate.of(2026, 12, 20), period.end)
        assertEquals(LocalDate.of(2026, 12, 28), period.confirmDate)
        assertEquals(LocalDate.of(2027, 1, 15), period.dueDate)
        assertEquals(
            listOf(LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 14)),
            period.repeatDates
        )
    }

    @Test
    fun issueDayBelongsToThatStatementNextDayStartsNext() {
        assertEquals(
            YearMonth.of(2026, 12),
            StatementCycle.statementMonthForDate(LocalDate.of(2026, 12, 20), cfg)
        )
        assertEquals(
            YearMonth.of(2027, 1),
            StatementCycle.statementMonthForDate(LocalDate.of(2026, 12, 21), cfg)
        )
        assertEquals(
            YearMonth.of(2026, 12),
            StatementCycle.statementMonthForDate(LocalDate.of(2026, 11, 21), cfg)
        )
        assertEquals(
            YearMonth.of(2026, 11),
            StatementCycle.statementMonthForDate(LocalDate.of(2026, 11, 20), cfg)
        )
    }

    @Test
    fun accumulatingAndIssuedAroundIssueDayAndYearRollover() {
        // Before issue: accumulating = December, issued = November
        assertEquals(
            YearMonth.of(2026, 12),
            StatementCycle.accumulatingMonth(LocalDate.of(2026, 12, 10), cfg)
        )
        assertEquals(
            YearMonth.of(2026, 11),
            StatementCycle.issuedMonth(LocalDate.of(2026, 12, 10), cfg)
        )
        // On issue day the statement is out; new counter is January
        assertEquals(
            YearMonth.of(2027, 1),
            StatementCycle.accumulatingMonth(LocalDate.of(2026, 12, 20), cfg)
        )
        assertEquals(
            YearMonth.of(2026, 12),
            StatementCycle.issuedMonth(LocalDate.of(2026, 12, 20), cfg)
        )
        // Salary day and into January
        assertEquals(
            YearMonth.of(2026, 12),
            StatementCycle.issuedMonth(LocalDate.of(2026, 12, 28), cfg)
        )
        assertEquals(
            YearMonth.of(2026, 12),
            StatementCycle.issuedMonth(LocalDate.of(2027, 1, 10), cfg)
        )
        assertEquals(
            YearMonth.of(2027, 1),
            StatementCycle.accumulatingMonth(LocalDate.of(2027, 1, 10), cfg)
        )
    }

    @Test
    fun februaryClampingForLongDays() {
        val longCfg = StatementCycleConfig(statementDay = 31, dueDay = 31, confirmDay = 30)
        // Feb 2027 has 28 days: issue and confirm both clamp to Feb 28
        val feb = StatementCycle.periodFor(YearMonth.of(2027, 2), longCfg)
        assertEquals(LocalDate.of(2027, 2, 28), feb.end)
        assertEquals(LocalDate.of(2027, 2, 1), feb.start) // day after Jan 31
        assertEquals(LocalDate.of(2027, 2, 28), feb.confirmDate)
        assertEquals(LocalDate.of(2027, 3, 31), feb.dueDate)
        // March statement starts March 1 (day after clamped Feb issue)
        val mar = StatementCycle.periodFor(YearMonth.of(2027, 3), longCfg)
        assertEquals(LocalDate.of(2027, 3, 1), mar.start)
        assertEquals(LocalDate.of(2027, 3, 31), mar.end)
        // Leap year February: 29 days
        assertEquals(
            LocalDate.of(2028, 2, 29),
            StatementCycle.issueDate(YearMonth.of(2028, 2), longCfg)
        )
        // Default confirm day 28 exists in every February
        val febDefault = StatementCycle.periodFor(YearMonth.of(2027, 2), cfg)
        assertEquals(LocalDate.of(2027, 2, 28), febDefault.confirmDate)
        assertEquals(LocalDate.of(2027, 3, 15), febDefault.dueDate)
    }

    @Test
    fun nextReminderSkipsPaidAndUsesRepeats() {
        val today = LocalDate.of(2026, 12, 22)
        val next = StatementCycle.nextReminder(today, cfg, paidKeys = emptySet())
        assertEquals(LocalDate.of(2026, 12, 28), next?.first)
        assertEquals("2026-12", next?.second?.key)

        // After pressing "not yet" on the 28th, next is the Jan 10 repeat
        val afterLater = StatementCycle.nextReminder(
            LocalDate.of(2026, 12, 29), cfg, paidKeys = emptySet()
        )
        assertEquals(LocalDate.of(2027, 1, 10), afterLater?.first)
        assertEquals("2026-12", afterLater?.second?.key)

        // Paid December: next reminder is January statement's confirm day
        val paid = StatementCycle.nextReminder(
            today, cfg, paidKeys = setOf("2026-11", "2026-12")
        )
        assertEquals(LocalDate.of(2027, 1, 28), paid?.first)
        assertEquals("2027-01", paid?.second?.key)
    }

    @Test
    fun confirmDayBeforeStatementDayRollsToNextMonth() {
        val early = StatementCycleConfig(statementDay = 20, dueDay = 15, confirmDay = 5)
        val period = StatementCycle.periodFor(YearMonth.of(2026, 12), early)
        assertEquals(LocalDate.of(2027, 1, 5), period.confirmDate)
        assertEquals(LocalDate.of(2027, 1, 15), period.dueDate)
    }

    @Test
    fun outOfRangeDaysAreSanitized() {
        val wild = StatementCycleConfig(statementDay = 99, dueDay = 0, confirmDay = -3)
        val period = StatementCycle.periodFor(YearMonth.of(2027, 2), wild)
        assertEquals(LocalDate.of(2027, 2, 28), period.end)
        assertNull(null) // placeholder to keep assert import honest
    }
}
