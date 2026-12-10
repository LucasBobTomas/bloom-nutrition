package com.example.bloom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AutoBackupManagerTest {
    private val today = LocalDate.of(2026, 12, 7)

    @Test
    fun dueWeekly() {
        assertTrue(AutoBackupManager.isDue(null, today))
        assertTrue(AutoBackupManager.isDue(today.minusDays(7), today))
        assertFalse(AutoBackupManager.isDue(today.minusDays(6), today))
        assertFalse(AutoBackupManager.isDue(today, today))
    }

    @Test
    fun keepsThreeNewest() {
        val names = listOf(
            "bloom_auto_2026-11-16.json", "bloom_auto_2026-12-07.json",
            "bloom_auto_2026-11-23.json", "bloom_auto_2026-11-30.json",
            "autre_fichier.json"
        )
        assertEquals(listOf("bloom_auto_2026-11-16.json"), AutoBackupManager.namesToPrune(names))
    }
}
