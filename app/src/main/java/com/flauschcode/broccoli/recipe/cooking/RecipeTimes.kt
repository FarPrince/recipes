package com.flauschcode.broccoli.recipe.cooking

/** Reads a recipe's free-text time ("40m", "1h 15m", "2:35", "30 min", "35") as minutes. */
object RecipeTimes {

    private val CLOCK = Regex("""^\s*(\d{1,2}):(\d{2})\s*$""")
    private val BARE = Regex("""^\s*(\d+)\s*$""")

    /** The total of every time in the text, or null when it has none. A bare number counts as minutes. */
    fun minutes(text: String?): Int? {
        if (text.isNullOrBlank()) return null
        CLOCK.matchEntire(text)?.let { m -> return m.groupValues[1].toInt() * 60 + m.groupValues[2].toInt() }
        BARE.matchEntire(text)?.let { m -> return m.groupValues[1].toInt() }
        val found = StepDurations.find(text)
        if (found.isEmpty()) return null
        return Math.round(found.sumOf { it.seconds } / 60.0).toInt()
    }
}
