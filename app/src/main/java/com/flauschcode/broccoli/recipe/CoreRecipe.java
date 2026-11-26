package com.flauschcode.broccoli.recipe;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Entity(tableName = "recipes", indices = {@Index("uuid")})
public class CoreRecipe implements Serializable {

    @PrimaryKey(autoGenerate = true)
    private long recipeId = 0;
    private String title = "";
    private String imageName = "";
    private String description = "";
    private String servings = "";
    private String preparationTime = "";
    private String source = "";

    private String ingredients = "";
    private String directions = "";

    private String nutritionalValues = "";

    private String notes = "";

    private boolean favorite = false;

    /** Stable identity across devices and backups. */
    @NonNull
    @ColumnInfo(defaultValue = "")
    private String uuid = UUID.randomUUID().toString();

    /** Epoch millis of the last user edit, used to resolve restores (newer wins). */
    @ColumnInfo(defaultValue = "0")
    private long updatedAt = 0;

    @NonNull
    public String getUuid() {
        return uuid;
    }

    public void setUuid(@NonNull String uuid) {
        this.uuid = uuid;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(long updatedAt) {
        this.updatedAt = updatedAt;
    }

    /** A copy with a new identity, for "duplicate recipe". */
    public CoreRecipe duplicate() {
        CoreRecipe copy = new CoreRecipe();
        copy.title = title;
        copy.imageName = imageName;
        copy.description = description;
        copy.servings = servings;
        copy.preparationTime = preparationTime;
        copy.source = source;
        copy.ingredients = ingredients;
        copy.directions = directions;
        copy.nutritionalValues = nutritionalValues;
        copy.notes = notes;
        copy.favorite = favorite;
        return copy;
    }

    public long getRecipeId() {
        return recipeId;
    }

    public void setRecipeId(long recipeId) {
        this.recipeId = recipeId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getImageName() {
        return imageName;
    }

    public void setImageName(String imageName) {
        this.imageName = imageName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getServings() {
        return servings;
    }

    public void setServings(String servings) {
        this.servings = servings;
    }

    public String getPreparationTime() {
        return preparationTime;
    }

    public void setPreparationTime(String preparationTime) {
        this.preparationTime = preparationTime;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getIngredients() {
        return ingredients;
    }

    public void setIngredients(String ingredients) {
        this.ingredients = ingredients;
    }

    public String getDirections() {
        return directions;
    }

    public void setDirections(String directions) {
        this.directions = directions;
    }

    public String getNutritionalValues() {
        return nutritionalValues;
    }

    public void setNutritionalValues(String nutritionalValues) {
        this.nutritionalValues = nutritionalValues;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public boolean isFavorite() {
        return favorite;
    }

    public void setFavorite(boolean favorite) {
        this.favorite = favorite;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        CoreRecipe that = (CoreRecipe) o;
        return recipeId == that.recipeId && favorite == that.favorite && Objects.equals(title, that.title) && Objects.equals(imageName, that.imageName) && Objects.equals(description, that.description) && Objects.equals(servings, that.servings) && Objects.equals(preparationTime, that.preparationTime) && Objects.equals(source, that.source) && Objects.equals(ingredients, that.ingredients) && Objects.equals(directions, that.directions) && Objects.equals(notes, that.notes);
    }

    @Override
    public int hashCode() {
        return Objects.hash(recipeId, title, imageName, description, servings, preparationTime, source, ingredients, directions, notes, favorite);
    }

}
