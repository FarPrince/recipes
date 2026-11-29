package com.flauschcode.broccoli.ui.details

import android.content.Intent
import android.net.Uri
import com.flauschcode.broccoli.recipe.Recipe
import com.flauschcode.broccoli.recipe.RecipeRepository
import com.flauschcode.broccoli.recipe.sharing.ShareableRecipeBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.future.await
import kotlinx.coroutines.launch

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

/** A send intent with the recipe as text, and its photo attached when it has one. */
fun ShareableRecipeBuilder.sendIntent(recipe: Recipe): Intent {
    val s = from(recipe)
    return Intent(Intent.ACTION_SEND).apply {
        putExtra(Intent.EXTRA_TEXT, s.plainText)
        if (s.imageUri != Uri.EMPTY) {
            putExtra(Intent.EXTRA_STREAM, s.imageUri)
            type = "image/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } else {
            type = "text/plain"
        }
    }
}

/** Deletes right away; [done] gets the undo, and the commit that drops the photo once undo is gone. */
fun RecipeRepository.deleteWithUndo(scope: CoroutineScope, recipe: Recipe, done: (undo: () -> Unit, commit: () -> Unit) -> Unit) {
    scope.launch {
        deleteKeepingImage(recipe).await()
        done({ restore(recipe) }, { forgetImage(recipe) })
    }
}
