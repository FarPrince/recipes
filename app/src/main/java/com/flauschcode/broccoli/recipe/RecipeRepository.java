package com.flauschcode.broccoli.recipe;

import com.flauschcode.broccoli.backup.DataChanges;

import androidx.lifecycle.LiveData;

import com.flauschcode.broccoli.category.Category;
import com.flauschcode.broccoli.category.CategoryRepository;
import com.flauschcode.broccoli.recipe.images.RecipeImageService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import javax.inject.Inject;
import javax.inject.Singleton;

@Singleton
public class RecipeRepository {

    private final RecipeDAO recipeDAO;
    private final RecipeImageService recipeImageService;
    private final CategoryRepository categoryRepository;

    @Inject
    RecipeRepository(RecipeDAO recipeDAO, RecipeImageService recipeImageService, CategoryRepository categoryRepository) {
        this.recipeDAO = recipeDAO;
        this.recipeImageService = recipeImageService;
        this.categoryRepository = categoryRepository;
    }

    public LiveData<List<Recipe>> find(SearchCriteria criteria) {
        Category category = criteria.getCategory();
        String searchTerm = criteria.getSearchTerm();


        if (category.equals(categoryRepository.getAllRecipesCategory()) || category.equals(categoryRepository.getFavoritesCategory())) {
            List<Boolean> favoriteStates = getChosenFavoriteStates(category);
            return "".equals(searchTerm)? findAll(favoriteStates) : searchFor(searchTerm, favoriteStates);
        }

        if (category.equals(categoryRepository.getUnassignedRecipesCategory())) {
            return "".equals(searchTerm)? findUnassigned() : searchForUnassigned(searchTerm);
        }

        return "".equals(searchTerm)? filterBy(category) : filterByAndSearchFor(category, searchTerm);
    }

    private LiveData<List<Recipe>> findAll(List<Boolean> favoritesList) {
        return recipeDAO.findAll(favoritesList);
    }

    private LiveData<List<Recipe>> filterBy(Category category) {
        return recipeDAO.filterBy(category.getCategoryId());
    }

    private LiveData<List<Recipe>> searchFor(String term, List<Boolean> favoritesList) {
        String wildcardQuery = getSanitizedWildcardQuery(term);
        return recipeDAO.searchFor(wildcardQuery, favoritesList);
    }

    private LiveData<List<Recipe>> filterByAndSearchFor(Category category, String term) {
        String wildcardQuery = getSanitizedWildcardQuery(term);
        return recipeDAO.filterByAndSearchFor(category.getCategoryId(), wildcardQuery);
    }

    private LiveData<List<Recipe>> findUnassigned() {
        return recipeDAO.findUnassigned();
    }

    private LiveData<List<Recipe>> searchForUnassigned(String term) {
        String wildcardQuery = getSanitizedWildcardQuery(term);
        return recipeDAO.searchForUnassigned(wildcardQuery);
    }

    private static String getSanitizedWildcardQuery(String term) {
        String trailingDashesRemoved = term.replaceFirst("^-+", "");
        String quotesEscaped = trailingDashesRemoved.replace("\"", "");
        return String.format("%s*", quotesEscaped);
    }

    private List<Boolean> getChosenFavoriteStates(Category category) {
        List<Boolean> favoriteStates = new ArrayList<>();
        favoriteStates.add(Boolean.TRUE);
        if (!category.equals(categoryRepository.getFavoritesCategory())) {
            favoriteStates.add(Boolean.FALSE);
        }
        return favoriteStates;
    }

    /**
     * Saves an edit. The favourite flag and cooked time are not part of an edit, so the stored ones are kept: the
     * recipe may have been favourited or cooked while it was open in the editor.
     */
    public CompletableFuture<Long> insertOrUpdate(Recipe recipe) {
        return save(recipe, true, true);
    }

    /** Writes every field as given. @param touch whether to stamp updatedAt with now; restores keep the backup's timestamp. */
    public CompletableFuture<Long> insertOrUpdate(Recipe recipe, boolean touch) {
        return save(recipe, touch, false);
    }

