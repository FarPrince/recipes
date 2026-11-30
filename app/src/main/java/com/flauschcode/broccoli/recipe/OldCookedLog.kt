package com.flauschcode.broccoli.recipe

import android.content.Context
import com.flauschcode.broccoli.backup.DataChanges

/**
 * Earlier versions kept "last cooked" times in their own preferences file, keyed by row id. They now live on the
 * recipe itself (so backups carry them); this moves any that are left over, once, and empties the old file.
 */
object OldCookedLog {
    private const val PREFS = "cooked"

    @JvmStatic
    fun moveInto(context: Context, repository: RecipeRepository) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val all = prefs.all
        if (all.isEmpty()) return
        var taken = false
        for ((key, value) in all) {
            val id = key.toLongOrNull() ?: continue
            val at = value as? Long ?: continue
            if (repository.takeCookedIfLater(id, at)) taken = true
        }
        prefs.edit().clear().apply()
        if (taken) DataChanges.notifyChanged()
    }
}
