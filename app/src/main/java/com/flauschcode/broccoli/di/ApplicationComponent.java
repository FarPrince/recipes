package com.flauschcode.broccoli.di;

import com.flauschcode.broccoli.backup.v2.BackupManager;
import com.flauschcode.broccoli.backup.v2.BackupModule;
import com.flauschcode.broccoli.backup.v2.BackupPreferences;
import com.flauschcode.broccoli.backup.v2.BackupScheduler;
import com.flauschcode.broccoli.category.CategoryRepository;
import com.flauschcode.broccoli.recipe.RecipeRepository;
import com.flauschcode.broccoli.recipe.images.RecipeImageService;
import com.flauschcode.broccoli.recipe.importing.RecipeImportService;
import com.flauschcode.broccoli.recipe.ingredients.ScaledQuantityBuilder;
import com.flauschcode.broccoli.recipe.sharing.ShareableRecipeBuilder;
import com.flauschcode.broccoli.seasons.SeasonalCalendarHolder;

import android.app.Application;

import com.flauschcode.broccoli.BroccoliApplication;
import com.flauschcode.broccoli.recipe.RecipeModule;
import com.flauschcode.broccoli.seasons.SeasonsModule;

import javax.inject.Singleton;

import dagger.BindsInstance;
import dagger.Component;
import dagger.android.support.AndroidSupportInjectionModule;

@Singleton
@Component(modules = {
        ViewModelModule.class,
        ActivityModule.class,
        FragmentModule.class,
        AndroidSupportInjectionModule.class,
        DatabaseModule.class,
        RecipeModule.class,
        SeasonsModule.class,
        SupportModule.class,
        BackupModule.class
})
public interface ApplicationComponent {

    @Component.Builder
    interface Builder {

        @BindsInstance
        Builder application(Application application);

        Builder database(DatabaseModule databaseModule);

        ApplicationComponent build();
    }

    void inject(BroccoliApplication application);

    // Provision methods for the Compose UI and workers, which do not use member injection.
    Application application();
    RecipeRepository recipeRepository();
    CategoryRepository categoryRepository();
    RecipeImageService recipeImageService();
    RecipeImportService recipeImportService();
    SeasonalCalendarHolder seasonalCalendarHolder();
    ShareableRecipeBuilder shareableRecipeBuilder();
    ScaledQuantityBuilder scaledQuantityBuilder();
    BackupManager backupManager();
    BackupScheduler backupScheduler();
    BackupPreferences backupPreferences();
}
