package com.flauschcode.broccoli.recipe.importing.scraper

import com.flauschcode.broccoli.recipe.importing.DurationFormatter
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.Duration

/** Turns a schema.org Recipe object into a [ScrapedRecipe], keeping HowToSections as `# ` headers. */
internal class JsonLdRecipeParser(private val labels: NutritionLabels) {

    fun parse(recipe: JsonObject, url: String): ScrapedRecipe = ScrapedRecipe(
        title = Text.clean(JsonLd.string(recipe["name"])),
        description = Text.clean(JsonLd.string(recipe["description"])),
        servings = servings(recipe["recipeYield"]),
        preparationTime = preparationTime(recipe),
        ingredients = ingredients(recipe["recipeIngredient"] ?: recipe["ingredients"]),
        directions = instructions(recipe["recipeInstructions"]),
        nutritionalValues = nutrition(recipe["nutrition"] as? JsonObject),
        imageUrl = image(recipe["image"]),
        source = url,
    )

    private fun servings(element: JsonElement?): String = Text.clean(JsonLd.string(element))

    private fun duration(element: JsonElement?): Duration? = JsonLd.string(element)?.trim()?.let {
        try { Duration.parse(it).takeIf { d -> !d.isZero && !d.isNegative } } catch (e: Exception) { null }
    }

    private fun preparationTime(recipe: JsonObject): String {
        val total = duration(recipe["totalTime"])
        val prep = duration(recipe["prepTime"])
        val cook = duration(recipe["cookTime"])
        val d = total ?: if (prep != null && cook != null) prep.plus(cook) else cook ?: prep
        return d?.let { DurationFormatter.format(it) } ?: ""
    }

    fun ingredients(element: JsonElement?): List<String> {
        val raw = JsonLd.list(element).flatMap { item ->
            when (item) {
                is JsonPrimitive -> item.content.split('\n')
                is JsonObject -> listOfNotNull(JsonLd.string(item))
                else -> emptyList()
            }
        }
        return raw.map { Text.clean(it) }.filter { it.isNotEmpty() }.map { line ->
            if (Text.looksLikeInlineHeader(line)) Text.header(line) else line
        }
    }

    fun instructions(element: JsonElement?): List<String> = when (element) {
        null -> emptyList()
        is JsonPrimitive -> textInstructions(element.content)
        is JsonArray -> element.flatMap { instructions(it) }
        is JsonObject -> instruction(element)
    }.filter { it.isNotBlank() }

    private fun textInstructions(text: String): List<String> {
        if (text.contains("<li", ignoreCase = true)) {
            val items = org.jsoup.Jsoup.parseBodyFragment(text).select("li").map { it.text() }
            if (items.isNotEmpty()) return items
        }
        return Text.clean(text).split('\n').map { it.trim() }
    }

    private fun instruction(obj: JsonObject): List<String> {
        val children = obj["itemListElement"]
        val text = JsonLd.string(obj["text"])?.let(Text::clean)?.takeIf { it.isNotBlank() }
        val name = JsonLd.string(obj["name"])?.let(Text::clean)?.takeIf { it.isNotBlank() }
        return when {
            JsonLd.isType(obj, "HowToSection") -> {
                val steps = instructions(children)
                if (name != null && steps.isNotEmpty()) listOf(Text.header(name)) + steps else steps
            }
            JsonLd.isType(obj, "ItemList") -> instructions(children)
            // A HowToStep may hold HowToDirection/HowToTip children instead of text.
            text == null && children != null -> instructions(children)
            else -> listOfNotNull(text ?: name)
        }
    }

    private fun nutrition(obj: JsonObject?): String {
        if (obj == null) return ""
        return labels.entries.mapNotNull { (key, label) ->
            Text.clean(JsonLd.string(obj[key])).takeIf { it.isNotEmpty() }?.let { "$label: $it" }
        }.joinToString("\n")
    }

    private fun image(element: JsonElement?): String? = when (element) {
        null -> null
        is JsonPrimitive -> element.content
        is JsonArray -> element.firstNotNullOfOrNull { image(it) }
        is JsonObject -> JsonLd.string(element["url"])?.takeIf { it.isNotEmpty() } ?: JsonLd.string(element["contentUrl"]) ?: JsonLd.string(element["@id"])
    }?.trim()?.takeIf { it.isNotEmpty() }
}
