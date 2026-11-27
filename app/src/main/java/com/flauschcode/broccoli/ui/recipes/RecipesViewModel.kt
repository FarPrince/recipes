package com.flauschcode.broccoli.ui.recipes

import androidx.lifecycle.ViewModel
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import com.flauschcode.broccoli.recipe.cooking.RecipeTimes

/** [maxMinutes]: only recipes that fit in that much time; null for any. */
data class RecipeFilter(val category: Category, val query: String = "", val maxMinutes: Int? = null)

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

    /**
     * The grid's scroll state lives here so it outlasts the list screen while a recipe is open. The grid remembers
     * which column each card went in; a fresh state only has the scroll position, so coming back would lay the
     * columns out again from the middle and then shuffle cards between them on the way back up.
     */
    val grid = LazyStaggeredGridState()

    private var dealtFor: Any? = null
    private var dealtAt = 0L

    /** When the cards were last dealt in: now, if what the list shows has changed since; else the last time. */
    fun dealFor(shown: Any): Long {
        if (shown != dealtFor) { dealtFor = shown; dealtAt = android.os.SystemClock.uptimeMillis() }
        return dealtAt
    }

    val filter = MutableStateFlow(RecipeFilter(preferredCategory()))

    val sort = MutableStateFlow(RecipeSort.entries.firstOrNull { it.key == prefs.getString("recipe-sort", null) } ?: RecipeSort.TITLE)

    /** Whether a time limit still shows recipes that have no time written down. */
    val includeUntimed = MutableStateFlow(prefs.getBoolean("time-include-untimed", false))

    val recipes: StateFlow<List<Recipe>?> = filter
        .map { it.category to it.query.trim() }
        .distinctUntilChanged()
        .flatMapLatest { (category, query) -> repository.find(RecipeRepository.SearchCriteria(category, query)).asFlow() }
        .combine(sort) { list, order -> sorted(list, order) }
        .combine(filter.map { it.maxMinutes }.distinctUntilChanged()) { list, max -> list to max }
        .combine(includeUntimed) { (list, max), untimed ->
            if (max == null) list
            else list.filter { r -> RecipeTimes.minutes(r.preparationTime)?.let { it <= max } ?: untimed }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setMaxMinutes(minutes: Int?) = filter.update { it.copy(maxMinutes = minutes) }

    fun setIncludeUntimed(include: Boolean) {
        prefs.edit().putBoolean("time-include-untimed", include).apply()
        includeUntimed.value = include
    }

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
    /** Picking the category that is already chosen goes back to all recipes. */
    fun toggleCategory(category: Category) = filter.update { it.copy(category = if (it.category == category) all else category) }
    /** Just that category's recipes, as when picking it from the category menu. */
    fun showCategory(category: Category) = filter.update { RecipeFilter(category) }
    fun clear() = filter.update { RecipeFilter(all) }
}
