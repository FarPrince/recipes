package com.flauschcode.broccoli.ui.recipes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.asFlow
import androidx.lifecycle.viewModelScope
import androidx.preference.PreferenceManager
import com.flauschcode.broccoli.category.Category
import com.flauschcode.broccoli.di.ApplicationComponent
import com.flauschcode.broccoli.recipe.Recipe
import com.flauschcode.broccoli.recipe.RecipeRepository
import com.flauschcode.broccoli.seasons.SeasonalFood
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class RecipeFilter(val category: Category, val query: String = "", val food: SeasonalFood? = null)

@OptIn(ExperimentalCoroutinesApi::class)
class RecipesViewModel(graph: ApplicationComponent) : ViewModel() {
    private val repository = graph.recipeRepository()
    private val categoryRepository = graph.categoryRepository()
    private val seasons = graph.seasonalCalendarHolder()
    private val app = graph.application()
    val images = graph.recipeImageService()

    val all: Category = categoryRepository.allRecipesCategory
    val favorites: Category = categoryRepository.favoritesCategory
    val seasonal: Category = categoryRepository.seasonalRecipesCategory
    val unassigned: Category = categoryRepository.unassignedRecipesCategory

    val categories: StateFlow<List<Category>> =
        categoryRepository.findAll().asFlow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val filter = MutableStateFlow(RecipeFilter(preferredCategory()))

    val recipes: StateFlow<List<Recipe>?> = filter
        .flatMapLatest { f -> repository.find(RecipeRepository.SearchCriteria(f.category, f.query.trim(), f.food?.terms ?: emptyList())).asFlow() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val seasonsConfigured: Boolean get() = seasons.get().isPresent

    private fun preferredCategory(): Category {
        val id = PreferenceManager.getDefaultSharedPreferences(app).getString("preferred-category", null)?.toLongOrNull()
        return listOf(all, seasonal, favorites).firstOrNull { it.categoryId == id } ?: all
    }

    fun setCategory(category: Category) = filter.update { it.copy(category = category, food = null) }
    fun setQuery(query: String) = filter.update { it.copy(query = query) }
    fun search(term: String) = filter.update { RecipeFilter(all, term) }
    fun setFood(food: SeasonalFood) = filter.update { RecipeFilter(all, "", food) }
    fun clearFood() = filter.update { it.copy(food = null) }
}
