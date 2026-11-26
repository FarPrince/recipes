package com.flauschcode.broccoli.backup

/** Repositories report writes here; the backup scheduler listens to debounce an automatic backup. */
object DataChanges {
    @Volatile
    var listener: (() -> Unit)? = null

    @JvmStatic
    fun notifyChanged() {
        listener?.invoke()
    }
}
