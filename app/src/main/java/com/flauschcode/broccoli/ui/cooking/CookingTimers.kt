package com.flauschcode.broccoli.ui.cooking

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.flauschcode.broccoli.R
import com.flauschcode.broccoli.recipe.cooking.StepDurations
import com.flauschcode.broccoli.ui.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * A kitchen timer. While it runs, [endsAt] is on the [SystemClock.elapsedRealtime] clock; while paused,
 * [remainingMs] holds what is left. Once it reaches zero it rings until stopped, and counts the overrun.
 */
data class CookingTimer(
    val id: Int,
    val label: String,
    val totalMs: Long,
    val endsAt: Long,
    val remainingMs: Long,
    val running: Boolean,
) {
    fun remaining(now: Long = SystemClock.elapsedRealtime()): Long = if (running) endsAt - now else remainingMs
    fun ringing(now: Long = SystemClock.elapsedRealtime()): Boolean = remaining(now) <= 0
}

/**
 * The running timers, shared by every cooking screen so they keep going while you move between steps and recipes.
 * Each one also has an exact alarm (so it rings with the screen off or the app closed) and a countdown notification.
 */
object CookingTimers {
    private const val CHANNEL_RUNNING = "timers"
    private const val CHANNEL_ALARM = "timer-alarms"
    private const val EXTRA_ID = "id"
    private const val EXTRA_LABEL = "label"
    const val ACTION_RING = "com.flauschcode.broccoli.TIMER_RING"
    const val ACTION_STOP = "com.flauschcode.broccoli.TIMER_STOP"

    private val _timers = MutableStateFlow<List<CookingTimer>>(emptyList())
    val timers: StateFlow<List<CookingTimer>> = _timers
    private var nextId = 1

    fun start(context: Context, label: String, seconds: Long) {
        val ms = seconds * 1000
        val timer = CookingTimer(nextId++, label, ms, SystemClock.elapsedRealtime() + ms, ms, running = true)
        _timers.update { it + timer }
        schedule(context, timer)
    }

    fun pause(context: Context, id: Int) = change(context, id) { t ->
        if (!t.running || t.ringing()) t else t.copy(running = false, remainingMs = t.remaining())
    }

    fun resume(context: Context, id: Int) = change(context, id) { t ->
        if (t.running) t else t.copy(running = true, endsAt = SystemClock.elapsedRealtime() + t.remainingMs)
    }

    /** Like the Clock app's "+1:00": adds a minute, and a ringing timer starts again with one minute left. */
    fun addMinute(context: Context, id: Int) = change(context, id) { t ->
        val now = SystemClock.elapsedRealtime()
        when {
            t.ringing(now) -> t.copy(running = true, endsAt = now + 60_000, totalMs = 60_000)
            t.running -> t.copy(endsAt = t.endsAt + 60_000, totalMs = t.totalMs + 60_000)
            else -> t.copy(remainingMs = t.remainingMs + 60_000, totalMs = t.totalMs + 60_000)
        }
    }

    fun reset(context: Context, id: Int) = change(context, id) { t -> t.copy(running = false, remainingMs = t.totalMs) }

    fun stop(context: Context, id: Int) {
        _timers.update { list -> list.filterNot { it.id == id } }
        cancel(context, id)
    }

    private fun change(context: Context, id: Int, f: (CookingTimer) -> CookingTimer) {
        var changed: CookingTimer? = null
        _timers.update { list -> list.map { if (it.id == id) f(it).also { n -> changed = n } else it } }
        changed?.let { if (it.running && !it.ringing()) schedule(context, it) else if (!it.running) cancelAlarm(context, it.id).also { _ -> notifyPaused(context, it) } }
    }

    // --- alarms and notifications ---

