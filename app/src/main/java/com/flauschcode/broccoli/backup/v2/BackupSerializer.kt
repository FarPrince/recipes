package com.flauschcode.broccoli.backup.v2

import com.flauschcode.broccoli.recipe.Recipe
import com.flauschcode.broccoli.recipe.importing.scraper.JsonLd
import com.flauschcode.broccoli.recipe.importing.scraper.JsonLdRecipeParser
import com.flauschcode.broccoli.recipe.sections.RecipeLine
import com.flauschcode.broccoli.recipe.sections.RecipeSections
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.time.Instant

/** A recipe read from a backup. [hasIdentity] is false for recipes without a Broccoli uuid (legacy or foreign files). */
data class BackupItem(
    val recipe: Recipe,
    val categoryNames: List<String>,
    val imagePath: String?,
    val hasIdentity: Boolean,
)

/** Recipe <-> schema.org JSON-LD. The "broccoli" object carries the exact app fields so a restore is lossless. */
object BackupSerializer {

    private const val EXT = "broccoli"

    fun toJsonLd(recipe: Recipe, imagePath: String?, lastCookedAt: Long = recipe.lastCookedAt): String {
        val categories = recipe.categories.map { it.name }.sorted()
        val obj = buildJsonObject {
            put("@context", "https://schema.org")
            put("@type", "Recipe")
            put("identifier", "urn:uuid:${recipe.uuid}")
            put("name", recipe.title)
            if (recipe.description.isNotEmpty()) put("description", recipe.description)
            if (recipe.servings.isNotEmpty()) put("recipeYield", recipe.servings)
            isoDuration(recipe.preparationTime)?.let { put("totalTime", it) }
            if (imagePath != null) put("image", "../$imagePath")
            if (recipe.source.isNotEmpty()) put(if (recipe.source.startsWith("http")) "isBasedOn" else "citation", recipe.source)
            if (categories.isNotEmpty()) putJsonArray("recipeCategory") { categories.forEach { add(JsonPrimitive(it)) } }
            putJsonArray("recipeIngredient") {
                RecipeSections.ingredientLines(recipe.ingredients).filterIsInstance<RecipeLine.IngredientItem>()
                    .forEach { add(JsonPrimitive((it.ingredient.quantity + it.ingredient.text).trim())) }
            }
            put("recipeInstructions", instructions(recipe.directions))
            if (recipe.updatedAt > 0) put("dateModified", Instant.ofEpochMilli(recipe.updatedAt).toString())
            putJsonObject(EXT) {
                put("uuid", recipe.uuid)
                put("updatedAt", recipe.updatedAt)
                put("favorite", recipe.isFavorite)
                if (lastCookedAt > 0) put("lastCookedAt", lastCookedAt)
                put("title", recipe.title)
                put("description", recipe.description)
                put("servings", recipe.servings)
                put("preparationTime", recipe.preparationTime)
                put("source", recipe.source)
                put("ingredients", recipe.ingredients)
                put("directions", recipe.directions)
                put("nutritionalValues", recipe.nutritionalValues)
                put("notes", recipe.notes)
                putJsonArray("categories") { categories.forEach { add(JsonPrimitive(it)) } }
            }
        }
        return BackupFormat.json.encodeToString(JsonObject.serializer(), obj) + "\n"
    }

    private fun instructions(directions: String) = buildJsonArray {
        var section: MutableList<String>? = null
        var sectionName: String? = null
        fun step(text: String) = buildJsonObject { put("@type", "HowToStep"); put("text", text) }
        fun flush() {
            val name = sectionName ?: return
            add(buildJsonObject {
                put("@type", "HowToSection"); put("name", name)
                put("itemListElement", JsonArray(section.orEmpty().map(::step)))
            })
        }
        for (line in RecipeSections.directionLines(directions)) {
            when (line) {
                is RecipeLine.Header -> { flush(); sectionName = line.title; section = mutableListOf() }
                is RecipeLine.Step -> if (sectionName != null) section!!.add(line.direction.text) else add(step(line.direction.text))
                else -> {}
            }
        }
        flush()
    }

