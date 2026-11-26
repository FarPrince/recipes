package com.flauschcode.broccoli.recipe.sections

/**
 * Recipes made before section headers existed often group lines anyway, with a plain title line such as
 * "For marination:", "For the breadsticks", or a short title after a blank line ("Manchurian sauce").
 * This turns such lines into `# ` headers. It is only applied to recipes restored from the old formats,
 * and it is deliberately conservative: a line is only a header when something besides its shortness says so.
 */
object LegacySectionDetector {

    private val SENTENCE_END = Regex("""[.!?…]\s*$""")
    private val STARTS_WITH_QUANTITY = Regex("""^\s*[\d½⅓⅔¼¾⅕⅖⅗⅘⅙⅚⅛⅜⅝⅞]""")
    private val NUMBERED_STEP = Regex("""^\s*\d+\s*[.)]""")
    private val LIST_MARK = Regex("""^\s*[-*•]""")
    private val DIGIT = Regex("""\d""")

    fun ingredients(text: String?): String = convert(text, ingredients = true)

    fun directions(text: String?): String = convert(text, ingredients = false)

    private fun convert(text: String?, ingredients: Boolean): String {
        if (text.isNullOrEmpty()) return text ?: ""
        val lines = text.split('\n')
        val trimmed = lines.map { it.trim() }
        val hasBlocks = trimmed.withIndex().any { (i, l) -> l.isEmpty() && i > 0 && i < trimmed.lastIndex && trimmed[i - 1].isNotEmpty() }
        val lastContent = trimmed.indexOfLast { it.isNotEmpty() }
        return lines.mapIndexed { i, raw ->
            val line = trimmed[i]
            val next = trimmed.getOrNull(i + 1).orEmpty()
            val previousBlank = i == 0 || trimmed[i - 1].isEmpty()
            if (line.isEmpty() || i >= lastContent || next.isEmpty() || RecipeSections.isHeader(line)) raw
            else if (isHeader(line, ingredients, previousBlank, hasBlocks)) RecipeSections.header(line.removeSuffix(":"))
            else raw
        }.joinToString("\n")
    }

    private fun isHeader(line: String, ingredients: Boolean, previousBlank: Boolean, hasBlocks: Boolean): Boolean {
        if (NUMBERED_STEP.containsMatchIn(line) || LIST_MARK.containsMatchIn(line)) return false
        if (ingredients && STARTS_WITH_QUANTITY.containsMatchIn(line)) return false
        val words = line.split(Regex("""\s+""")).size
        val hasDigit = DIGIT.containsMatchIn(line)

        // "For marination:" / "Sauce:"
        if (line.endsWith(":") && !hasDigit && words <= 6) return true
        // "For the breadsticks", "For masala" (ingredient lists only; in directions this reads like a step)
        if (ingredients && line.startsWith("For ", ignoreCase = true) && !hasDigit && words <= 5) return true
        // "DOUGH" (how the old importer flattened HowToSection names)
        if (!hasDigit && words <= 6 && line.any { it.isLetter() } && line.none { it.isLowerCase() } && line.count { it.isLetter() } >= 3) return true
        // A short title opening a block that blank lines set apart: "Manchurian sauce", "Solution A (Makes 25 servings)"
        if (hasBlocks && previousBlank && words <= 10 && !SENTENCE_END.containsMatchIn(line) && !line.contains(": ")) return true
        return false
    }
}
