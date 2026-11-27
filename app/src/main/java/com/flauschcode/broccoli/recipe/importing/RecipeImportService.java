package com.flauschcode.broccoli.recipe.importing;

import android.app.Application;
import android.util.Log;

import com.flauschcode.broccoli.R;
import com.flauschcode.broccoli.recipe.Recipe;
import com.flauschcode.broccoli.recipe.images.RecipeImageService;
import com.flauschcode.broccoli.recipe.importing.scraper.RecipeScraper;
import com.flauschcode.broccoli.recipe.importing.scraper.ScrapedRecipe;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

import java.io.IOException;
import java.net.URL;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import javax.inject.Inject;

public class RecipeImportService {

    private static final String USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36";

    private final Application application;
    private final RecipeImageService recipeImageService;

    @Inject
    public RecipeImportService(Application application, RecipeImageService recipeImageService) {
        this.application = application;
        this.recipeImageService = recipeImageService;
    }

    public CompletableFuture<Optional<Recipe>> importFrom(String url) {
        return CompletableFuture.supplyAsync(() -> {
            Document document;
            try {
                // Headers a browser sends; some sites refuse requests without them.
                document = Jsoup.connect(url).userAgent(USER_AGENT).timeout(20_000)
                        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8")
                        .header("Accept-Language", java.util.Locale.getDefault().toLanguageTag() + ",en;q=0.8")
                        .get();
            } catch (IOException e) {
                throw new CompletionException(e);
            }

            ScrapedRecipe scraped = new RecipeScraper(nutritionLabels()).scrape(document, url);
            if (scraped == null) {
                return Optional.empty();
            }
            return Optional.of(toRecipe(scraped));
        });
    }

    private Map<String, String> nutritionLabels() {
        Map<String, String> labels = new LinkedHashMap<>();
        labels.put("servingSize", application.getString(R.string.serving));
        labels.put("calories", application.getString(R.string.calories));
        labels.put("fatContent", application.getString(R.string.fat));
        labels.put("carbohydrateContent", application.getString(R.string.carbohydrates));
        labels.put("proteinContent", application.getString(R.string.protein));
        return labels;
    }

    private Recipe toRecipe(ScrapedRecipe scraped) {
        Recipe recipe = new Recipe();
        recipe.setTitle(scraped.getTitle());
        recipe.setDescription(scraped.getDescription());
        recipe.setServings(scraped.getServings());
        recipe.setPreparationTime(scraped.getPreparationTime());
        recipe.setIngredients(scraped.getIngredientsText());
        recipe.setDirections(scraped.getDirectionsText());
        recipe.setNutritionalValues(scraped.getNutritionalValues());
        recipe.setNotes(scraped.getNotes());
        recipe.setSource(scraped.getSource());

        if (scraped.getImageUrl() != null) {
            try {
                recipe.setImageName(recipeImageService.downloadImageToCache(new URL(scraped.getImageUrl())));
            } catch (IOException e) {
                Log.e(getClass().getName(), String.valueOf(e.getMessage()));
            }
        }
        return recipe;
    }

}