    /** "1h 15m" (what the app writes) -> "PT1H15M"; anything else is left out of the standard field. */
    fun isoDuration(text: String): String? {
        val m = Regex("""^\s*(?:(\d+):(\d{2})|(?:(\d+)\s*h)?\s*(?:(\d+)\s*m(?:in)?)?)\s*$""").matchEntire(text) ?: return null
        val (clockHours, clockMinutes, hours, minutes) = m.destructured
        val h = clockHours.toIntOrNull()?.takeIf { it > 0 }?.toString() ?: hours
        val min = clockMinutes.toIntOrNull()?.takeIf { it > 0 }?.toString() ?: minutes
        if (h.isEmpty() && min.isEmpty()) return null
        return "PT" + (if (h.isNotEmpty()) "${h}H" else "") + (if (min.isNotEmpty()) "${min}M" else "")
    }

    /** Parses a recipe file. Files without the "broccoli" object are read as ordinary schema.org recipes. */
    fun fromJsonLd(text: String, filePath: String? = null): BackupItem? {
        val root = JsonLd.parse(text) ?: return null
        val obj = JsonLd.find(root, "Recipe") ?: return null
        val image = JsonLd.string(obj["image"])?.let { resolveImage(it, filePath) }
        val ext = obj[EXT] as? JsonObject ?: return foreign(obj, image)

        fun s(key: String) = (ext[key] as? JsonPrimitive)?.contentOrNull ?: ""
        val recipe = Recipe().apply {
            uuid = s("uuid")
            updatedAt = (ext["updatedAt"] as? JsonPrimitive)?.longOrNull ?: 0
            isFavorite = (ext["favorite"] as? JsonPrimitive)?.booleanOrNull ?: false
            lastCookedAt = (ext["lastCookedAt"] as? JsonPrimitive)?.longOrNull ?: 0
            title = s("title")
            description = s("description")
            servings = s("servings")
            preparationTime = s("preparationTime")
            source = s("source")
            ingredients = s("ingredients")
            directions = s("directions")
            nutritionalValues = s("nutritionalValues")
            notes = s("notes")
        }
        val categories = (ext["categories"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull } ?: emptyList()
        return BackupItem(recipe, categories, image, hasIdentity = s("uuid").isNotEmpty())
    }

    private fun foreign(obj: JsonObject, image: String?): BackupItem {
        val scraped = JsonLdRecipeParser(emptyMap()).parse(obj, "")
        val source = JsonLd.string(obj["isBasedOn"]) ?: JsonLd.string(obj["url"]) ?: ""
        val recipe = Recipe().apply {
            title = scraped.title
            description = scraped.description
            servings = scraped.servings
            preparationTime = scraped.preparationTime
            this.source = source
            ingredients = scraped.ingredientsText
            directions = scraped.directionsText
        }
        val categories = JsonLd.list(obj["recipeCategory"]).mapNotNull { JsonLd.string(it) }
        return BackupItem(recipe, categories, image?.takeUnless { it.startsWith("http") }, hasIdentity = false)
    }

    /** Image paths in recipe files are relative to the file ("../images/x.jpg"); returns a root relative path. */
    private fun resolveImage(image: String, filePath: String?): String? {
        if (image.startsWith("http")) return null
        val base = filePath?.substringBeforeLast('/', "")?.split('/')?.filter { it.isNotEmpty() }?.toMutableList() ?: mutableListOf()
        for (part in image.split('/')) {
            when (part) { "", "." -> {}; ".." -> if (base.isNotEmpty()) base.removeAt(base.size - 1); else -> base += part }
        }
        return base.joinToString("/").takeIf { it.isNotEmpty() }
    }
}
