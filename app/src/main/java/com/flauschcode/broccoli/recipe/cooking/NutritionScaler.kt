package com.flauschcode.broccoli.recipe.cooking

import java.math.BigDecimal
import java.math.RoundingMode

/** Multiplies every number in free-text nutrition info ("Calories: 450 kcal, Protein 12.5 g"), e.g. per serving to the whole recipe. */
object NutritionScaler {

    private val NUMBER = Regex("""(?<![\w.,])(\d+(?:[.,]\d+)?)(?![\d])""")

    private val SERVING_LINE = Regex("""^\s*(?:serving(?:s| size)?\s*:.*|per serving\s*:?\s*)$""", RegexOption.IGNORE_CASE)

    /** Drops lines like "Serving: 1 serving" or "Per serving:" that stop making sense once multiplied. */
    fun withoutServingLines(text: String): String = text.lines().filterNot { SERVING_LINE.matches(it) }.joinToString("\n").trim()

    fun scale(text: String, factor: Float): String {
        if (factor == 1f || text.isBlank()) return text
        return NUMBER.replace(text) { m ->
            val raw = m.groupValues[1]
            val comma = raw.contains(',')
            val value = raw.replace(',', '.').toBigDecimalOrNull() ?: return@replace raw
            val scaled = value.multiply(BigDecimal(factor.toDouble()))
            val rounded = if (scaled >= BigDecimal.TEN) scaled.setScale(0, RoundingMode.HALF_UP) else scaled.setScale(1, RoundingMode.HALF_UP)
            val out = rounded.stripTrailingZeros().toPlainString()
            if (comma) out.replace('.', ',') else out
        }
    }
}
