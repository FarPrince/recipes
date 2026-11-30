package com.flauschcode.broccoli.recipe;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Update;

import java.util.List;

@Dao
public interface RecipeDAO {

    @Insert
    long insert(CoreRecipe recipe);

    @Update
    void update(CoreRecipe recipe);

    @Delete
    void delete(CoreRecipe recipe);

    /** Flips just the flag in SQL, so two quick taps flip it twice, without rewriting the recipe and its categories. */
    @Query("UPDATE recipes SET favorite = NOT favorite, updatedAt = :now WHERE recipeId = :recipeId")
    void toggleFavorite(long recipeId, long now);

    @Query("UPDATE recipes SET lastCookedAt = :at WHERE recipeId = :recipeId")
    void setCooked(long recipeId, long at);

    /** Takes a cooked time from elsewhere (another device's backup, the old log) only when it is later than ours. */
    @Query("UPDATE recipes SET lastCookedAt = :at WHERE uuid = :uuid AND lastCookedAt < :at")
    int setCookedIfLater(String uuid, long at);

    @Query("UPDATE recipes SET lastCookedAt = :at WHERE recipeId = :recipeId AND lastCookedAt < :at")
    int setCookedIfLater(long recipeId, long at);

    @Insert
    void insert(RecipeCategoryAssociation recipeCategoryAssociation);

    @Delete
    void delete(RecipeCategoryAssociation recipeCategoryAssociation);

    @Transaction
    @Query("SELECT * FROM recipes WHERE favorite IN (:favorite) ORDER BY title COLLATE NOCASE")
    LiveData<List<Recipe>> findAll(List<Boolean> favorite);

    @Transaction
    @Query(" SELECT recipes.* FROM recipes INNER JOIN recipes_with_categories ON recipes.recipeId = recipes_with_categories.recipeId WHERE recipes_with_categories.categoryId = :categoryId ORDER BY title COLLATE NOCASE")
    LiveData<List<Recipe>> filterBy(long categoryId);

    @Transaction
    @Query("SELECT * FROM recipes JOIN recipes_fts ON (recipes.recipeId = recipes_fts.docid) WHERE recipes_fts MATCH :term AND favorite IN (:favorite) ORDER BY SUBSTR(OFFSETS(recipes_fts), 1, 1), recipes.title COLLATE NOCASE")
    LiveData<List<Recipe>> searchFor(String term, List<Boolean> favorite);

    @Transaction
    @Query("SELECT recipes.* FROM recipes JOIN recipes_fts ON (recipes.recipeId = recipes_fts.docid) INNER JOIN recipes_with_categories ON recipes.recipeId = recipes_with_categories.recipeId WHERE recipes_with_categories.categoryId = :categoryId AND recipes_fts MATCH :term ORDER BY SUBSTR(OFFSETS(recipes_fts), 1, 1), recipes.title COLLATE NOCASE")
    LiveData<List<Recipe>> filterByAndSearchFor(long categoryId, String term);

    @Transaction
    @Query("SELECT * FROM recipes WHERE NOT EXISTS (SELECT * FROM recipes_with_categories WHERE recipeId = recipes.recipeId) ORDER BY title COLLATE NOCASE")
    LiveData<List<Recipe>> findUnassigned();

    @Transaction
    @Query("SELECT * FROM recipes JOIN recipes_fts ON (recipes.recipeId = recipes_fts.docid) WHERE recipes_fts MATCH :term AND NOT EXISTS (SELECT * FROM recipes_with_categories WHERE recipeId = recipes.recipeId) ORDER BY SUBSTR(OFFSETS(recipes_fts), 1, 1), recipes.title COLLATE NOCASE")
    LiveData<List<Recipe>> searchForUnassigned(String term);



    @Query("SELECT * FROM recipes_with_categories WHERE recipeId == :recipeId")
    List<RecipeCategoryAssociation> getCategoriesFor(long recipeId);

    @Transaction
    @Query("SELECT * FROM recipes")
    List<Recipe> findAll();

    @Transaction
    @Query("SELECT * FROM recipes WHERE uuid = :uuid LIMIT 1")
    Recipe findByUuid(String uuid);

    @Query("SELECT * FROM recipes WHERE recipeId = :recipeId LIMIT 1")
    @Transaction
    LiveData<Recipe> observe(long recipeId);

    @Query("SELECT * FROM recipes WHERE recipeId = :recipeId LIMIT 1")
    @Transaction
    Recipe findById(long recipeId);

}
