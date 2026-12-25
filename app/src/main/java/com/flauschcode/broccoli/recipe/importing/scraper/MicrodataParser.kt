package com.flauschcode.broccoli.recipe.importing.scraper

import com.flauschcode.broccoli.recipe.importing.DurationFormatter
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.time.Duration

/** Fallback for pages that describe the recipe with schema.org microdata (`itemprop`) instead of JSON-LD. */
internal class MicrodataParser {

    fun parse(document: Document, url: String): ScrapedRecipe? {
        val root = document.selectFirst("[itemscope][itemtype~=(?i)schema\\.org/Recipe]") ?: return null
        val tagged = props(root, "recipeIngredient").ifEmpty { props(root, "ingredients") }
        val ingredients = (untaggedListItems(tagged) ?: tagged.map { value(it) }.filter { it.isNotEmpty() }).map(Text::tidyIngredient)
        val directions = props(root, "recipeInstructions").flatMap { el ->
            val items = el.select("li")
            if (items.isNotEmpty()) items.map { it.text().trim() }
            else el.select("[itemprop=text]").map { it.text().trim() }.ifEmpty { listOf(value(el)) }
        }.filter { it.isNotEmpty() }
        if (ingredients.isEmpty() && directions.isEmpty()) return null
        return ScrapedRecipe(
            title = props(root, "name").firstOrNull()?.let(::value).orEmpty(),
            description = props(root, "description").firstOrNull()?.let(::value).orEmpty(),
            servings = props(root, "recipeYield").map(::value).firstOrNull { y -> y.any(Char::isDigit) }.orEmpty(),
            preparationTime = (props(root, "totalTime") + props(root, "cookTime")).firstNotNullOfOrNull { el ->
                try { Duration.parse(attrOrText(el)).takeIf { !it.isZero && !it.isNegative } } catch (e: Exception) { null }
            }?.let { DurationFormatter.format(it) }.orEmpty(),
            ingredients = ingredients,
            directions = directions,
            imageUrl = props(root, "image").firstOrNull()?.let { el ->
                listOf("abs:content", "abs:src", "abs:href", "abs:data-src").map { el.attr(it) }.firstOrNull { it.isNotEmpty() }
            },
            source = url,
        )
    }

    /**
     * Some hand-written cards tag only part of their ingredient list, so the lists that hold the tagged items are read
     * whole instead, with bold lines between the items as section headers. Null when that finds nothing more.
     */
    private fun untaggedListItems(tagged: List<Element>): List<String>? {
        val lists = tagged.mapNotNull { it.closest("ul, ol") }.distinct()
        if (lists.isEmpty()) return null
        val lines = lists.flatMap { list ->
            list.children().mapNotNull { child ->
                val text = Text.clean(child.text())
                when {
                    text.isEmpty() -> null
                    child.tagName() == "li" -> Text.stripBullet(text)
                    child.tagName() in setOf("b", "strong", "h3", "h4", "h5", "p", "span") -> Text.header(text)
                    else -> null
                }
            }
        }
        return lines.takeIf { l -> l.count { !it.startsWith("# ") } > tagged.size }
    }

    /** Properties of [root] itself, not of nested items such as a nested HowToStep or the author. */
    private fun props(root: Element, name: String): List<Element> =
        root.select("[itemprop~=(^|\\s)$name(\\s|$)]").filter { el -> el.parents().takeWhile { it != root }.none { it.hasAttr("itemscope") && it.attr("itemprop") != "recipeInstructions" } }

    private fun value(el: Element): String = Text.clean(attrOrText(el))

    private fun attrOrText(el: Element): String =
        el.attr("content").ifEmpty { el.attr("datetime") }.ifEmpty { el.text() }.trim()
}
