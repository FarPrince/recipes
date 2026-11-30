package com.flauschcode.broccoli.backup.v2

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.flauschcode.broccoli.BuildConfig
import com.flauschcode.broccoli.category.Category
import com.flauschcode.broccoli.category.CategoryRepository
import com.flauschcode.broccoli.backup.DataChanges
import com.flauschcode.broccoli.recipe.Recipe
import com.flauschcode.broccoli.recipe.RecipeRepository
import com.flauschcode.broccoli.recipe.images.RecipeImageService
import java.io.File
import java.io.FileOutputStream
import java.time.Instant

/** All backup and restore operations. Every method blocks; call from a background thread or Dispatchers.IO. */
class BackupManager(
    private val app: Application,
    private val recipeRepository: RecipeRepository,
    private val categoryRepository: CategoryRepository,
    private val images: RecipeImageService,
    val preferences: BackupPreferences,
) {

    private fun recipes(): List<Recipe> = recipeRepository.findAll().get() ?: emptyList()
    private fun categoryNames(): List<String> = categoryRepository.getAll().get().orEmpty().map { it.name }
    private fun writer(store: BackupStore) = BackupWriter(store) { name -> images.findImage(name) }

    /** Mirrors the library into the chosen folder, writing only what changed. */
    fun backupToFolder(): BackupWriter.Result {
        val uri = preferences.folderUri ?: throw IllegalStateException("No backup folder chosen")
        return try {
            writer(DocumentTreeStore(app, uri)).write(recipes(), categoryNames(), BuildConfig.VERSION_NAME, Instant.now()).also {
                preferences.lastBackupAt = System.currentTimeMillis()
                preferences.lastError = null
            }
        } catch (e: Exception) {
            preferences.lastError = e.message ?: e.javaClass.simpleName
            throw e
        }
    }

    /** Writes the whole library as one zip with the same layout as the folder. */
    fun exportZip(target: Uri) {
        val out = app.contentResolver.openOutputStream(target, "wt") ?: throw IllegalStateException("Cannot write $target")
        ZipWriteStore(out).use { writer(it).write(recipes(), categoryNames(), BuildConfig.VERSION_NAME, Instant.now(), incremental = false) }
    }

    fun suggestedZipName(): String = "broccoli-backup-${java.time.LocalDate.now()}.zip"

    /** Restores a backup folder ([isFolder]) or a file: a v1 zip, a .broccoli-archive or a single .broccoli recipe. */
    fun restore(uri: Uri, isFolder: Boolean): MergeSummary {
        if (isFolder) {
            val store = DocumentTreeStore(app, uri)
            return apply(BackupReader(store).read(), store)
        }
        return withExtracted(uri) { dir ->
            val root = Zips.backupRoot(dir)
            if (root != null) apply(BackupReader(FileStore(root)).read(), FileStore(root))
            else {
                val legacy = LegacyReader(dir)
                if (!legacy.canRead()) throw IllegalArgumentException("Not a Broccoli backup")
                apply(legacy.read(), FileStore(dir))
            }
        }
    }

    private fun <T> withExtracted(uri: Uri, block: (File) -> T): T {
        val dir = File(app.cacheDir, "restore-${System.nanoTime()}")
        try {
            val ok = app.contentResolver.openInputStream(uri)?.use { Zips.extract(it, dir) } ?: false
            if (!ok) throw IllegalArgumentException("Not a zip file")
            return block(dir)
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun apply(contents: BackupContents, store: BackupStore): MergeSummary {
        val categories = mutableMapOf<String, Category>()
        fun category(name: String) = categories.getOrPut(name.lowercase()) { categoryRepository.findOrCreate(name) }
        contents.categories.forEach(::category)

        val existing = recipes().map { ExistingRecipe(it.recipeId, it.uuid, it.updatedAt, it.title, it.source, it.imageName, it.lastCookedAt) }
        val actions = RestoreMerger.plan(existing, contents.items)
        var cookedTaken = false
        for (action in actions) {
            val item = action.item
            if (action is MergeAction.Skip) {
                // Ours is as new, but the backup's device may have cooked it since.
                if (item.hasIdentity && item.recipe.lastCookedAt > 0 && recipeRepository.takeCookedIfLater(item.recipe.uuid, item.recipe.lastCookedAt)) cookedTaken = true
                continue
            }
            val recipe = item.recipe
            recipe.categories = ArrayList(item.categoryNames.map(::category))
            recipe.imageName = item.imagePath?.let { importImage(store, it) } ?: ""
            if (action is MergeAction.Update) {
                recipe.recipeId = action.existing.id
                // Cooking is not an edit, so the newer edit does not decide it: keep whichever was cooked last.
                recipe.lastCookedAt = maxOf(recipe.lastCookedAt, action.existing.lastCookedAt)
                if (action.existing.imageName.isNotEmpty() && action.existing.imageName != recipe.imageName) images.deleteImage(action.existing.imageName)
            } else {
                recipe.recipeId = 0
            }
            recipeRepository.insertOrUpdate(recipe, !item.hasIdentity).get()
        }
        if (cookedTaken) DataChanges.notifyChanged()
        return RestoreMerger.summarize(actions)
    }

    /** Copies an image out of the backup into the app's image folder and returns its name. */
    private fun importImage(store: BackupStore, path: String): String? = try {
        store.open(path)?.use { input ->
            val tmp = images.createTemporaryImageFileInCache()
            FileOutputStream(tmp).use { input.copyTo(it) }
            images.moveImage(tmp.name).get()
            tmp.name
        }
    } catch (e: Exception) {
        null
    }

    // --- single recipes -------------------------------------------------------------------------------------------

    /** A one-recipe backup zip for sharing, readable by [loadSharedRecipe] and by any zip tool. */
    fun shareRecipe(recipe: Recipe): Intent {
        val dir = File(app.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, BackupFormat.slug(recipe.title) + ".broccoli.zip")
        FileOutputStream(file).use { out ->
            // Whether the sender likes or has cooked it is theirs, not part of the recipe.
            val shared = Recipe(recipe).apply { uuid = recipe.uuid; updatedAt = recipe.updatedAt; isFavorite = false; lastCookedAt = 0 }
            ZipWriteStore(out).use { writer(it).write(listOf(shared), recipe.categories.map { c -> c.name }, BuildConfig.VERSION_NAME, Instant.now(), incremental = false) }
        }
        val uri = FileProvider.getUriForFile(app, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /**
     * Reads a shared recipe (new zip or legacy .broccoli) for the editor: not favourite, only categories that exist,
     * the image as a temporary file that is kept when the recipe is saved.
     */
    fun loadSharedRecipe(uri: Uri): Recipe? = withExtracted(uri) { dir ->
        val root = Zips.backupRoot(dir)
        val (contents, store) = if (root != null) BackupReader(FileStore(root)).read() to FileStore(root) else LegacyReader(dir).read() to FileStore(dir)
        val item = contents.items.firstOrNull() ?: return@withExtracted null
        val recipe = Recipe(item.recipe)
        recipe.isFavorite = false
        recipe.updatedAt = 0
        recipe.lastCookedAt = 0
        recipe.recipeId = 0
        recipe.categories = ArrayList(categoryRepository.retainExisting(item.categoryNames.map { Category(it) }).get())
        recipe.imageName = item.imagePath?.let { path ->
            store.open(path)?.use { input ->
                val tmp = images.createTemporaryImageFileInCache()
                FileOutputStream(tmp).use { input.copyTo(it) }
                tmp.name
            }
        } ?: ""
        recipe
    }
}
