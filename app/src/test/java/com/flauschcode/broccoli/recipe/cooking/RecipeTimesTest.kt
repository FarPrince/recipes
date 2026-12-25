package com.flauschcode.broccoli.recipe.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecipeTimesTest {
    @Test
    fun reads_the_ways_times_are_written() {
        assertEquals(25, RecipeTimes.minutes("25m"))
        assertEquals(30, RecipeTimes.minutes("30 min"))
        assertEquals(660, RecipeTimes.minutes("11h "))
        assertEquals(75, RecipeTimes.minutes("1h 15m"))
        assertEquals(155, RecipeTimes.minutes("2:35"))
        assertEquals(35, RecipeTimes.minutes("35"))
        assertEquals(7200, RecipeTimes.minutes("120:00"))
        assertEquals(3165, RecipeTimes.minutes("2d 4h 45m"))
        assertEquals(45, RecipeTimes.minutes("Prep 15 min, cook 30 minutes"))
    }

    @Test
    fun no_time_is_null() {
        assertNull(RecipeTimes.minutes(""))
        assertNull(RecipeTimes.minutes(null))
        assertNull(RecipeTimes.minutes("overnight"))
        assertNull(RecipeTimes.minutes("9999999999:00"))
        assertNull(RecipeTimes.minutes("9999999999"))
    }
}
