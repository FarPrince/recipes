package com.flauschcode.broccoli.recipe.cooking

/** A cooking time found in a step: where it is in the text, and how long a timer for it runs. */
data class StepDuration(val text: String, val seconds: Long, val range: IntRange)

/**
 * Finds times like "5 minutes", "1 to 2 min", "2–3 hours", "1 hour 30 minutes", "1½ hrs" or "30 sec" in a step.
 * For a range the timer uses the lower bound, so you can check on the food early and add time if it needs it.
 */
object StepDurations {

    private const val NUM = """\d+(?:[.,]\d+)?\s*[½¼¾⅓⅔]?|[½¼¾⅓⅔]"""
    private const val HOURS = """h|hrs?|hours?"""
    private const val MINUTES = """mins?|minutes?|m"""
    private const val SECONDS = """secs?|seconds?|s"""
    private val RANGE_SEP = """\s*(?:-|–|—|to|or)\s*"""

    private val PATTERN = Regex(
        """(?<![\w.,])($NUM)(?:$RANGE_SEP($NUM))?\s*($HOURS|$MINUTES|$SECONDS)\b""" +
            """(?:\s*(?:and\s+)?($NUM)\s*($MINUTES|$SECONDS)\b)?""",
        RegexOption.IGNORE_CASE,
    )

    fun find(text: String): List<StepDuration> = PATTERN.findAll(text).mapNotNull { m ->
        val (first, _, unit, extra, extraUnit) = m.destructured
        val value = number(first) ?: return@mapNotNull null
        var seconds = value * unitSeconds(unit)
        if (extra.isNotEmpty()) seconds += (number(extra) ?: 0.0) * unitSeconds(extraUnit)
        val total = Math.round(seconds)
        if (total <= 0 || total > 48 * 3600) null else StepDuration(m.value.trim(), total, m.range)
    }.toList()

    private fun unitSeconds(unit: String): Long = when (unit.lowercase()) {
        "h", "hr", "hrs", "hour", "hours" -> 3600
        "s", "sec", "secs", "second", "seconds" -> 1
        else -> 60
    }

    private fun number(raw: String): Double? {
        val t = raw.replace(" ", "")
        val fraction = when (t.lastOrNull()) { '½' -> 0.5; '¼' -> 0.25; '¾' -> 0.75; '⅓' -> 1 / 3.0; '⅔' -> 2 / 3.0; else -> null }
        val whole = if (fraction != null) t.dropLast(1) else t
        val base = if (whole.isEmpty()) 0.0 else whole.replace(',', '.').toDoubleOrNull() ?: return null
        return base + (fraction ?: 0.0)
    }

    /** "1:05:00", "4:30", "0:45" */
    fun format(seconds: Long): String {
        val s = kotlin.math.abs(seconds)
        val text = if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
        return if (seconds < 0) "-$text" else text
    }
}
