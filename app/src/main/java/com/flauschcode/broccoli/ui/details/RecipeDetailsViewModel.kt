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
import kotlinx.coroutines.withContext

class RecipeDetailsViewModel(graph: ApplicationComponent, id: Long) : ViewModel() {
    private val repository = graph.recipeRepository()
    private val backup = graph.backupManager()
    private val shareable = graph.shareableRecipeBuilder()
    val images = graph.recipeImageService()
    val scaler = graph.scaledQuantityBuilder()
    private val app = graph.application()

    val recipe: StateFlow<Recipe?> = repository.observe(id).asFlow().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun baseServings(recipe: Recipe): Servings? = Servings.createFrom(recipe.servings).orElse(null)?.takeIf { recipe.servings.isNotBlank() && it.quantity > 0 }

    fun toggleFavorite() {
        val r = recipe.value ?: return
        repository.setFavorite(r, !r.isFavorite)
    }

    /** Notes that the recipe was opened in cooking mode, for the "Recently cooked" sort. */
    fun markCooked() {
        recipe.value?.let { repository.markCooked(it.recipeId) }
    }

    /** Deletes right away; [done] gets the undo, and the commit that drops the photo once undo is gone. */
    fun deleteWithUndo(done: (undo: () -> Unit, commit: () -> Unit) -> Unit) {
        recipe.value?.let { repository.deleteWithUndo(viewModelScope, it, done) }
    }

    fun shareText(): Intent? = recipe.value?.let(shareable::sendIntent)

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
