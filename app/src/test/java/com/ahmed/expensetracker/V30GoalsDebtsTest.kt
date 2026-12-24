package com.ahmed.expensetracker

import com.ahmed.expensetracker.data.DebtItem
import com.ahmed.expensetracker.data.SavingsGoal
import com.ahmed.expensetracker.data.parseImportJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V30GoalsDebtsTest {

    @Test
    fun savingsGoalProgressAndRemainingComputeCorrectly() {
        val goal = SavingsGoal(name = "صندوق الطوارئ", targetAmount = 3_000_000L, savedAmount = 1_500_000L)
        assertEquals(0.5f, goal.progress, 0.001f)
        assertEquals(1_500_000L, goal.remainingAmount)
        assertFalse(goal.isCompleted)

        val done = goal.copy(savedAmount = 3_500_000L)
        assertEquals(1.0f, done.progress, 0.001f)
        assertEquals(0L, done.remainingAmount)
        assertTrue(done.isCompleted)
    }

    @Test
    fun jsonImportParsesGoalsAndDebtsAndStaysBackwardCompatible() {
        val json = """
            {
              "app": "expense-tracker",
              "version": 2,
              "accounts": [{"id": 1, "name": "CIB", "bank": "CIB", "kind": "debit", "last4": "5037", "openingBalance": 100000}],
              "savingsGoals": [{"name": "سفر", "targetAmount": 2000000, "savedAmount": 500000, "icon": "✈️"}],
              "debts": [{"personName": "كريم", "amount": 150000, "kind": "lent", "settled": false}]
            }
        """.trimIndent()
        val parsed = parseImportJson(json)
        assertNotNull(parsed)
        assertEquals(1, parsed!!.savingsGoals.size)
        assertEquals("سفر", parsed.savingsGoals.first().name)
        assertEquals(500_000L, parsed.savingsGoals.first().savedAmount)
        assertEquals(1, parsed.debts.size)
        assertTrue(parsed.debts.first().isLent)
        assertEquals(DebtItem(personName = "كريم", amount = 150_000L, kind = "lent").personName, parsed.debts.first().personName)
    }
}
