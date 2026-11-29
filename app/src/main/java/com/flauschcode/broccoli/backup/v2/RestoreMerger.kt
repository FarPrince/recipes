package com.flauschcode.broccoli.backup.v2

/** What the database already holds, reduced to what merging needs. */
data class ExistingRecipe(val id: Long, val uuid: String, val updatedAt: Long, val title: String, val source: String, val imageName: String = "", val lastCookedAt: Long = 0)

sealed interface MergeAction {
    val item: BackupItem
    data class Insert(override val item: BackupItem) : MergeAction
    data class Update(override val item: BackupItem, val existing: ExistingRecipe) : MergeAction
    data class Skip(override val item: BackupItem, val reason: Reason) : MergeAction
    enum class Reason { UP_TO_DATE, DUPLICATE }
}

data class MergeSummary(val inserted: Int, val updated: Int, val skipped: Int) {
    val total get() = inserted + updated + skipped
}

/**
 * Restoring merges instead of duplicating: recipes are matched by uuid and the newer `updatedAt` wins. Recipes
 * without a uuid (old archives, other apps) are inserted unless a recipe with the same title and source exists.
 */
object RestoreMerger {

    fun plan(existing: List<ExistingRecipe>, incoming: List<BackupItem>): List<MergeAction> {
        val byUuid = existing.associateBy { it.uuid }
        val keys = existing.map { key(it.title, it.source) }.toMutableSet()
        // The same uuid twice in one backup: only the newest copy counts.
        val newest = incoming.filter { it.hasIdentity }.groupBy { it.recipe.uuid }
            .mapValues { (_, copies) -> copies.maxByOrNull { it.recipe.updatedAt }!! }

        return incoming.map { item ->
            val r = item.recipe
            if (item.hasIdentity) {
                val match = byUuid[r.uuid]
                when {
                    newest[r.uuid] !== item -> MergeAction.Skip(item, MergeAction.Reason.DUPLICATE)
                    match == null -> MergeAction.Insert(item).also { keys += key(r.title, r.source) }
                    r.updatedAt > match.updatedAt -> MergeAction.Update(item, match)
                    else -> MergeAction.Skip(item, MergeAction.Reason.UP_TO_DATE)
                }
            } else {
                val k = key(r.title, r.source)
                if (k in keys) MergeAction.Skip(item, MergeAction.Reason.DUPLICATE) else MergeAction.Insert(item).also { keys += k }
            }
        }
    }

    fun summarize(actions: List<MergeAction>) = MergeSummary(
        inserted = actions.count { it is MergeAction.Insert },
        updated = actions.count { it is MergeAction.Update },
        skipped = actions.count { it is MergeAction.Skip },
    )

    private fun key(title: String, source: String) = title.trim().lowercase() + "\u0000" + source.trim().lowercase()
}
