package com.flauschcode.broccoli.backup.v2

import com.flauschcode.broccoli.recipe.sections.LegacySectionDetector
import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.ObjectMapper
import com.flauschcode.broccoli.category.Category
import com.flauschcode.broccoli.recipe.Recipe
import java.io.File

data class BackupContents(val categories: List<String>, val items: List<BackupItem>, val legacy: Boolean)

/** Reads a v1 backup from a store (a folder, or an extracted zip). */
class BackupReader(private val store: BackupStore) {

    fun read(): BackupContents {
        val manifest = try {
            store.read(BackupFormat.MANIFEST)?.let { BackupFormat.json.decodeFromString(Manifest.serializer(), it.decodeToString()) }
        } catch (e: Exception) {
            null
        }
        val files = manifest?.recipes?.map { it.file }
            ?: store.list(BackupFormat.RECIPES).filter { it.endsWith(".json") }.map { "${BackupFormat.RECIPES}/$it" }
        val items = files.mapNotNull { path ->
            try { store.read(path)?.decodeToString()?.let { BackupSerializer.fromJsonLd(it, path) } } catch (e: Exception) { null }
        }
        val categories = (manifest?.categories.orEmpty() + items.flatMap { it.categoryNames }).distinct()
        return BackupContents(categories, items, legacy = false)
    }
}

/**
 * Reads the old formats from an extracted directory: a `.broccoli-archive` (zip of `.broccoli` zips plus
 * categories.json) or a single `.broccoli` recipe (one JSON and an optional JPEG).
 */
class LegacyReader(private val dir: File) {

    private val mapper = ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)

    fun canRead(): Boolean = dir.listFiles()?.any { it.name.endsWith(".broccoli") || it.name.endsWith(".json") } == true

    fun read(): BackupContents {
        val root = FileStore(dir)
        val items = mutableListOf<BackupItem>()
        val nested = dir.listFiles()?.filter { it.isFile && it.name.endsWith(".broccoli") }.orEmpty().sortedBy { it.name }
        nested.forEachIndexed { i, file ->
            val target = File(dir, "_legacy/$i")
            if (file.inputStream().use { Zips.extract(it, target) }) readRecipeDir(target, "_legacy/$i")?.let(items::add)
        }
        if (nested.isEmpty()) readRecipeDir(dir, "")?.let(items::add)

        val categories = root.read("categories.json")?.let {
            try { mapper.readValue(it, object : TypeReference<List<Category>>() {}).map { c -> c.name } } catch (e: Exception) { null }
        }.orEmpty()
        return BackupContents((categories + items.flatMap { it.categoryNames }).distinct(), items, legacy = true)
    }

    private fun readRecipeDir(recipeDir: File, prefix: String): BackupItem? {
        val json = recipeDir.listFiles()?.firstOrNull { it.isFile && it.name.endsWith(".json") && it.name != "categories.json" } ?: return null
        val recipe = try { mapper.readValue(json, Recipe::class.java) } catch (e: Exception) { return null }
        val image = recipeDir.listFiles()?.firstOrNull { it.isFile && it.name.endsWith(".jpg") }
        val names = recipe.categories.map { it.name }
        recipe.categories = ArrayList()
        recipe.imageName = ""
        recipe.recipeId = 0
        recipe.ingredients = LegacySectionDetector.ingredients(recipe.ingredients)
        recipe.directions = LegacySectionDetector.directions(recipe.directions)
        return BackupItem(recipe, names, image?.let { if (prefix.isEmpty()) it.name else "$prefix/${it.name}" }, hasIdentity = false)
    }
}
