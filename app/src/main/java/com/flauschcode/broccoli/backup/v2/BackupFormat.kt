package com.flauschcode.broccoli.backup.v2

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * "broccoli-backup" v1: a plain folder (or the same tree inside a zip) that any tool can read.
 *
 * ```
 * manifest.json
 * recipes/<slug>-<uuid8>.json   schema.org Recipe JSON-LD, plus a "broccoli" object with the exact app fields
 * images/<uuid8>.jpg
 * ```
 */
object BackupFormat {
    const val FORMAT = "broccoli-backup"
    const val VERSION = 1
    const val MANIFEST = "manifest.json"
    const val RECIPES = "recipes"
    const val IMAGES = "images"
    const val NO_MEDIA = ".nomedia"

    val json = Json { prettyPrint = true; prettyPrintIndent = "  "; ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }

    private val RECIPE_FILE = Regex("""^[a-z0-9-]*-[0-9a-f]{8}\.json$""")
    private val IMAGE_FILE = Regex("""^[0-9a-f]{8}\.jpg$""")

    fun short(uuid: String) = uuid.replace("-", "").lowercase().take(8).padEnd(8, '0')

    fun slug(title: String): String {
        val ascii = java.text.Normalizer.normalize(title.lowercase(), java.text.Normalizer.Form.NFKD)
            .replace(Regex("\\p{M}+"), "").replace("ß", "ss")
        return ascii.replace(Regex("[^a-z0-9]+"), "-").trim('-').take(40).trim('-').ifEmpty { "recipe" }
    }

    fun recipePath(title: String, uuid: String) = "$RECIPES/${slug(title)}-${short(uuid)}.json"
    fun imagePath(uuid: String) = "$IMAGES/${short(uuid)}.jpg"

    /** Files the writer owns; anything else in the folder is left alone. */
    fun isOwnedRecipeFile(name: String) = RECIPE_FILE.matches(name)
    fun isOwnedImageFile(name: String) = IMAGE_FILE.matches(name)
}

@Serializable
data class Manifest(
    val format: String = BackupFormat.FORMAT,
    val version: Int = BackupFormat.VERSION,
    val appVersion: String = "",
    val exportedAt: String = "",
    val categories: List<String> = emptyList(),
    val recipes: List<ManifestEntry> = emptyList(),
)

@Serializable
data class ManifestEntry(
    val uuid: String,
    val title: String = "",
    val file: String,
    val image: String? = null,
    val updatedAt: Long = 0,
    val sha256: String = "",
)
