package com.flauschcode.broccoli.ui.cooking

import android.Manifest
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flauschcode.broccoli.R
import com.flauschcode.broccoli.recipe.cooking.StepDurations
import kotlinx.coroutines.delay

/** Starts a timer, asking for the notification permission the first time so the timer can ring in the background. */
@Composable
fun rememberTimerStarter(): (label: String, seconds: Long) -> Unit {
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    return remember(context) {
        { label, seconds ->
            if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            CookingTimers.start(context, label, seconds)
        }
    }
}

/** One chip per time found in the step, e.g. "⏱ 5 minutes". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StepTimerChips(text: String, label: String, start: (String, Long) -> Unit, modifier: Modifier = Modifier) {
    val durations = remember(text) { StepDurations.find(text) }
    if (durations.isEmpty()) return
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        durations.forEach { d ->
            AssistChip(
                onClick = { start(label, d.seconds) },
                label = { Text(d.text) },
                leadingIcon = { Icon(Icons.Outlined.Timer, contentDescription = stringResource(R.string.timer), Modifier.size(AssistChipDefaults.IconSize)) },
            )
        }
    }
}

/** The running timers, side by side, shown on every page of the cooking assistant. */
@Composable
fun TimersPanel(modifier: Modifier = Modifier) {
    val timers by CookingTimers.timers.collectAsState()
    if (timers.isEmpty()) return
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(timers.isNotEmpty()) { while (true) { now = SystemClock.elapsedRealtime(); delay(200) } }
    val single = timers.size == 1
    val width = (LocalConfiguration.current.screenWidthDp - 48).coerceAtMost(420).dp
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        timers.forEach { t -> TimerCard(t, now, if (single) Modifier.width(width + 16.dp) else Modifier.width(width * 0.85f)) }
    }
}

/** Modelled on the Clock app's timer: a ring that empties, the time inside it, +1:00, pause/resume and stop. */
@Composable
private fun TimerCard(timer: CookingTimer, now: Long, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val remaining = timer.remaining(now)
    val ringing = remaining <= 0
    // Blink between two colours while it rings, like the Clock app.
    val blink = ringing && (now / 500) % 2 == 0L
    val container by animateColorAsState(
        when {
            blink -> MaterialTheme.colorScheme.tertiaryContainer
            ringing -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "timer",
    )
    Surface(color = container, shape = MaterialTheme.shapes.extraLarge, modifier = modifier) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(84.dp)) {
                CircularWavyProgressIndicator(
                    progress = { if (ringing) 0f else (remaining.toFloat() / timer.totalMs).coerceIn(0f, 1f) },
                    modifier = Modifier.size(84.dp),
                )
                // Round up, as the Clock app does: a timer showing 0:00 has finished.
                val shown = if (ringing) remaining / 1000 else (remaining + 999) / 1000
                Text(StepDurations.format(shown), style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1)
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    if (ringing) stringResource(R.string.timer_done) else timer.label,
                    style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                if (ringing) Text(timer.label, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(shapes = ButtonDefaults.shapes(), onClick = { CookingTimers.addMinute(context, timer.id) }) { Text(stringResource(R.string.timer_add_minute)) }
                    if (!ringing && !timer.running && timer.remainingMs != timer.totalMs) {
                        IconButton(shapes = IconButtonDefaults.shapes(), onClick = { CookingTimers.reset(context, timer.id) }) { Icon(Icons.Filled.Replay, stringResource(R.string.timer_reset)) }
                    }
                }
            }
            if (ringing) {
                FilledIconButton(onClick = { CookingTimers.stop(context, timer.id) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Filled.Stop, stringResource(R.string.timer_stop))
                }
            } else {
                FilledIconButton(
                    onClick = { if (timer.running) CookingTimers.pause(context, timer.id) else CookingTimers.resume(context, timer.id) },
                    shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp),
                ) {
                    Icon(
                        if (timer.running) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        stringResource(if (timer.running) R.string.timer_pause else R.string.timer_resume),
                    )
                }
                IconButton(shapes = IconButtonDefaults.shapes(), onClick = { CookingTimers.stop(context, timer.id) }) { Icon(Icons.Filled.Close, stringResource(R.string.timer_stop)) }
            }
        }
    }
}
