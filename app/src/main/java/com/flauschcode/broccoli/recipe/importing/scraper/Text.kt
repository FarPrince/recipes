package com.flauschcode.broccoli.recipe.importing.scraper

import com.flauschcode.broccoli.recipe.sections.RecipeSections
import org.jsoup.Jsoup
import org.jsoup.parser.Parser

internal object Text {

    /** Decodes entities and strips markup line by line, like the old `Html.fromHtml` did, without Android. */
    fun clean(text: String?): String {
        if (text.isNullOrEmpty()) return ""
        return text.split('\n').joinToString("\n") { line ->
            if (line.contains('<')) Jsoup.parseBodyFragment(line).text()
            else Parser.unescapeEntities(line, false).replace(' ', ' ').replace(Regex("\\s+"), " ").trim()
        }
    }

    fun header(title: String): String = RecipeSections.header(clean(title))

    private val GENERIC_TITLES = Regex(
        """^(ingredients?|zutaten|ingrédients|ingredientes|ingredienti|ingrediënten|ingredienser|directions?|instructions?|method|preparation|steps|zubereitung|anleitung|préparation|preparación|procedimento|bereiding)\s*:?$""",
        RegexOption.IGNORE_CASE,
    )

    /** A heading like "Ingredients" says nothing about sections. */
    fun isGenericTitle(title: String): Boolean = GENERIC_TITLES.matches(title.trim())

    private val HEADER_LIKE = Regex("""^[^\d]{1,60}:$""")

    /** Some sites put group names straight into recipeIngredient, e.g. "For the sauce:". */
    fun looksLikeInlineHeader(line: String): Boolean =
        HEADER_LIKE.matches(line.trim()) && line.trim().split(Regex("\\s+")).size <= 6

    fun normalize(text: String): String =
        java.text.Normalizer.normalize(text.lowercase(), java.text.Normalizer.Form.NFKD)
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    private fun tokens(text: String): Set<String> = normalize(text).split(' ').filter { it.isNotEmpty() }.toSet()

    /** Dice coefficient on word sets, or 1 when one text contains the other. */
    fun similarity(a: String, b: String): Double {
        val na = normalize(a); val nb = normalize(b)
        if (na.isEmpty() || nb.isEmpty()) return 0.0
        if (na == nb || na.contains(nb) || nb.contains(na)) return 1.0
        val ta = tokens(a); val tb = tokens(b)
        return 2.0 * ta.intersect(tb).size / (ta.size + tb.size)
    }
}
