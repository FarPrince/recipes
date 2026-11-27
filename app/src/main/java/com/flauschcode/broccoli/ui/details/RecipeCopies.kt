package com.flauschcode.broccoli.ui.details

import com.flauschcode.broccoli.recipe.Recipe

/**
 * The same recipe (same id, uuid and categories) with its favourite flag changed. Screens hold the recipe in a
 * StateFlow, and Recipe compares by value: flipping the flag on the shown object in place made the database's
 * updated copy look equal to it, so the flow dropped it and the heart never redrew. Saving a copy avoids that.
 */
fun Recipe.withFavorite(favorite: Boolean): Recipe = Recipe(this).also { copy ->
    copy.recipeId = recipeId
    copy.uuid = uuid
    copy.updatedAt = updatedAt
    copy.isFavorite = favorite
}
