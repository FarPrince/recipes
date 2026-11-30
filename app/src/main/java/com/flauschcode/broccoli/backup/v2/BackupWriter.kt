package com.flauschcode.broccoli.backup.v2

import com.flauschcode.broccoli.recipe.Recipe
import java.io.File
import java.security.MessageDigest
import java.time.Instant

/**
 * Writes recipes to a [BackupStore]. In incremental mode only recipes whose content changed since the last manifest
 * are written, files of deleted or renamed recipes are removed, and manifest.json is written last, so a sync tool
 * only ever sees the files that really changed.
 */
class BackupWriter(private val store: BackupStore, private val imageFile: (String) -> File?) {

    data class Result(val written: Int, val deleted: Int, val unchanged: Int)

    fun write(recipes: List<Recipe>, categories: List<String>, appVersion: String, now: Instant, incremental: Boolean = true): Result {
        val old = if (incremental) readManifest() else null
        val previous = old?.recipes?.associateBy { it.uuid }.orEmpty()
        var written = 0; var unchanged = 0; var deleted = 0
        val entries = mutableListOf<ManifestEntry>()

        // Keeps the copied photos out of gallery apps: Android's media index skips a folder holding a .nomedia file.
        // Written before any photo, so the scanner never sees the folder unmarked.
        if (recipes.any { !it.imageName.isNullOrEmpty() } && BackupFormat.NO_MEDIA !in store.list(BackupFormat.IMAGES)) {
            store.write("${BackupFormat.IMAGES}/${BackupFormat.NO_MEDIA}", ByteArray(0))
        }

        for (recipe in recipes.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })) {
            val image = recipe.imageName.takeIf { it.isNotEmpty() }?.let(imageFile)?.takeIf { it.isFile }
            val imagePath = image?.let { BackupFormat.imagePath(recipe.uuid) }
            val file = BackupFormat.recipePath(recipe.title, recipe.uuid)
            val imageKey = image?.let { "${it.name}:${it.length()}" } ?: ""
            val prev = previous[recipe.uuid]
            var json = BackupSerializer.toJsonLd(recipe, imagePath)
            var hash = sha256("$json|$imageKey")
            if (prev != null && prev.sha256 != hash) {
                // Devices that share a folder each cook on their own, so never write back an older cooked time than
                // the file holds. When that was the only difference the file now stays as it is.
                val theirs = cookedAt(prev.file)
                if (theirs > recipe.lastCookedAt) {
                    json = BackupSerializer.toJsonLd(recipe, imagePath, theirs)
                    hash = sha256("$json|$imageKey")
                }
            }

            if (prev == null || prev.sha256 != hash || prev.file != file) {
                store.write(file, json.toByteArray())
                if (image != null) store.copyIn(imagePath!!, image)
                if (prev != null && prev.file != file) store.delete(prev.file)
                if (prev?.image != null && imagePath == null) store.delete(prev.image)
                written++
            } else {
                unchanged++
            }
            entries += ManifestEntry(recipe.uuid, recipe.title, file, imagePath, recipe.updatedAt, hash)
        }

        val current = entries.associateBy { it.uuid }
        old?.recipes?.filter { it.uuid !in current }?.forEach { gone ->
            store.delete(gone.file)
            gone.image?.let(store::delete)
            deleted++
        }

        if (incremental) {
            // Files we own but no longer reference, e.g. after the manifest was lost.
            val files = entries.map { it.file.substringAfter('/') }.toSet()
            val images = entries.mapNotNull { it.image?.substringAfter('/') }.toSet()
            store.list(BackupFormat.RECIPES).filter { BackupFormat.isOwnedRecipeFile(it) && it !in files }.forEach { store.delete("${BackupFormat.RECIPES}/$it") }
            store.list(BackupFormat.IMAGES).filter { BackupFormat.isOwnedImageFile(it) && it !in images }.forEach { store.delete("${BackupFormat.IMAGES}/$it") }
        }

        val manifest = Manifest(
            appVersion = appVersion,
            exportedAt = now.toString(),
            categories = categories.distinct().sortedWith(String.CASE_INSENSITIVE_ORDER),
            recipes = entries,
        )
        store.write(BackupFormat.MANIFEST, (BackupFormat.json.encodeToString(Manifest.serializer(), manifest) + "\n").toByteArray())
        return Result(written, deleted, unchanged)
    }

    private fun cookedAt(file: String): Long = try {
        store.read(file)?.let { BackupSerializer.fromJsonLd(it.decodeToString(), file)?.recipe?.lastCookedAt } ?: 0
    } catch (e: Exception) {
        0
    }

    private fun readManifest(): Manifest? = try {
        store.read(BackupFormat.MANIFEST)?.let { BackupFormat.json.decodeFromString(Manifest.serializer(), it.decodeToString()) }
    } catch (e: Exception) {
        null
    }

    companion object {
        fun sha256(text: String): String =
            MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
