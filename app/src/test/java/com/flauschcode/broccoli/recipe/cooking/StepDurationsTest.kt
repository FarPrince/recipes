package com.flauschcode.broccoli.recipe.cooking

import org.junit.Assert.assertEquals
import org.junit.Test

class StepDurationsTest {
    private fun secs(text: String) = StepDurations.find(text).map { it.seconds }

    @Test
    fun `simple times`() {
        assertEquals(listOf(300L), secs("Leave for 5 minutes"))
        assertEquals(listOf(600L), secs("Close lid, cook for 10 min"))
        assertEquals(listOf(3600L * 4), secs("Simmer 4 hours"))
        assertEquals(listOf(30L), secs("Blend for 30 seconds."))
    }

    @Test
    fun `ranges use the lower bound`() {
        assertEquals(listOf(60L), secs("Leave them undisturbed for 1 to 2 minutes so the coating stays on."))
        assertEquals(listOf(120L, 120L), secs("Sauté 2-3 minutes, then another 2–3 minutes"))
        assertEquals(listOf(15 * 60L), secs("Let it rest, covered, for 15–20 minutes"))
    }

    @Test
    fun `compound and fractional times`() {
        assertEquals(listOf(5400L), secs("Bake 1 hour 30 minutes"))
        assertEquals(listOf(5400L), secs("Bake for 1½ hours"))
        assertEquals(listOf(90L), secs("Microwave 1.5 min"))
    }

    @Test
    fun `ignores numbers that are not times`() {
        assertEquals(emptyList<Long>(), secs("Add 2 tbsp oil and 1 cup of water"))
        assertEquals(emptyList<Long>(), secs("Heat the oil to 365°F"))
        assertEquals(emptyList<Long>(), secs("Use 3 medium onions"))
        assertEquals(emptyList<Long>(), secs("Cut into 2 cm pieces"))
    }

    @Test
    fun formats() {
        assertEquals("4:05", StepDurations.format(245))
        assertEquals("1:00:00", StepDurations.format(3600))
        assertEquals("-0:07", StepDurations.format(-7))
    }
}
