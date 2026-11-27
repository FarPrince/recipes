package com.flauschcode.broccoli.ui.editor

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asFlow
import androidx.lifecycle.viewModelScope
import com.flauschcode.broccoli.category.Category
import com.flauschcode.broccoli.di.ApplicationComponent
import com.flauschcode.broccoli.recipe.Recipe
import com.flauschcode.broccoli.recipe.findById
import com.flauschcode.broccoli.recipe.sections.RecipeSections
import com.flauschcode.broccoli.ui.EditorRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.future.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

/** One editable row: an item, or a section header ("# Dough" when stored). */
data class EditLine(val id: Long, val text: String, val header: Boolean)

private val ids = AtomicLong()
fun editLine(text: String = "", header: Boolean = false) = EditLine(ids.incrementAndGet(), text, header)

fun parseLines(text: String): List<EditLine> = text.split('\n').filter { it.isNotBlank() }.map { line ->
    RecipeSections.headerTitle(line)?.let { editLine(it, true) } ?: editLine(line.trim())
}

fun serializeLines(lines: List<EditLine>): String =
    lines.filter { it.text.isNotBlank() }.joinToString("\n") { if (it.header) RecipeSections.header(it.text) else it.text.trim() }

class EditorViewModel(graph: ApplicationComponent, private val route: EditorRoute) : ViewModel() {
    private val repository = graph.recipeRepository()
    private val categoryRepository = graph.categoryRepository()
    private val importer = graph.recipeImportService()
    private val backup = graph.backupManager()
    val images = graph.recipeImageService()

    val allCategories: StateFlow<List<Category>> = categoryRepository.findAll().asFlow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var recipe = Recipe()
    val isNew get() = recipe.recipeId == 0L

    var title by mutableStateOf("")
    var description by mutableStateOf("")
    var servings by mutableStateOf("")
    var time by mutableStateOf("")
    var source by mutableStateOf("")
    var nutrition by mutableStateOf("")
    var notes by mutableStateOf("")
    val ingredients: SnapshotStateList<EditLine> = mutableStateListOf()
    val directions: SnapshotStateList<EditLine> = mutableStateListOf()
    val categories: SnapshotStateList<Category> = mutableStateListOf()
    var imageName by mutableStateOf("")
        private set

    var loading by mutableStateOf(route.id != 0L || route.duplicateOf != 0L || route.importUrl != null || route.sharedFile != null)
        private set
    var message by mutableStateOf<Int?>(null)

    private var snapshot by mutableStateOf("")
    private var newImageName: String? = null
    private var oldImageName: String? = null
    private var saved = false

    init {
        viewModelScope.launch {
            when {
                route.id != 0L -> repository.findById(route.id)?.let { fill(it) }
                route.duplicateOf != 0L -> repository.findById(route.duplicateOf)?.let { original ->
                    val copy = Recipe(original)
                    copy.title = original.title
                    if (original.imageName.isNotEmpty()) {
                        val name = images.copyImage(images.getUri(original.imageName)).await()
                        newImageName = name
                        copy.imageName = name
                    }
                    fill(copy)
                    snapshot = ""
                }
                route.importUrl != null -> {
                    source = route.importUrl
                    val imported = try { importer.importFrom(route.importUrl).await().orElse(null) } catch (e: Exception) { null }
                    if (imported != null) {
                        fill(imported); newImageName = imported.imageName.takeIf { it.isNotEmpty() }
                    } else {
                        message = com.flauschcode.broccoli.R.string.recipe_could_not_be_imported_message
                    }
                    snapshot = ""
                }
                route.sharedFile != null -> {
                    val shared = try { withContext(Dispatchers.IO) { backup.loadSharedRecipe(Uri.parse(route.sharedFile)) } } catch (e: Exception) { null }
                    if (shared != null) {
                        fill(shared); newImageName = shared.imageName.takeIf { it.isNotEmpty() }
                    } else {
                        message = com.flauschcode.broccoli.R.string.recipe_could_not_be_read_message
                    }
                    snapshot = ""
                }
            }
            if (route.id != 0L) snapshot = state()
            loading = false
        }
    }

    private fun fill(r: Recipe) {
        recipe = r
        title = r.title; description = r.description; servings = r.servings; time = r.preparationTime; source = r.source
        nutrition = r.nutritionalValues; notes = r.notes
        ingredients.clear(); ingredients.addAll(parseLines(r.ingredients))
        directions.clear(); directions.addAll(parseLines(r.directions))
        categories.clear(); categories.addAll(r.categories)
        imageName = r.imageName
    }

    private fun state() = listOf(title, description, servings, time, source, nutrition, notes, serializeLines(ingredients), serializeLines(directions), imageName, categories.map { it.categoryId }.sorted().toString()).joinToString("\u0000")

    val dirty: Boolean get() = !loading && state() != snapshot && (title.isNotBlank() || ingredients.isNotEmpty() || directions.isNotEmpty() || !isNew)

    fun toggleCategory(category: Category) {
        if (categories.any { it.categoryId == category.categoryId }) categories.removeAll { it.categoryId == category.categoryId } else categories.add(category)
    }

    fun addCategory(name: String) {
        viewModelScope.launch {
            val created = withContext(Dispatchers.IO) { categoryRepository.findOrCreate(name.trim()) }
            if (categories.none { it.categoryId == created.categoryId }) categories.add(created)
        }
    }

    // --- image ---------------------------------------------------------------------------------------------------

    private fun releaseImages() {
        newImageName?.let { images.deleteTemporaryImage(it) }
        newImageName = null
        if (oldImageName == null && imageName.isNotEmpty()) oldImageName = imageName
    }

    /** A file for the camera to write into. */
    fun cameraTarget(): Pair<Uri, String> {
        val uri = images.createTemporaryImage()
        return uri to uri.lastPathSegment!!
    }

    fun photoTaken(name: String) { releaseImages(); newImageName = name; imageName = name }

    fun photoPicked(uri: Uri) {
        viewModelScope.launch {
            releaseImages()
            val name = images.copyImage(uri).await()
            newImageName = name
            imageName = name
        }
    }

    fun removePhoto() { releaseImages(); imageName = "" }

    // --- save ----------------------------------------------------------------------------------------------------

    fun save(done: (Long, Boolean) -> Unit) {
        val r = recipe
        r.title = title.trim(); r.description = description.trim(); r.servings = servings.trim(); r.preparationTime = time.trim()
        r.source = source.trim(); r.nutritionalValues = nutrition.trim(); r.notes = notes.trim()
        r.ingredients = serializeLines(ingredients); r.directions = serializeLines(directions)
        r.categories = ArrayList(categories)
        r.imageName = imageName
        val wasNew = r.recipeId == 0L
        viewModelScope.launch {
            try {
                oldImageName?.takeIf { it != imageName }?.let { images.deleteImage(it).await() }
                newImageName?.takeIf { it == imageName }?.let { images.moveImage(it).await() }
                val id = repository.insertOrUpdate(r).await()
                saved = true
                snapshot = state()
                done(id, wasNew)
            } catch (e: Exception) {
                message = com.flauschcode.broccoli.R.string.recipe_could_not_be_saved_message
            }
        }
    }

    override fun onCleared() {
        if (!saved) newImageName?.let { images.deleteTemporaryImage(it) }
    }
}
