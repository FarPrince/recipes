package com.flauschcode.broccoli.recipe.importing.scraper

import com.flauschcode.broccoli.recipe.importing.DurationFormatter
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.Duration

/** Turns a schema.org Recipe object into a [ScrapedRecipe], keeping HowToSections as `# ` headers. */
internal class JsonLdRecipeParser(labels: NutritionLabels) {

    private val labels = NutritionFields.merged(labels)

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
        return unglue(raw.map { Text.tidyIngredient(Text.clean(it)) }.filter { it.isNotEmpty() }).map { line ->
            if (Text.looksLikeInlineHeader(line)) Text.header(line) else line
        }
    }

    /**
     * Some sites' JSON-LD repeats a whole group run together in its first line ("1 cup water2 tbsp honey3 cups flour")
     * before listing the same items one by one. The repeated tail is cut off.
     */
    private fun unglue(lines: List<String>): List<String> = lines.mapIndexed { i, line ->
        var tail = ""
        var best = line
        for (j in i + 1 until lines.size) {
            tail += lines[j]
            if (tail.length >= line.length) break
            if (line.endsWith(tail)) best = line.removeSuffix(tail)
        }
        best.trim()
    }

    fun instructions(element: JsonElement?): List<String> = when (element) {
        null -> emptyList()
        is JsonPrimitive -> textInstructions(element.content)
        is JsonArray -> element.flatMap { instructions(it) }
        is JsonObject -> if (isIndexed(element)) indexed(element).flatMap { instructions(it) } else instruction(element)
    }.filter { it.isNotBlank() }

    /** Steps keyed by their position, `{"0": {...}, "1": {...}}`, instead of an array. */
    private fun isIndexed(obj: JsonObject) = obj.isNotEmpty() && obj.keys.all { it.toIntOrNull() != null }

    private fun indexed(obj: JsonObject) = obj.entries.sortedBy { it.key.toInt() }.map { it.value }

    private fun textInstructions(text: String): List<String> {
        // Some sites put the steps in as a JSON string.
        val trimmed = text.trim()
        if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
            JsonLd.parse(trimmed)?.takeIf { it !is JsonPrimitive }?.let { return instructions(it) }
        }
        if (text.contains("<li", ignoreCase = true)) {
            val items = org.jsoup.Jsoup.parseBodyFragment(text).select("li").map { it.text() }
            if (items.isNotEmpty()) return items
        }
        return Text.clean(text).split('\n').map { it.trim() }
    }

    private fun instruction(obj: JsonObject): List<String> {
        // schema.org also allows "item", for a section's steps as for a ListItem's content.
        val children = obj["itemListElement"] ?: obj["item"]
        val text = stepText(obj["text"])
        val name = JsonLd.string(obj["name"])?.let(Text::clean)?.takeIf { it.isNotBlank() }
        return when {
            JsonLd.isType(obj, "HowToSection") -> {
                val steps = instructions(children)
                if (name != null && steps.isNotEmpty()) listOf(Text.header(name)) + steps else steps
            }
            JsonLd.isType(obj, "ItemList") || JsonLd.isType(obj, "ListItem") && children != null -> instructions(children)
            // A HowToStep may hold HowToDirection/HowToTip children instead of text.
            text == null && children != null -> instructions(children)
            else -> listOfNotNull(text ?: name)
        }
    }

    /** A step's text, which some sites split into an array of pieces. */
    private fun stepText(element: JsonElement?): String? = when (element) {
        is JsonArray -> element.mapNotNull { JsonLd.string(it)?.let(Text::clean) }.filter { it.isNotBlank() }.joinToString(" ")
        else -> JsonLd.string(element)?.let(Text::clean)
    }?.takeIf { it.isNotBlank() }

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
