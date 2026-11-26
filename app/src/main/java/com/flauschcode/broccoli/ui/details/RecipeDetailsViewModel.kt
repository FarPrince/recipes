package com.flauschcode.broccoli.ui.details

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asFlow
import androidx.lifecycle.viewModelScope
import com.flauschcode.broccoli.di.ApplicationComponent
import com.flauschcode.broccoli.recipe.Recipe
import com.flauschcode.broccoli.recipe.cooking.Servings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.future.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RecipeDetailsViewModel(graph: ApplicationComponent, id: Long) : ViewModel() {
    private val repository = graph.recipeRepository()
    private val backup = graph.backupManager()
    private val shareable = graph.shareableRecipeBuilder()
    private val seasons = graph.seasonalCalendarHolder()
    val images = graph.recipeImageService()
    val scaler = graph.scaledQuantityBuilder()
    private val app = graph.application()

    val recipe: StateFlow<Recipe?> = repository.observe(id).asFlow().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun baseServings(recipe: Recipe): Servings? = Servings.createFrom(recipe.servings).orElse(null)?.takeIf { recipe.servings.isNotBlank() && it.quantity > 0 }

    private val seasonalPattern: Regex? by lazy {
        val terms = seasons.get().map { it.searchTermsForCurrentMonth }.orElse(emptySet())
        if (terms.isEmpty()) null else Regex(terms.joinToString("|") { Regex.escape(it) + "(\\W|$)" }, RegexOption.IGNORE_CASE)
    }

    fun isSeasonal(text: String) = seasonalPattern?.containsMatchIn(text) == true

    fun toggleFavorite() {
        val r = recipe.value ?: return
        r.isFavorite = !r.isFavorite
        repository.insertOrUpdate(r)
    }

    fun delete(done: () -> Unit) {
        val r = recipe.value ?: return
        viewModelScope.launch { repository.delete(r).await(); done() }
    }

    fun shareText(): Intent? {
        val r = recipe.value ?: return null
        val s = shareable.from(r)
        return Intent(Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_TEXT, s.plainText)
            if (s.imageUri != Uri.EMPTY) {
                putExtra(Intent.EXTRA_STREAM, s.imageUri)
                type = "image/*"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else {
                type = "text/plain"
            }
        }
    }

    suspend fun shareFile(): Intent? {
        val r = recipe.value ?: return null
        return withContext(Dispatchers.IO) { backup.shareRecipe(r) }
    }

    suspend fun exportPdf(target: Uri, scale: Float): Boolean {
        val r = recipe.value ?: return false
        return withContext(Dispatchers.IO) {
            try {
                app.contentResolver.openOutputStream(target, "wt")!!.use { PdfExporter(app, images, scaler).write(r, scale, it) }
                true
            } catch (e: Exception) {
                false
            }
        }
    }
}
