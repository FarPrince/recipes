package com.flauschcode.broccoli.recipe.importing.scraper

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object JsonLd {

    private val json = Json { isLenient = true; ignoreUnknownKeys = true; allowTrailingComma = true }

    /** Parses one ld+json script. Raw control characters (common in hand-written blocks) are turned into spaces first. */
    fun parse(script: String): JsonElement? = try {
        json.parseToJsonElement(script.trim().replace(Regex("[\\u0000-\\u001F]"), " "))
    } catch (e: Exception) {
        null
    }

    fun types(obj: JsonObject): List<String> = when (val t = obj["@type"]) {
        is JsonPrimitive -> listOfNotNull(t.contentOrNull)
        is JsonArray -> t.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        else -> emptyList()
    }

    fun isType(obj: JsonObject, type: String): Boolean =
        types(obj).any { it == type || it.endsWith(":$type") || it.endsWith("/$type") }

    /** Depth first search for the first object of [type], through @graph, arrays and nested properties like mainEntity. */
    fun find(element: JsonElement?, type: String, depth: Int = 0): JsonObject? {
        if (element == null || depth > 8) return null
        return when (element) {
            is JsonObject -> if (isType(element, type)) element else element.values.firstNotNullOfOrNull { find(it, type, depth + 1) }
            is JsonArray -> element.firstNotNullOfOrNull { find(it, type, depth + 1) }
            else -> null
        }
    }

    fun string(element: JsonElement?): String? = when (element) {
        null, JsonNull -> null
        is JsonPrimitive -> element.contentOrNull
        is JsonArray -> element.firstNotNullOfOrNull { string(it) }
        // PronounceableText and other Text subtypes wrap the string in textValue.
        is JsonObject -> string(element["@value"]) ?: string(element["textValue"]) ?: string(element["text"]) ?: string(element["name"])
    }

    fun list(element: JsonElement?): List<JsonElement> = when (element) {
        null, JsonNull -> emptyList()
        is JsonArray -> element
        else -> listOf(element)
    }
}
