package com.flauschcode.broccoli.ui.recipes

import android.content.Context

/** When each recipe was last opened in cooking mode, for sorting by "Recently cooked". Kept in its own preferences file. */
object CookedLog {
    private fun prefs(context: Context) = context.getSharedPreferences("cooked", Context.MODE_PRIVATE)

    fun cooked(context: Context, recipeId: Long) = prefs(context).edit().putLong(recipeId.toString(), System.currentTimeMillis()).apply()

    fun all(context: Context): Map<Long, Long> =
        prefs(context).all.mapNotNull { (k, v) -> k.toLongOrNull()?.let { id -> (v as? Long)?.let { id to it } } }.toMap()
}
