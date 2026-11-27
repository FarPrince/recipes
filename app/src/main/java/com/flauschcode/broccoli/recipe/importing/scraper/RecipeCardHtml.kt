package com.flauschcode.broccoli.recipe.importing.scraper

import com.flauschcode.broccoli.recipe.sections.RecipeSections
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/**
 * What the recipe card plugins show on the page but leave out of their JSON-LD (notes, the full nutrition label),
 * or get wrong there (characters lost to "?", lines glued together).
 */
internal class RecipeCardPlugin(
    /** The recipe card holding the recipe; plugins also render "jump to recipe" snippets and roundup cards. */
    private val card: String,
    private val notes: String,
    private val steps: String,
    private val nutrition: NutritionMarkup? = null,
) {
    fun card(document: Document): Element? =
        document.select(card).firstOrNull { it.selectFirst(steps) != null } ?: document.selectFirst(card)

    fun notes(card: Element): String {
        val el = card.selectFirst(notes) ?: return ""
        val lines = Text.blocks(el, bullets = true).toMutableList()
        while (lines.isNotEmpty() && Text.isNotesTitle(lines.first())) lines.removeAt(0)
        return lines.joinToString("\n")
    }

    fun steps(card: Element): List<String> = card.select(steps).map { Text.oneLine(it) }.filter { it.isNotEmpty() }

    fun nutrition(card: Element): List<String> = nutrition?.read(card).orEmpty()
}

/** A nutrition label made of one element per nutrient holding a label and a value (plus an optional unit). */
internal class NutritionMarkup(private val row: String, private val label: String, private val value: String, private val unit: String) {
    fun read(card: Element): List<String> = card.select(row).mapNotNull { r ->
        val name = r.selectFirst(label)?.text()?.trim()?.trimEnd(':')?.trim().orEmpty()
        val amount = listOfNotNull(r.selectFirst(value)?.text()?.trim(), r.selectFirst(unit)?.text()?.trim())
            .filter { it.isNotEmpty() }.joinToString(" ")
        if (name.isEmpty() || amount.isEmpty()) null else "$name: $amount"
    }.distinct()
}

internal object RecipeCards {

    val PLUGINS = listOf(
        // WP Recipe Maker
        RecipeCardPlugin(
            card = ".wprm-recipe-container, .wprm-recipe",
            notes = ".wprm-recipe-notes",
            steps = ".wprm-recipe-instruction-text",
            nutrition = NutritionMarkup(
                row = ".wprm-nutrition-label-text-nutrition-container",
                label = ".wprm-nutrition-label-text-nutrition-label",
                value = ".wprm-nutrition-label-text-nutrition-value",
                unit = ".wprm-nutrition-label-text-nutrition-unit",
            ),
        ),
        // Tasty Recipes
        RecipeCardPlugin(".tasty-recipes", ".tasty-recipes-notes-body, .tasty-recipes-notes", ".tasty-recipes-instructions li"),
        // Mediavine Create
        RecipeCardPlugin(".mv-create-card", ".mv-create-notes-content, .mv-create-notes", ".mv-create-instructions li"),
        // Zip Recipes
        RecipeCardPlugin(".zrdn-recipe-container, #zlrecipe-container", ".zrdn-notes, #zlrecipe-notes-list", ".zrdn-instructions-list li"),
    )

    /** Fills in what the card shows beyond the structured data. */
    fun enrich(document: Document, recipe: ScrapedRecipe): ScrapedRecipe {
        for (plugin in PLUGINS) {
            val card = try { plugin.card(document) } catch (e: Exception) { null } ?: continue
            val notes = recipe.notes.ifEmpty { plugin.notes(card) }
            val nutrition = plugin.nutrition(card).takeIf { it.size > recipe.nutritionalValues.lines().count { l -> l.isNotBlank() } }
                ?.joinToString("\n") ?: recipe.nutritionalValues
            return recipe.copy(notes = notes, nutritionalValues = nutrition, directions = repairSteps(recipe.directions, plugin.steps(card)))
        }
        return recipe
    }

    /**
     * Replaces the JSON-LD steps with the card's own text when both list the same steps in the same order. The card is
     * what the reader sees, so it keeps "⅓" where some JSON-LD has "?" and the line breaks between a step and its tip.
     */
    fun repairSteps(lines: List<String>, html: List<String>): List<String> {
        val steps = lines.withIndex().filterNot { RecipeSections.isHeader(it.value) }
        if (html.isEmpty() || steps.size != html.size) return lines
        if (steps.indices.any { Text.similarity(steps[it].value, html[it]) < 0.5 }) return lines
        val out = lines.toMutableList()
        steps.forEachIndexed { i, (index, _) -> out[index] = html[i] }
        return out
    }
}
