package com.flauschcode.broccoli.recipe.cooking

/** Reads a recipe's free-text time ("40m", "1h 15m", "2:35", "30 min", "35") as minutes. */
object RecipeTimes {

    // Digit limits keep the arithmetic inside an Int; restored backups are not length-limited like the editor.
    private val CLOCK = Regex("""^\s*(\d{1,5}):(\d{2})\s*$""")
    private val BARE = Regex("""^\s*(\d{1,6})\s*$""")
    private val UNITS = Regex("""^\s*(?:(\d{1,4})\s*d)?\s*(?:(\d{1,5})\s*h)?\s*(?:(\d{1,6})\s*m(?:in)?)?\s*$""")

    /** Minutes when the whole text is one time ("2:35", "35", "1d 2h 15m"), otherwise null. */
    fun exactMinutes(text: String?): Int? {
        if (text.isNullOrBlank()) return null
        CLOCK.matchEntire(text)?.let { m -> return m.groupValues[1].toInt() * 60 + m.groupValues[2].toInt() }
        BARE.matchEntire(text)?.let { m -> return m.groupValues[1].toInt() }
        return UNITS.matchEntire(text)?.let { m ->
            val (days, hours, minutes) = m.destructured
            (days.toIntOrNull() ?: 0) * 1440 + (hours.toIntOrNull() ?: 0) * 60 + (minutes.toIntOrNull() ?: 0)
        }
    }

    /** The total of every time in the text, or null when it has none. A bare number counts as minutes. */
    fun minutes(text: String?): Int? {
        if (text.isNullOrBlank()) return null
        exactMinutes(text)?.let { return it }
        val found = StepDurations.find(text)
        if (found.isEmpty()) return null
        return Math.round(found.sumOf { it.seconds } / 60.0).toInt()
    }
}
