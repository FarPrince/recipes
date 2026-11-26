package com.flauschcode.broccoli.recipe.sections

import com.flauschcode.broccoli.recipe.directions.Direction
import com.flauschcode.broccoli.recipe.ingredients.Ingredient
import com.flauschcode.broccoli.recipe.ingredients.IngredientBuilder

/**
 * Ingredients and directions are stored as newline separated text. A line that starts with one to three `#`
 * followed by whitespace is a section header (`# Dough`), everything else is an item. This keeps the database
 * schema and full text search untouched and degrades to readable text everywhere else.
 */
sealed interface RecipeLine {
    data class Header(val title: String) : RecipeLine
    data class IngredientItem(val ingredient: Ingredient, val section: String?) : RecipeLine
    data class Step(val direction: Direction, val section: String?) : RecipeLine
}

data class Section<T>(val title: String?, val items: List<T>)

object RecipeSections {

    private val HEADER = Regex("""^\s*#{1,3}\s+(.+?)\s*$""")
    private val STEP_NUMBER = Regex("""^\s*(\d+\.)(?!$)""")

    /** The header title of [line], or null if it is not a header. */
    @JvmStatic
    fun headerTitle(line: String): String? = HEADER.find(line)?.groupValues?.get(1)?.trimEnd(':')?.trim()?.takeIf { it.isNotEmpty() }

    @JvmStatic
    fun isHeader(line: String): Boolean = headerTitle(line) != null

    /** The stored form of a header. */
    @JvmStatic
    fun header(title: String): String = "# " + title.trim().trimEnd(':').trim()

    @JvmStatic
    fun ingredientLines(text: String?): List<RecipeLine> {
        if (text == null) return emptyList()
        var section: String? = null
        return text.split('\n').mapNotNull { raw ->
            headerTitle(raw)?.let { section = it; return@mapNotNull RecipeLine.Header(it) }
            IngredientBuilder.parse(raw)?.let { RecipeLine.IngredientItem(it, section) }
        }
    }

    /** Steps are numbered across sections, so step 4 is still step 4 when it is the first step of "Sauce". */
    @JvmStatic
    fun directionLines(text: String?): List<RecipeLine> {
        if (text == null) return emptyList()
        var section: String? = null
        var position = 0
        return text.split('\n').mapNotNull { raw ->
            headerTitle(raw)?.let { section = it; return@mapNotNull RecipeLine.Header(it) }
            val line = raw.replaceFirst(STEP_NUMBER, "").trim()
            if (line.isEmpty()) null else RecipeLine.Step(Direction(++position, line), section)
        }
    }

    @JvmStatic
    fun ingredientSections(text: String?): List<Section<Ingredient>> =
        group(ingredientLines(text)) { (it as RecipeLine.IngredientItem).ingredient }

    @JvmStatic
    fun directionSections(text: String?): List<Section<Direction>> =
        group(directionLines(text)) { (it as RecipeLine.Step).direction }

    private fun <T> group(lines: List<RecipeLine>, item: (RecipeLine) -> T): List<Section<T>> {
        val out = mutableListOf<Section<T>>()
        var title: String? = null
        var items = mutableListOf<T>()
        fun flush() { if (items.isNotEmpty() || title != null) out += Section(title, items) }
        for (line in lines) {
            if (line is RecipeLine.Header) { flush(); title = line.title; items = mutableListOf() } else items += item(line)
        }
        flush()
        // A header with nothing under it (e.g. a trailing one) is dropped.
        return out.filter { it.items.isNotEmpty() }
    }

    /** True if the text has at least one header. */
    @JvmStatic
    fun hasSections(text: String?): Boolean = text?.split('\n')?.any(::isHeader) == true
}