    private fun alarmIntent(context: Context, id: Int, label: String = ""): PendingIntent = PendingIntent.getBroadcast(
        context, id,
        Intent(context, TimerReceiver::class.java).setAction(ACTION_RING).putExtra(EXTRA_ID, id).putExtra(EXTRA_LABEL, label),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun stopIntent(context: Context, id: Int): PendingIntent = PendingIntent.getBroadcast(
        context, 10_000 + id,
        Intent(context, TimerReceiver::class.java).setAction(ACTION_STOP).putExtra(EXTRA_ID, id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun schedule(context: Context, timer: CookingTimer) {
        val am = context.getSystemService(AlarmManager::class.java)
        val wallEnd = System.currentTimeMillis() + timer.remaining()
        val pi = alarmIntent(context, timer.id, timer.label)
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (exact) am.setAlarmClock(AlarmManager.AlarmClockInfo(wallEnd, openApp(context)), pi)
        else am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, timer.endsAt, pi)
        notifyRunning(context, timer, wallEnd)
    }

    private fun cancelAlarm(context: Context, id: Int) {
        context.getSystemService(AlarmManager::class.java).cancel(alarmIntent(context, id))
    }

    private fun cancel(context: Context, id: Int) {
        cancelAlarm(context, id)
        NotificationManagerCompat.from(context).cancel(TAG, id)
    }

    private const val TAG = "timer"

    private fun channels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL_RUNNING, context.getString(R.string.timers_channel), NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALARM, context.getString(R.string.timer_done), NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 600, 400, 600, 400, 600)
            },
        )
    }

    private fun post(context: Context, id: Int, build: NotificationCompat.Builder) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        try { NotificationManagerCompat.from(context).notify(TAG, id, build.build()) } catch (e: SecurityException) { }
    }

    private fun notifyRunning(context: Context, timer: CookingTimer, wallEnd: Long) {
        channels(context)
        post(context, timer.id, NotificationCompat.Builder(context, CHANNEL_RUNNING)
            .setSmallIcon(R.drawable.ic_broccoli)
            .setContentTitle(timer.label)
            .setUsesChronometer(true).setChronometerCountDown(true).setWhen(wallEnd).setShowWhen(true)
            .setOngoing(true).setSilent(true).setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setContentIntent(openApp(context))
            .addAction(0, context.getString(R.string.timer_stop), stopIntent(context, timer.id)))
    }

    private fun notifyPaused(context: Context, timer: CookingTimer) {
        channels(context)
        post(context, timer.id, NotificationCompat.Builder(context, CHANNEL_RUNNING)
            .setSmallIcon(R.drawable.ic_broccoli)
            .setContentTitle(timer.label)
            .setContentText(context.getString(R.string.timer_running, StepDurations.format(timer.remainingMs / 1000), context.getString(R.string.timer_pause)))
            .setOngoing(true).setSilent(true).setContentIntent(openApp(context))
            .addAction(0, context.getString(R.string.timer_stop), stopIntent(context, timer.id)))
    }

    internal fun ring(context: Context, id: Int, label: String) {
        channels(context)
        post(context, id, NotificationCompat.Builder(context, CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_broccoli)
            .setContentTitle(context.getString(R.string.timer_done))
            .setContentText(label)
            .setPriority(NotificationCompat.PRIORITY_MAX).setCategory(NotificationCompat.CATEGORY_ALARM)
            .setFullScreenIntent(openApp(context), true)
            .setOngoing(true).setContentIntent(openApp(context))
            .setDeleteIntent(stopIntent(context, id))
            .addAction(0, context.getString(R.string.timer_stop), stopIntent(context, id)))
    }

    internal fun stoppedFromNotification(context: Context, id: Int) = stop(context, id)
    internal fun extraId(intent: Intent) = intent.getIntExtra(EXTRA_ID, -1)
    internal fun extraLabel(intent: Intent) = intent.getStringExtra(EXTRA_LABEL).orEmpty()
}

/** Rings a finished timer, or stops one from its notification. */
class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = CookingTimers.extraId(intent)
        if (id < 0) return
        when (intent.action) {
            CookingTimers.ACTION_RING -> CookingTimers.ring(context, id, CookingTimers.extraLabel(intent))
            CookingTimers.ACTION_STOP -> CookingTimers.stoppedFromNotification(context, id)
        }
    }
}
