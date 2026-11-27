package com.flauschcode.broccoli.recipe.importing.scraper

import com.flauschcode.broccoli.recipe.sections.RecipeSections
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.parser.Parser
import org.jsoup.select.NodeTraversor
import org.jsoup.select.NodeVisitor

internal object Text {

    /** Decodes entities and strips markup line by line, like the old `Html.fromHtml` did, without Android. */
    fun clean(text: String?): String {
        if (text.isNullOrEmpty()) return ""
        // Some sites escape their HTML twice ("&amp;amp;", "&lt;p&gt;"), so clean until nothing changes.
        var current: String = text
        repeat(3) {
            val next = cleanOnce(current)
            if (next == current) return next
            current = next
        }
        return current
    }

    private fun cleanOnce(text: String): String {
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

    private val NOTES_TITLES = Regex("""^(recipe\s+)?(notes?|tips?|anmerkungen|notizen|hinweise|remarques|notas|note)\s*:?$""", RegexOption.IGNORE_CASE)

    /** A heading like "Notes" above the notes themselves. */
    fun isNotesTitle(title: String): Boolean = NOTES_TITLES.matches(title.trim())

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

    private val BULLET = Regex("""^[\u00B7\u2022\u25A2\u25E6\u2023\u2043\u25AA\u25CF*\-\u2013]\s*""")

    /** Drops a leading bullet or checkbox glyph that blogs type in front of list items ("·  1 aubergine"). */
    fun stripBullet(line: String): String = line.trim().replace(BULLET, "").trim()

    /**
     * Tidies the brackets WP Recipe Maker leaves in its JSON-LD ingredients, where the notes already carry their own:
     * "corn flour ((corn starch))", "salt ( as needed)", "tomato sauce (- ketchup)", "butter , melted".
     */
    fun tidyIngredient(line: String): String {
        var s = line
        while (true) {
            val next = s.replace(Regex("""\(\(([^()]*)\)\)"""), "($1)")
            if (next == s) break
            s = next
        }
        return s.replace(Regex("""\(\s*[-\u2013\u2014,]?\s+"""), "(")
            .replace(Regex("""\s+\)"""), ")")
            .replace(Regex("""\(\s*\)"""), "")
            .replace(Regex("""\s+,"""), ",")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
    }

    private val BLOCK_TAGS = setOf("p", "div", "li", "ul", "ol", "br", "h1", "h2", "h3", "h4", "h5", "h6", "tr", "table", "section", "blockquote", "dd", "dt", "figure", "hr")

    private fun isBlock(el: Element): Boolean =
        el.tagName() in BLOCK_TAGS || el.attr("style").replace(" ", "").contains("display:block", ignoreCase = true)

    /**
     * The text of [element] split where the page breaks lines: block elements, `<br>` and `display:block` spans. Jsoup's
     * `text()` would glue "wet.</span><span style=display:block>Tip" into "wet.Tip". List items get a "- " in front when
     * [bullets] is set.
     */
    fun blocks(element: Element, bullets: Boolean = false): List<String> {
        val out = mutableListOf<String>()
        val line = StringBuilder()
        fun flush() {
            val t = line.toString().replace('\u00A0', ' ').replace(Regex("\\s+"), " ").trim()
            if (t.isNotEmpty() && t != "-") out += t
            line.setLength(0)
        }
        NodeTraversor.traverse(object : NodeVisitor {
            override fun head(node: Node, depth: Int) {
                when (node) {
                    is TextNode -> if (node.parent()?.nodeName() !in setOf("script", "style", "noscript")) line.append(node.wholeText)
                    is Element -> if (node !== element && isBlock(node)) {
                        flush()
                        if (bullets && node.tagName() == "li") line.append("- ")
                    }
                }
            }
            override fun tail(node: Node, depth: Int) {
                if (node is Element && node !== element && isBlock(node)) flush()
            }
        }, element)
        flush()
        return out
    }

    /** [blocks] on one line, for a step whose parts the page shows on separate lines. */
    fun oneLine(element: Element): String = blocks(element).joinToString(" ")
}
