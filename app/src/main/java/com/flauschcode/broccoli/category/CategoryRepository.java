package com.flauschcode.broccoli.category;

import com.flauschcode.broccoli.backup.DataChanges;

import android.app.Application;

import androidx.lifecycle.LiveData;

import com.flauschcode.broccoli.R;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import javax.inject.Inject;
import javax.inject.Singleton;

@Singleton
public class CategoryRepository {

    private CategoryDAO categoryDAO;
    private LiveData<List<Category>> allCategories;

    private final Category categoryAll;
    private final Category categoryFavorites;
    private final Category categoryUnassigned;

    @Inject
    CategoryRepository(Application application, CategoryDAO categoryDAO) {
        this.categoryDAO = categoryDAO;

        allCategories = categoryDAO.findAll();
        categoryAll = new Category(-1, application.getString(R.string.all_recipes));
        categoryFavorites = new Category(-2, application.getString(R.string.favorites));
        categoryUnassigned = new Category(-3, application.getString(R.string.unassigned) );
    }

    public LiveData<List<Category>> findAll() {
        return allCategories;
    }

    public CompletableFuture<List<Category>> getAll() {
        return CompletableFuture.supplyAsync(categoryDAO::getAll);
    }

    /** Returns the category called [name], creating it if needed. Must not run on the main thread. */
    public Category findOrCreate(String name) {
        Category existing = categoryDAO.searchByName(name);
        if (existing != null) {
            return existing;
        }
        Category category = new Category(name);
        categoryDAO.insert(category);
        return categoryDAO.searchByName(name);
    }

    public void delete(Category category) {
        CompletableFuture.runAsync(() -> categoryDAO.delete(category)).whenComplete((v, e) -> DataChanges.notifyChanged());
    }

    /** Deletes the category and hands back what [restore] needs to undo it: the category and its recipe links. */
    public CompletableFuture<Runnable> deleteWithUndo(Category category) {
        return CompletableFuture.supplyAsync(() -> {
            List<com.flauschcode.broccoli.recipe.RecipeCategoryAssociation> links = categoryDAO.linksFor(category.getCategoryId());
            categoryDAO.delete(category);
            Runnable undo = () -> CompletableFuture.runAsync(() -> {
                categoryDAO.insert(category);
                categoryDAO.insertLinks(links);
            }).whenComplete((v, e) -> DataChanges.notifyChanged());
            return undo;
        }).whenComplete((v, e) -> DataChanges.notifyChanged());
    }

    public CompletableFuture<Void> insertOrUpdate(Category category) {
        CompletableFuture<Void> future = category.getCategoryId() == 0
                ? CompletableFuture.runAsync(() -> categoryDAO.insert(category))
                : CompletableFuture.runAsync(() -> categoryDAO.update(category));
        return future.whenComplete((v, e) -> DataChanges.notifyChanged());
    }

    public CompletableFuture<List<Category>> retainExisting(List<Category> categories) {
        return CompletableFuture.supplyAsync(() -> categories.stream()
                    .map(category -> categoryDAO.searchByName(category.getName()))
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList()));
    }

    public CompletableFuture<List<Category>> retainNonExisting(List<Category> categories) {
        return CompletableFuture.supplyAsync(() -> categories.stream()
                .filter(category -> categoryDAO.searchByName(category.getName()) == null)
                .collect(Collectors.toList()));
    }

    public Category getAllRecipesCategory() {
        return categoryAll;
    }

    public Category getFavoritesCategory() {
        return categoryFavorites;
    }

    public Category getUnassignedRecipesCategory() {
        return categoryUnassigned;
    }

}