    private CompletableFuture<Long> save(Recipe recipe, boolean touch, boolean keepFlags) {
        if (touch || recipe.getUpdatedAt() == 0) {
            recipe.setUpdatedAt(System.currentTimeMillis());
        }
        return CompletableFuture.supplyAsync(() -> {
            if (recipe.getRecipeId() == 0) {
                long recipeId = recipeDAO.insert(recipe.getCoreRecipe());
                recipe.getCategories().forEach(category -> recipeDAO.insert(new RecipeCategoryAssociation(recipeId, category.getCategoryId())));
                return recipeId;
            } else {
                Recipe stored = keepFlags ? recipeDAO.findById(recipe.getRecipeId()) : null;
                if (stored != null) {
                    recipe.setFavorite(stored.isFavorite());
                    recipe.setLastCookedAt(stored.getLastCookedAt());
                }
                recipeDAO.update(recipe.getCoreRecipe());
                List<RecipeCategoryAssociation> recipeCategoryAssociations = recipeDAO.getCategoriesFor(recipe.getRecipeId());
                recipeCategoryAssociations.forEach(recipeDAO::delete);
                recipe.getCategories().forEach(category -> recipeDAO.insert(new RecipeCategoryAssociation(recipe.getRecipeId(), category.getCategoryId())));
                return recipe.getRecipeId();
            }
        }).whenComplete((id, e) -> DataChanges.notifyChanged());
    }

    public CompletableFuture<Void> toggleFavorite(Recipe recipe) {
        return CompletableFuture.runAsync(() -> recipeDAO.toggleFavorite(recipe.getRecipeId(), System.currentTimeMillis()))
                .whenComplete((v, e) -> DataChanges.notifyChanged());
    }

    /** Notes that the recipe was opened in cooking mode now, for the "Recently cooked" sort. */
    public CompletableFuture<Void> markCooked(long recipeId) {
        return CompletableFuture.runAsync(() -> recipeDAO.setCooked(recipeId, System.currentTimeMillis()))
                .whenComplete((v, e) -> DataChanges.notifyChanged());
    }

    /** Runs on the caller's thread. Returns whether the time was taken; the caller reports the change to backups once. */
    public boolean takeCookedIfLater(String uuid, long at) {
        return recipeDAO.setCookedIfLater(uuid, at) > 0;
    }

    /** Runs on the caller's thread. Returns whether the time was taken; the caller reports the change to backups once. */
    public boolean takeCookedIfLater(long recipeId, long at) {
        return recipeDAO.setCookedIfLater(recipeId, at) > 0;
    }

    /**
     * Deletes the recipe but keeps its photo, so [restore] can bring it back exactly (same id, categories and photo).
     * Call [forgetImage] once undo is no longer offered.
     */
    public CompletableFuture<Void> deleteKeepingImage(Recipe recipe) {
        return CompletableFuture.runAsync(() -> recipeDAO.delete(recipe.getCoreRecipe())).whenComplete((v, e) -> DataChanges.notifyChanged());
    }

    public CompletableFuture<Void> restore(Recipe recipe) {
        return CompletableFuture.runAsync(() -> {
            recipeDAO.insert(recipe.getCoreRecipe());
            recipe.getCategories().forEach(category -> recipeDAO.insert(new RecipeCategoryAssociation(recipe.getRecipeId(), category.getCategoryId())));
        }).whenComplete((v, e) -> DataChanges.notifyChanged());
    }

    public void forgetImage(Recipe recipe) {
        if (!recipe.getImageName().isEmpty()) recipeImageService.deleteImage(recipe.getImageName());
    }

    public CompletableFuture<Void> delete(Recipe recipe) {
        return CompletableFuture.allOf(
                recipeImageService.deleteImage(recipe.getImageName()),
                CompletableFuture.runAsync(() -> recipeDAO.delete(recipe.getCoreRecipe()))
        ).whenComplete((v, e) -> DataChanges.notifyChanged());
    }

    /** Blocking lookup; null if the recipe does not exist. Kotlin callers use the suspending findById. */
    public Recipe findByIdBlocking(long recipeId) {
        return recipeDAO.findById(recipeId);
    }

    public CompletableFuture<Recipe> findByUuid(String uuid) {
        return CompletableFuture.supplyAsync(() -> recipeDAO.findByUuid(uuid));
    }

    public LiveData<Recipe> observe(long recipeId) {
        return recipeDAO.observe(recipeId);
    }

    public CompletableFuture<List<Recipe>> findAll() {
        return CompletableFuture.supplyAsync(recipeDAO::findAll);
    }

    public static class SearchCriteria {
        private Category category;
        private String searchTerm;

        public SearchCriteria(Category category, String searchTerm) {
            this.category = category;
            this.searchTerm = searchTerm;
        }

        public Category getCategory() {
            return category;
        }

        public String getSearchTerm() {
            return searchTerm;
        }

        public void setCategory(Category category) {
            this.category = category;
        }

        public void setSearchTerm(String searchTerm) {
            this.searchTerm = searchTerm;
        }
    }

}
