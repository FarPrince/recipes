package com.flauschcode.broccoli;

import androidx.annotation.NonNull;
import androidx.room.migration.AutoMigrationSpec;
import androidx.sqlite.db.SupportSQLiteDatabase;

import androidx.room.AutoMigration;
import androidx.room.Database;
import androidx.room.RoomDatabase;

import com.flauschcode.broccoli.category.Category;
import com.flauschcode.broccoli.category.CategoryDAO;
import com.flauschcode.broccoli.recipe.CoreRecipe;
import com.flauschcode.broccoli.recipe.CoreRecipeFts;
import com.flauschcode.broccoli.recipe.RecipeCategoryAssociation;
import com.flauschcode.broccoli.recipe.RecipeDAO;

@Database(
        version = 5,
        entities = {
                CoreRecipe.class,
                Category.class,
                RecipeCategoryAssociation.class,
                CoreRecipeFts.class
        },
        autoMigrations = {
                @AutoMigration(from = 1, to = 2),
                @AutoMigration(from = 2, to = 3),
                @AutoMigration(from = 3, to = 4, spec = BroccoliDatabase.Migration3To4.class),
                @AutoMigration(from = 4, to = 5, spec = BroccoliDatabase.Migration4To5.class)
        }
)
public abstract class BroccoliDatabase extends RoomDatabase {

    /** Gives every existing recipe a random v4 UUID and an updatedAt of "now". */
    public static class Migration3To4 implements AutoMigrationSpec {
        static final String BACKFILL_UUID = "UPDATE recipes SET uuid = lower(hex(randomblob(4)) || '-' || hex(randomblob(2)) || '-4' || substr(hex(randomblob(2)), 2) || '-' || substr('89ab', 1 + (abs(random()) % 4), 1) || substr(hex(randomblob(2)), 2) || '-' || hex(randomblob(6))) WHERE uuid = ''";
        static final String BACKFILL_UPDATED_AT = "UPDATE recipes SET updatedAt = CAST(strftime('%s', 'now') AS INTEGER) * 1000 WHERE updatedAt = 0";

        @Override
        public void onPostMigrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL(BACKFILL_UUID);
            db.execSQL(BACKFILL_UPDATED_AT);
        }
    }

    /** Adds lastCookedAt, and turns the NULL text some older rows hold into empty text. */
    public static class Migration4To5 implements AutoMigrationSpec {
        static final String[] TEXT = {"title", "imageName", "description", "servings", "preparationTime", "source", "ingredients", "directions", "nutritionalValues", "notes"};

        @Override
        public void onPostMigrate(@NonNull SupportSQLiteDatabase db) {
            for (String column : TEXT) {
                db.execSQL("UPDATE recipes SET " + column + " = '' WHERE " + column + " IS NULL");
            }
        }
    }

    public abstract RecipeDAO recipeDAO();
    public abstract CategoryDAO categoryDAO();

}
