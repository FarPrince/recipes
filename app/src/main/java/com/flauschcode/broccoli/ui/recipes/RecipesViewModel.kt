package com.flauschcode.broccoli.ui.recipes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.asFlow
import androidx.lifecycle.viewModelScope
import androidx.preference.PreferenceManager
import com.flauschcode.broccoli.category.Category
import com.flauschcode.broccoli.di.ApplicationComponent
import com.flauschcode.broccoli.recipe.Recipe
import com.flauschcode.broccoli.recipe.RecipeRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.combine
import com.flauschcode.broccoli.ui.details.withFavorite
import kotlinx.coroutines.future.await
import kotlinx.coroutines.launch
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class RecipeFilter(val category: Category, val query: String = "")

/** How the list is ordered. A–Z is how the database returns it. */
enum class RecipeSort(val key: String) { TITLE("title"), NEWEST("newest"), COOKED("cooked") }

@OptIn(ExperimentalCoroutinesApi::class)
class RecipesViewModel(graph: ApplicationComponent) : ViewModel() {
    private val repository = graph.recipeRepository()
    private val categoryRepository = graph.categoryRepository()
    private val app = graph.application()
    private val prefs = PreferenceManager.getDefaultSharedPreferences(app)
    val images = graph.recipeImageService()
    private val shareable = graph.shareableRecipeBuilder()

    val all: Category = categoryRepository.allRecipesCategory
    val favorites: Category = categoryRepository.favoritesCategory
    val unassigned: Category = categoryRepository.unassignedRecipesCategory

    val categories: StateFlow<List<Category>> =
        categoryRepository.findAll().asFlow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val filter = MutableStateFlow(RecipeFilter(preferredCategory()))

    val sort = MutableStateFlow(RecipeSort.entries.firstOrNull { it.key == prefs.getString("recipe-sort", null) } ?: RecipeSort.TITLE)

    val recipes: StateFlow<List<Recipe>?> = filter
        .flatMapLatest { f -> repository.find(RecipeRepository.SearchCriteria(f.category, f.query.trim())).asFlow() }
        .combine(sort) { list, order -> sorted(list, order) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun sorted(list: List<Recipe>, order: RecipeSort): List<Recipe> = when (order) {
        RecipeSort.TITLE -> list
        RecipeSort.NEWEST -> list.sortedByDescending { it.recipeId }
        RecipeSort.COOKED -> {
            val cooked = CookedLog.all(app)
            // Never-cooked recipes keep their A–Z order after the cooked ones.
            list.sortedByDescending { cooked[it.recipeId] ?: 0L }
        }
    }

    fun setSort(order: RecipeSort) {
        prefs.edit().putString("recipe-sort", order.key).apply()
        sort.value = order
    }

    fun toggleFavorite(recipe: Recipe) {
        repository.insertOrUpdate(recipe.withFavorite(!recipe.isFavorite))
    }

    /** Deletes right away; [done] gets the undo, and the commit that drops the photo once undo is gone. */
    fun deleteWithUndo(recipe: Recipe, done: (undo: () -> Unit, commit: () -> Unit) -> Unit) {
        viewModelScope.launch {
            repository.deleteKeepingImage(recipe).await()
            done({ repository.restore(recipe) }, { repository.forgetImage(recipe) })
        }
    }

    fun shareText(recipe: Recipe): Intent {
        val s = shareable.from(recipe)
        return Intent(Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_TEXT, s.plainText)
            if (s.imageUri != Uri.EMPTY) {
                putExtra(Intent.EXTRA_STREAM, s.imageUri); type = "image/*"; addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else type = "text/plain"
        }
    }

    private fun preferredCategory(): Category {
        val id = prefs.getString("preferred-category", null)?.toLongOrNull()
        return listOf(all, favorites).firstOrNull { it.categoryId == id } ?: all
    }

    fun setCategory(category: Category) = filter.update { it.copy(category = category) }
    fun setQuery(query: String) = filter.update { it.copy(query = query) }
    fun search(term: String) = filter.update { RecipeFilter(all, term) }
    /** Just that category's recipes, as when picking it from the category menu. */
    fun showCategory(category: Category) = filter.update { RecipeFilter(category) }
    fun clear() = filter.update { RecipeFilter(all) }
}
