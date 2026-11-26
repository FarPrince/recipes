package com.flauschcode.broccoli.recipe.importing.scraper

import com.flauschcode.broccoli.recipe.sections.RecipeSections
import org.jsoup.nodes.Document
import java.net.URI

/**
 * Reads a recipe from a page: JSON-LD first (every ld+json block is tried, a broken one is skipped), microdata as a
 * fallback, then section headers from the page's HTML where the structured data has none.
 */
class RecipeScraper @JvmOverloads constructor(
    labels: NutritionLabels,
    private val extractors: List<SectionExtractor> = SectionExtractors.DEFAULT,
) {
    private val jsonLd = JsonLdRecipeParser(labels)
    private val microdata = MicrodataParser()

    fun scrape(document: Document, url: String): ScrapedRecipe? {
        val recipe = document.select("script[type=application/ld+json]").asSequence()
            .mapNotNull { JsonLd.parse(it.data()) }
            .mapNotNull { JsonLd.find(it, "Recipe") }
            .map { jsonLd.parse(it, url) }
            .firstOrNull()
            ?: microdata.parse(document, url)
            ?: return null

        return recipe.copy(
            ingredients = withSections(document, Part.INGREDIENTS, recipe.ingredients),
            directions = withSections(document, Part.DIRECTIONS, recipe.directions),
            imageUrl = recipe.imageUrl?.let { resolve(url, it) },
        )
    }

    private fun withSections(document: Document, part: Part, lines: List<String>): List<String> {
        if (lines.any(RecipeSections::isHeader)) return lines
        for (extractor in extractors) {
            val groups = try { extractor.extract(document, part, lines) } catch (e: Exception) { null } ?: continue
            SectionAligner.align(lines, groups)?.let { return it }
        }
        return lines
    }

    private fun resolve(base: String, image: String): String? = try {
        URI(base).resolve(image.replace(" ", "%20")).toString().takeIf { it.startsWith("http") }
    } catch (e: Exception) {
        image.takeIf { it.startsWith("http") }
    }
}
