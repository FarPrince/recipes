package com.flauschcode.broccoli.backup.v2

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.flauschcode.broccoli.BroccoliApplication
import com.flauschcode.broccoli.R
import com.flauschcode.broccoli.backup.DataChanges
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Debounces automatic backups: every change replaces the pending run, so a burst of edits makes one backup. */
class BackupScheduler(private val context: Context, private val preferences: BackupPreferences) {

    fun install() {
        DataChanges.listener = { onDataChanged() }
    }

    fun onDataChanged() {
        if (preferences.autoBackup && preferences.folderUri != null) enqueue(DELAY_MINUTES)
    }

    fun backupNow() = enqueue(0)

    private fun enqueue(delayMinutes: Long) {
        val request = OneTimeWorkRequestBuilder<BackupWorker>()
            .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    companion object {
        const val WORK_NAME = "folder-backup"
        const val DELAY_MINUTES = 2L
    }
}

class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val manager = (applicationContext as BroccoliApplication).component.backupManager()
        try {
            manager.backupToFolder()
            NotificationManagerCompat.from(applicationContext).cancel(NOTIFICATION_ID)
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 2) Result.retry() else { notifyFailure(e.message); Result.failure() }
        }
    }

    private fun notifyFailure(message: String?) {
        val ctx = applicationContext
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, ctx.getString(R.string.backup_channel), NotificationManager.IMPORTANCE_LOW))
        val launch = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
        val pending = launch?.let { android.app.PendingIntent.getActivity(ctx, 0, it, android.app.PendingIntent.FLAG_IMMUTABLE) }
        val notification = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_backup_24dp)
            .setContentTitle(ctx.getString(R.string.backup_failed))
            .setContentText(message ?: ctx.getString(R.string.backup_failed_hint))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        try { NotificationManagerCompat.from(ctx).notify(NOTIFICATION_ID, notification) } catch (e: SecurityException) {}
    }

    companion object {
        const val CHANNEL = "backup"
        const val NOTIFICATION_ID = 4711
    }
}
