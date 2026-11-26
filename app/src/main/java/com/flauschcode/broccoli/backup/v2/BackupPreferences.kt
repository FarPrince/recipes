package com.flauschcode.broccoli.backup.v2

import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import androidx.preference.PreferenceManager

class BackupPreferences(context: Context) {
    private val prefs = PreferenceManager.getDefaultSharedPreferences(context)

    var folderUri: Uri?
        get() = prefs.getString(FOLDER, null)?.let(Uri::parse)
        set(value) = prefs.edit { putString(FOLDER, value?.toString()) }

    var autoBackup: Boolean
        get() = prefs.getBoolean(AUTO, true)
        set(value) = prefs.edit { putBoolean(AUTO, value) }

    var lastBackupAt: Long
        get() = prefs.getLong(LAST_AT, 0)
        set(value) = prefs.edit { putLong(LAST_AT, value) }

    var lastError: String?
        get() = prefs.getString(LAST_ERROR, null)
        set(value) = prefs.edit { putString(LAST_ERROR, value) }

    fun registerListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) = prefs.registerOnSharedPreferenceChangeListener(listener)
    fun unregisterListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) = prefs.unregisterOnSharedPreferenceChangeListener(listener)

    companion object {
        const val FOLDER = "backup-folder-uri"
        const val AUTO = "backup-auto"
        const val LAST_AT = "backup-last-at"
        const val LAST_ERROR = "backup-last-error"
        val KEYS = setOf(FOLDER, AUTO, LAST_AT, LAST_ERROR)
    }
}
