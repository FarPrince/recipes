package com.flauschcode.broccoli.recipe.importing.scraper

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** A list of items under an optional heading, as found in the page HTML. */
data class HtmlGroup(val title: String?, val items: List<String>)

enum class Part { INGREDIENTS, DIRECTIONS }

/**
 * Finds grouped ingredient or direction lists in the HTML of a recipe page. JSON-LD has no notion of ingredient
 * groups, but the plugins most food blogs use render them, so the groups are read from the markup and lined up with
 * the JSON-LD lines.
 */
interface SectionExtractor {
    /** The groups of [part], or null if this extractor does not recognise the page. */
    fun extract(document: Document, part: Part, reference: List<String>): List<HtmlGroup>?
}

/** Plugins whose markup wraps each group in a known element: WP Recipe Maker, Tasty Recipes, Mediavine Create, ... */
internal class PluginSectionExtractor(
    private val ingredientGroup: String,
    private val directionGroup: String,
    private val groupTitle: String,
    private val ingredientItem: String,
    private val directionItem: String,
    private val noise: String = "",
) : SectionExtractor {
    override fun extract(document: Document, part: Part, reference: List<String>): List<HtmlGroup>? {
        val groups = document.select(if (part == Part.INGREDIENTS) ingredientGroup else directionGroup)
        if (groups.isEmpty()) return null
        val item = if (part == Part.INGREDIENTS) ingredientItem else directionItem
        return groups.map { group ->
            val title = group.selectFirst(groupTitle)?.text()?.trim()?.takeIf { it.isNotEmpty() }
            HtmlGroup(title, group.select(item).map { itemText(it) }.filter { it.isNotEmpty() })
        }.filter { it.items.isNotEmpty() }.takeIf { it.isNotEmpty() }
    }

    private fun itemText(element: Element): String {
        if (noise.isEmpty()) return element.text().trim()
        val copy = element.clone()
        copy.select(noise).remove()
        return copy.text().trim()
    }
}

/**
 * Plugins that put headings and lists side by side in one container (Tasty Recipes, Mediavine Create): every list
 * belongs to the heading before it.
 */
internal class ContainerSectionExtractor(
    private val ingredientContainer: String,
    private val directionContainer: String,
    private val headings: String = "h2, h3, h4, h5, p > strong:only-child, p > b:only-child",
) : SectionExtractor {
    override fun extract(document: Document, part: Part, reference: List<String>): List<HtmlGroup>? {
        val container = document.selectFirst(if (part == Part.INGREDIENTS) ingredientContainer else directionContainer) ?: return null
        val out = mutableListOf<HtmlGroup>()
        var title: String? = null
        var items = mutableListOf<String>()
        for (el in container.select("$headings, li")) {
            if (el.tagName() == "li") {
                // Nested lists would be counted twice.
                if (el.parents().takeWhile { it != container }.any { it.tagName() == "li" }) continue
                el.text().trim().takeIf { it.isNotEmpty() }?.let { items += it }
            } else {
                if (items.isNotEmpty() || title != null) out += HtmlGroup(title, items)
                title = el.text().trim().takeIf { it.isNotEmpty() }
                items = mutableListOf()
            }
        }
        if (items.isNotEmpty() || title != null) out += HtmlGroup(title, items)
        return out.filter { it.items.isNotEmpty() }.takeIf { it.isNotEmpty() }
    }
}

/**
 * Works on any page: picks the lists whose items match the JSON-LD lines and uses the nearest heading before each
 * list as its title.
 */
internal class GenericSectionExtractor : SectionExtractor {
    override fun extract(document: Document, part: Part, reference: List<String>): List<HtmlGroup>? {
        if (reference.isEmpty()) return null
        val lists = document.select("ul, ol").filter { list ->
            list.parents().none { it.tagName() == "ul" || it.tagName() == "ol" || it.tagName() == "nav" || it.tagName() == "footer" }
        }.map { list -> list to list.children().filter { it.tagName() == "li" }.map { it.text().trim() }.filter { it.isNotEmpty() } }
            .filter { (_, items) -> items.isNotEmpty() && items.count { item -> reference.any { Text.similarity(it, item) >= 0.75 } } * 2 >= items.size }
        if (lists.size < 2) return null
        return lists.map { (list, items) -> HtmlGroup(headingBefore(list), items) }
    }

