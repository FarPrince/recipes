package com.flauschcode.broccoli.ui.details

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.snapshots.SnapshotStateSet

/**
 * Ingredients ticked off while gathering them, per recipe. Kept for as long as the app runs, so they stay ticked
 * between the recipe page and cooking mode, but nothing is saved.
 */
object IngredientTicks {
    private val ticked = mutableStateMapOf<Long, SnapshotStateSet<String>>()

    private fun of(recipe: Long) = ticked.getOrPut(recipe) { mutableStateSetOf() }

    /** An ingredient is named by its section, place and text: the same text in two sections ticks separately, and an edited line starts unticked. */
    fun key(section: Int, index: Int, text: String) = "$section:$index:$text"

    fun isTicked(recipe: Long, key: String) = ticked[recipe]?.contains(key) == true

    fun toggle(recipe: Long, key: String) {
        val set = of(recipe)
        if (!set.remove(key)) set.add(key)
    }
}
