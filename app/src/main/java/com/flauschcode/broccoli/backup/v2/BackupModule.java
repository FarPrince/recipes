package com.flauschcode.broccoli.backup.v2;

import android.app.Application;

import com.flauschcode.broccoli.category.CategoryRepository;
import com.flauschcode.broccoli.recipe.RecipeRepository;
import com.flauschcode.broccoli.recipe.images.RecipeImageService;

import javax.inject.Singleton;

import dagger.Module;
import dagger.Provides;

@Module
public class BackupModule {

    @Provides
    @Singleton
    BackupPreferences backupPreferences(Application application) {
        return new BackupPreferences(application);
    }

    @Provides
    @Singleton
    BackupManager backupManager(Application application, RecipeRepository recipeRepository, CategoryRepository categoryRepository, RecipeImageService recipeImageService, BackupPreferences preferences) {
        return new BackupManager(application, recipeRepository, categoryRepository, recipeImageService, preferences);
    }

    @Provides
    @Singleton
    BackupScheduler backupScheduler(Application application, BackupPreferences preferences) {
        return new BackupScheduler(application, preferences);
    }
}
