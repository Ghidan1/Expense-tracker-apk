package com.ahmed.expensetracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateVersionTest {
    @Test
    fun newerVersionWins() {
        assertTrue(compareVersions("2.6.0", "2.5.0") > 0)
        assertTrue(compareVersions("v2.6.1", "2.6.0") > 0)
        assertTrue(compareVersions("3.0", "2.9.9") > 0)
    }

    @Test
    fun equalAndOlderVersions() {
        assertEquals(0, compareVersions("2.6.0", "2.6"))
        assertTrue(compareVersions("2.5.9", "2.6.0") < 0)
    }
}
