package com.example.bloom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeOrderTest {
    @Test
    fun savedThemePositionsDoNotMove() {
        // Le thème choisi est enregistré par position : les 4 premiers ne doivent jamais bouger.
        assertEquals(
            listOf("preset_graphite", "preset_nordic_night", "preset_sand", "preset_arctic"),
            AvailableThemes.take(4).map { it.id }
        )
        assertEquals(BasePresetThemes.size + ExtraPresetThemes.size, AvailableThemes.size)
    }

    @Test
    fun themeIdsAndNamesAreUnique() {
        val all = BasePresetThemes + ExtraPresetThemes
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertEquals(all.size, all.map { it.name }.toSet().size)
        assertTrue(all.none { it.isCustom })
    }
}
