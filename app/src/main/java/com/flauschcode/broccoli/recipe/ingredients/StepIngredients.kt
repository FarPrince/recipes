package com.flauschcode.broccoli.recipe.ingredients

import com.flauschcode.broccoli.recipe.sections.Section

/**
 * Finds the ingredients a step uses by looking for their names in the step's text.
 *
 * An ingredient's name is its text without amounts, units, notes in brackets or after a comma, and
 * words like "chopped". It matches as whole words, ignoring case and simple plurals, and may match
 * by its last words alone, so "extra virgin olive oil" is found in "heat the olive oil".
 * Where two ingredients share a word, the longer match wins: "olive oil" in the text hides "sesame oil".
 */
object StepIngredients {

    /** An ingredient a step uses, with where it sits in the ingredient list. */
    data class Hit(val section: Int, val index: Int, val ingredient: Ingredient)

    fun find(step: String, sections: List<Section<Ingredient>>, stepSection: String? = null): List<Hit> {
        val words = tokens(step)
        if (words.isEmpty()) return emptyList()

        class Found(val hit: Hit, val key: List<String>, val spans: List<IntRange>)
        val found = mutableListOf<Found>()
        sections.forEachIndexed { s, section ->
            section.items.forEachIndexed { i, ingredient ->
                // The longest of the name's endings that the step mentions.
                val best = names(ingredient.text).flatMap(::endings).sortedByDescending { it.size }
                    .firstNotNullOfOrNull { key -> occurrences(words, key).takeIf { it.isNotEmpty() }?.let { key to it } }
                if (best != null) found += Found(Hit(s, i, ingredient), best.first, best.second)
            }
        }

        val preferred = stepSection?.trim()?.lowercase()
        fun inPreferred(f: Found) = preferred != null && sections[f.hit.section].title?.trim()?.lowercase() == preferred
        return found.filter { f ->
            // Hidden by a longer match over the same words.
            val covered = f.spans.all { span -> found.any { o -> o !== f && o.key.size > f.key.size && o.spans.any { span.first >= it.first && span.last <= it.last } } }
            // The same name in the step's own section wins over other sections.
            val elsewhere = !inPreferred(f) && found.any { o -> o !== f && o.key == f.key && inPreferred(o) }
            !covered && !elsewhere
        }.map { it.hit }
    }

    /** The names an ingredient line can go by: "salt and pepper" is both "salt" and "pepper". */
    internal fun names(text: String): List<List<String>> {
        val core = text
            .replace(BRACKETED, " ")
            .split(',', ';').first()
        // "aubergine/eggplant" goes by either word, and by the whole phrase so "chili/sambar powder" outranks "chili".
        val parts = core.split(ALTERNATIVES).flatMap { if ('/' in it) it.split('/') + it else listOf(it) }
        return parts.mapNotNull { part ->
            var t = tokens(part)
            while (t.size > 1 && t.first() in LEADING) t = t.drop(1)
            while (t.size > 1 && t.last() in DESCRIPTIVE) t = t.dropLast(1)
            t.takeIf { it.isNotEmpty() && it.last() !in DESCRIPTIVE && it.last() !in MEASURES }
        }.distinct()
    }

    private fun endings(name: List<String>): List<List<String>> = name.indices.map { name.subList(it, name.size) }

    private fun occurrences(words: List<String>, key: List<String>): List<IntRange> =
        (0..words.size - key.size).filter { start -> key.indices.all { words[start + it] == key[it] } }.map { it until it + key.size }

    internal fun tokens(text: String): List<String> =
        WORD.findAll(text.lowercase()).map { singular(it.value.removeSuffix("'s").removeSuffix("’s")) }.toList()

    /** Folds simple plurals so "eggs" meets "egg", "tomatoes" meets "tomato" and "berries" meets "berry". */
    internal fun singular(word: String): String {
        IRREGULAR[word]?.let { return it }
        var w = word
        if (w.length > 3) w = when {
            w.endsWith("ies") -> w.dropLast(2)
            w.endsWith("oes") || w.endsWith("ches") || w.endsWith("shes") || w.endsWith("sses") || w.endsWith("xes") || w.endsWith("zes") -> w.dropLast(2)
            w.endsWith("s") && !w.endsWith("ss") && !w.endsWith("us") && !w.endsWith("is") -> w.dropLast(1)
            else -> w
        }
        return when {
            w.endsWith("ie") -> w.dropLast(1)
            w.length > 2 && w.endsWith("y") -> w.dropLast(1) + "i"
            else -> w
        }
    }

    private val IRREGULAR = mapOf("leaves" to "leaf", "loaves" to "loaf", "halves" to "half", "knives" to "knife")
    private val WORD = Regex("\\p{L}+")
    private val BRACKETED = Regex("\\([^)]*\\)|\\[[^]]*]")
    private val ALTERNATIVES = Regex("\\s+(?:and|or|&|und|oder)\\s+", RegexOption.IGNORE_CASE)

    private fun set(vararg words: String) = words.map(::singular).toSet()

    /** Units and filler that come before a name. */
    private val LEADING = set(
        "g", "gr", "gram", "grams", "kg", "mg", "ml", "l", "dl", "cl", "liter", "litre", "liters", "litres",
        "cup", "cups", "c", "tbsp", "tbs", "tb", "tablespoon", "tablespoons", "tsp", "ts", "teaspoon", "teaspoons",
        "oz", "ounce", "ounces", "lb", "lbs", "pound", "pounds", "pinch", "pinches", "dash", "dashes",
        "clove", "cloves", "can", "cans", "tin", "tins", "jar", "package", "packages", "pkg", "packet", "stick", "sticks",
        "slice", "slices", "piece", "pieces", "bunch", "bunches", "handful", "sprig", "sprigs", "head", "heads",
        "quart", "quarts", "pint", "pints", "drop", "drops", "x", "of", "a", "an", "the",
        "el", "tl", "prise", "stück", "bund", "becher", "päckchen", "dose", "msp", "etwas",
    )

    /** Leading words that can't be an ingredient on their own; "cloves" or "a can of" can be. */
    private val MEASURES = LEADING - set("clove", "cloves", "stick", "sticks", "slice", "slices", "head", "heads", "drop", "drops", "jar", "can", "cans", "tin", "tins")

    /** Words that describe an ingredient rather than name it. */
    private val DESCRIPTIVE = set(
        "chopped", "diced", "minced", "sliced", "grated", "shredded", "softened", "melted", "divided", "optional",
        "beaten", "peeled", "crushed", "cubed", "halved", "quartered", "rinsed", "drained", "sifted", "toasted",
        "large", "small", "medium", "fresh", "freshly", "finely", "roughly", "to", "taste", "for", "serving",
        "garnish", "needed", "more", "about", "plus", "extra", "room", "temperature", "cold", "warm", "hot",
    )
}
