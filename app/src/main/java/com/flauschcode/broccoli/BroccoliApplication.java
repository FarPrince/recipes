package com.flauschcode.broccoli;

import android.app.Application;
import android.os.StrictMode;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.preference.PreferenceManager;

import com.flauschcode.broccoli.di.ApplicationComponent;
import com.flauschcode.broccoli.di.DaggerApplicationComponent;
import com.flauschcode.broccoli.di.DatabaseModule;

public class BroccoliApplication extends Application {

    public static final String THEME_KEY = "theme";

    private ApplicationComponent component;

    public ApplicationComponent getComponent() {
        return component;
    }

    @Override
    public void onCreate() {
        super.onCreate();

        if (BuildConfig.DEBUG) {
            StrictMode.enableDefaults();
            StrictMode.allowThreadDiskReads();
            StrictMode.allowThreadDiskWrites();
        }

        component = DaggerApplicationComponent.builder()
                .application(this)
                .database(new DatabaseModule(this))
                .build();
        component.backupScheduler().install();
        new Thread(() -> {
            // Only the "Recently cooked" order depends on it; never worth failing the launch over.
            try {
                com.flauschcode.broccoli.recipe.OldCookedLog.moveInto(this, component.recipeRepository());
            } catch (Exception e) {
                android.util.Log.w("cooked-log", "Could not move the old cooked times", e);
            }
        }, "cooked-log").start();

        // Only the open source licence screen still uses AppCompat; keep it in the chosen theme.
        String theme = PreferenceManager.getDefaultSharedPreferences(this)
                .getString(THEME_KEY, getString(R.string.MODE_NIGHT_FOLLOW_SYSTEM));
        if (getString(R.string.MODE_NIGHT_NO).equals(theme)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        } else if (getString(R.string.MODE_NIGHT_YES).equals(theme)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        }
    }

}