    private fun headingBefore(list: Element): String? {
        var node: Element? = list
        repeat(4) {
            var sibling = node?.previousElementSibling()
            while (sibling != null) {
                headingText(sibling)?.let { return it }
                if (sibling.tagName() == "ul" || sibling.tagName() == "ol" || sibling.selectFirst("ul, ol") != null) return null
                if (sibling.text().length > 120) return null
                sibling = sibling.previousElementSibling()
            }
            node = node?.parent()
        }
        return null
    }

    private fun headingText(el: Element): String? {
        val text = el.text().trim()
        if (text.isEmpty() || text.length > 80) return null
        val isHeading = el.tagName() in setOf("h2", "h3", "h4", "h5", "h6") ||
            (el.tagName() == "p" && (text.endsWith(":") || el.children().size == 1 && el.child(0).tagName() in setOf("strong", "b") && el.child(0).text().trim() == text)) ||
            (el.tagName() in setOf("strong", "b") )
        return text.takeIf { isHeading }
    }
}

object SectionExtractors {
    val DEFAULT: List<SectionExtractor> = listOf(
        // WP Recipe Maker
        PluginSectionExtractor(
            ingredientGroup = ".wprm-recipe-ingredient-group",
            directionGroup = ".wprm-recipe-instruction-group",
            groupTitle = ".wprm-recipe-group-name",
            ingredientItem = ".wprm-recipe-ingredient",
            directionItem = ".wprm-recipe-instruction",
            noise = ".wprm-checkbox-container, .wprm-recipe-ingredient-notes-faded",
        ),
        // Tasty Recipes
        ContainerSectionExtractor(".tasty-recipes-ingredients-body, .tasty-recipes-ingredients", ".tasty-recipes-instructions-body, .tasty-recipes-instructions"),
        // Mediavine Create
        ContainerSectionExtractor(".mv-create-ingredients", ".mv-create-instructions"),
        // Dotdash Meredith (Simply Recipes, The Spruce Eats, Allrecipes, Serious Eats, ...)
        ContainerSectionExtractor(
            ".mm-recipes-structured-ingredients, .structured-ingredients",
            ".mm-recipes-steps, .structured-project__steps",
            headings = ".mm-recipes-structured-ingredients__list-heading, .structured-ingredients__list-heading, h3, h4",
        ),
        // Cooked, Zip Recipes, WordPress block recipes and friends
        ContainerSectionExtractor(".cooked-recipe-ingredients, .zrdn-ingredients-list, .recipe-ingredients, .ingredients", ".cooked-recipe-directions, .zrdn-instructions-list, .recipe-instructions, .instructions"),
        GenericSectionExtractor(),
    )
}

/** Puts section headers into [lines] where the HTML groups say a new section begins. */
internal object SectionAligner {

    private const val MATCH = 0.6
    private const val COVERAGE = 0.8

    /**
     * Returns [lines] with `# ` headers inserted, or null when the groups do not line up with the lines well enough
     * (less than 80% matched in order) or carry no useful titles.
     */
    fun align(lines: List<String>, groups: List<HtmlGroup>): List<String>? {
        val useful = groups.map { g -> g.copy(title = g.title?.takeUnless { Text.isGenericTitle(it) }) }
        if (useful.none { it.title != null } || useful.size < 2 && useful.firstOrNull()?.title == null) return null

        if (lines.isEmpty()) return render(useful)

        val flat = useful.flatMapIndexed { gi, g -> g.items.map { gi to it } }
        val sectionOf = arrayOfNulls<Int>(lines.size)
        var cursor = 0
        var matched = 0
        for ((i, line) in lines.withIndex()) {
            var j = cursor
            // Look ahead a little so a missing item in the HTML does not derail everything after it.
            while (j < flat.size && j < cursor + 6) {
                if (Text.similarity(line, flat[j].second) >= MATCH) break
                j++
            }
            if (j < flat.size && j < cursor + 6) {
                sectionOf[i] = flat[j].first; matched++; cursor = j + 1
            }
        }
        if (matched < lines.size * COVERAGE) return null

        // Unmatched lines belong to the section of the line before them.
        var current: Int? = null
        val out = mutableListOf<String>()
        var lastTitle: String? = null
        for ((i, line) in lines.withIndex()) {
            current = sectionOf[i] ?: current
            val title = current?.let { useful[it].title }
            if (title != null && title != lastTitle) out += Text.header(title)
            if (title != lastTitle) lastTitle = title
            out += line
        }
        return out.takeIf { it.size > lines.size }
    }

    private fun render(groups: List<HtmlGroup>): List<String> =
        groups.flatMap { g -> listOfNotNull(g.title?.let(Text::header)) + g.items.map(Text::clean) }
}
