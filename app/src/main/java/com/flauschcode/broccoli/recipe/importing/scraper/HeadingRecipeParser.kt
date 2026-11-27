package com.flauschcode.broccoli.recipe.importing.scraper

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/**
 * The last resort, for pages with no structured data at all (cocktail sites, Wix and Blogger posts): finds an
 * "Ingredients" heading and a "Method" heading and reads the lists, table rows or paragraphs that follow each one.
 * Smaller headings in between become sections.
 */
internal class HeadingRecipeParser {

    private val ingredientTitle = Regex(
        """^(ingredients?|ingredient list|what you('ll)? need|zutaten|ingrédients|ingredientes|ingredienti|ingrediënten|ingredienser)\s*:?$""",
        RegexOption.IGNORE_CASE,
    )
    private val directionTitle = Regex(
        """^(directions?|instructions?|method|preparation|steps|how to make( it)?|how to prepare|zubereitung|anleitung|préparation|preparación|procedimento|bereiding|werkwijze)\s*:?$""",
        RegexOption.IGNORE_CASE,
    )
    private val endTitle = Regex(
        """^((recipe\s+)?notes?|tips?|nutrition.*|video|comments?.*|related.*|you (may|might) also like.*|share.*|faqs?|storage.*|serving suggestions?|flavou?r profile|reviews?|leave a (reply|comment).*)\s*:?$""",
        RegexOption.IGNORE_CASE,
    )
    private val headingTags = setOf("h1", "h2", "h3", "h4", "h5", "h6")
    private val structural = setOf("p", "div", "li", "ul", "ol", "table", "tr", "section", "article") + headingTags

    fun parse(document: Document, url: String): ScrapedRecipe? {
        val root = document.body()?.clone() ?: return null
        root.select("script, style, noscript, nav, header, footer, aside, form, svg, iframe, button, select").remove()
        val all = root.allElements

        val ingredientsAt = all.indexOfFirst { isHeading(it) && ingredientTitle.matches(it.text().trim()) }
        if (ingredientsAt < 0) return null
        val ingredients = collect(all, ingredientsAt, maxItemLength = 200) { directionTitle.matches(it) || endTitle.matches(it) }
            .map { if (it.startsWith("# ")) it else Text.stripBullet(it) }.filter { it.isNotEmpty() }
        if (ingredients.count { !it.startsWith("# ") } < 2) return null

        val directionsAt = (ingredientsAt + 1 until all.size).firstOrNull { isHeading(all[it]) && directionTitle.matches(all[it].text().trim()) }
            ?: all.indexOfFirst { isHeading(it) && directionTitle.matches(it.text().trim()) }.takeIf { it >= 0 }
            ?: return null
        val directions = collect(all, directionsAt, maxItemLength = 2000) { endTitle.matches(it) || ingredientTitle.matches(it) }
            .map { if (it.startsWith("# ")) it else Text.stripBullet(it).replace(Regex("""^\d{1,2}[.)]\s+"""), "") }
            .filter { it.isNotEmpty() }
        if (directions.none { !it.startsWith("# ") }) return null

        return ScrapedRecipe(
            title = meta(document, "og:title") ?: document.selectFirst("h1")?.text()?.trim() ?: document.title(),
            description = meta(document, "og:description") ?: document.selectFirst("meta[name=description]")?.attr("content")?.trim().orEmpty(),
            ingredients = trimHeaders(ingredients),
            directions = trimHeaders(dropTrailingChrome(directions)),
            imageUrl = meta(document, "og:image"),
            source = url,
        )
    }

    /**
     * Reads the items after the heading at [start], in document order, until a heading as big as it (or one that
     * [stopAt] matches), prose that is too long to be an item, or 80 items.
     */
    private fun collect(all: List<Element>, start: Int, maxItemLength: Int, stopAt: (String) -> Boolean): List<String> {
        val anchor = all[start]
        val level = level(anchor)
        val out = mutableListOf<Pair<Kind, String>>()
        var inside: Element = anchor
        for (i in start + 1 until all.size) {
            val e = all[i]
            if (e.parents().contains(inside)) continue
            val text = e.text().trim()
            if (text.isEmpty()) continue
            if (isHeading(e)) {
                val l = level(e)
                if (stopAt(text) || l <= level && l <= 6 || level > 6 && l <= 3) break
                out += Kind.HEADER to Text.header(text)
                inside = e
                continue
            }
            val (kind, item) = when {
                e.tagName() == "li" -> Kind.LIST to Text.oneLine(e)
                e.tagName() == "tr" -> Kind.LIST to e.children().joinToString(" ") { it.text().trim() }.trim()
                e.tagName() in setOf("p", "dd") || e.tagName() == "div" && e.children().none { it.tagName() in structural } -> Kind.TEXT to Text.oneLine(e)
                else -> continue
            }
            if (item.length > maxItemLength) break
            if (item.isNotEmpty()) out += kind to item
            inside = e
            if (out.size >= 80) break
        }
        // Where the items are a list or table, loose text around it is a caption or a unit switch, not an item.
        val lists = out.any { it.first == Kind.LIST }
        return out.filter { !lists || it.first != Kind.TEXT }.map { it.second }
    }

    private enum class Kind { HEADER, LIST, TEXT }

    /** Share buttons and footers after the last step ("Email", "Facebook", "bottom of page"): short and unpunctuated. */
    private fun dropTrailingChrome(lines: List<String>): List<String> {
        var end = lines.size
        while (end > 1) {
            val l = lines[end - 1]
            if (l.startsWith("# ") || l.split(Regex("\\s+")).size < 4 && !l.trimEnd().last().let { it in ".!)" }) end-- else break
        }
        return lines.subList(0, end)
    }

    /** A heading tag, or a short line on its own that is all bold or ends with a colon ("For the sauce:"). */
    private fun isHeading(e: Element): Boolean {
        val text = e.text().trim()
        if (text.isEmpty() || text.length > 60) return false
        if (e.tagName() in headingTags) return true
        if (e.select("li, ul, ol, table, p, div").any { it !== e }) return false
        if (text.first().isDigit()) return false
        val bold = e.tagName() in setOf("strong", "b") ||
            e.children().size == 1 && e.child(0).tagName() in setOf("strong", "b") && e.child(0).text().trim() == text
        val colon = text.endsWith(":") && text.split(Regex("\\s+")).size <= 6
        return (bold || colon) && e.tagName() in setOf("p", "span", "div", "strong", "b", "dt")
    }

    private fun level(e: Element): Int =
        (sequenceOf(e) + e.select("h1, h2, h3, h4, h5, h6").asSequence()).firstOrNull { it.tagName() in headingTags }?.tagName()?.drop(1)?.toInt() ?: 7

    /** No header at the very end, and none straight after another. */
    private fun trimHeaders(lines: List<String>): List<String> =
        lines.filterIndexed { i, line -> !line.startsWith("# ") || lines.getOrNull(i + 1)?.startsWith("# ") == false }

    private fun meta(document: Document, property: String): String? =
        document.selectFirst("meta[property=$property]")?.attr("content")?.trim()?.takeIf { it.isNotEmpty() }
}
