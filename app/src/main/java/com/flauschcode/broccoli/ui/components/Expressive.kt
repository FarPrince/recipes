package com.flauschcode.broccoli.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.flauschcode.broccoli.ui.theme.Corner

/** The app-wide snackbar, shown above the navigation so it survives leaving a page (e.g. after deleting a recipe). */
val LocalSnackbar = staticCompositionLocalOf<SnackbarHostState> { error("No snackbar host") }

/** A dialog's confirming action: a filled button, in the error colours when it removes something. */
@Composable
fun ConfirmButton(text: String, onClick: () -> Unit, destructive: Boolean = false, enabled: Boolean = true) {
    Button(
        onClick = onClick, enabled = enabled, shapes = ButtonDefaults.shapes(),
        colors = if (destructive) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError)
        else ButtonDefaults.buttonColors(),
    ) { Text(text) }
}

/** A dialog's way out. */
@Composable
fun DismissButton(onClick: () -> Unit, text: String = stringResource(android.R.string.cancel)) {
    TextButton(onClick = onClick, shapes = ButtonDefaults.shapes()) { Text(text) }
}

/** The one menu style: 28dp corners on the high container, 8dp inside. */
@Composable
fun KitMenu(expanded: Boolean, onDismiss: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    DropdownMenu(
        expanded = expanded, onDismissRequest = onDismiss,
        shape = RoundedCornerShape(Corner.xl),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.padding(horizontal = 8.dp),
        content = content,
    )
}

/**
 * A 48dp menu row with 20dp corners. The chosen one is filled with secondaryContainer and ticked; every row keeps
 * room for the tick so the labels line up.
 */
@Composable
fun KitMenuItem(
    text: String, onClick: () -> Unit, icon: ImageVector? = null, selected: Boolean = false,
    destructive: Boolean = false, enabled: Boolean = true, showTick: Boolean = false,
) {
    val color = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        destructive -> MaterialTheme.colorScheme.error
        selected -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(Corner.lgPlus))
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showTick) Box(Modifier.size(20.dp)) { if (selected) Icon(Icons.Filled.Check, null, tint = color, modifier = Modifier.size(20.dp)) }
        if (icon != null) Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
        Text(text, color = color, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.size(8.dp))
    }
}

/** Facts that are not buttons (servings, time): a quiet pill with no press state. */
@Composable
fun InfoPill(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = modifier) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
    }
}

/** A segmented row whose whole surface flips the switch, with a tick of haptic feedback. */
@Composable
fun SegSwitch(
    index: Int, count: Int, headline: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit,
    supporting: String? = null, leading: (@Composable () -> Unit)? = null, enabled: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    val flip = { v: Boolean -> haptics.performHapticFeedback(HapticFeedbackType.VirtualKey); onCheckedChange(v) }
    SegItem(
        index, count, headline, supporting = supporting, leading = leading,
        trailing = { Switch(checked = checked, enabled = enabled, onCheckedChange = flip) },
        onClick = if (enabled) ({ flip(!checked) }) else null,
    )
}

/** A round tonal button that slides in from the left and fades, for actions that only sometimes apply. */
@Composable
fun SlideButton(visible: Boolean, icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier, fromStart: Boolean = true) {
    val spatial = MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.IntOffset>()
    val size = MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.IntSize>()
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    AnimatedVisibility(
        visible = visible, modifier = modifier,
        enter = slideInHorizontally(spatial) { if (fromStart) -it else it } + expandHorizontally(size, expandFrom = if (fromStart) Alignment.Start else Alignment.End) + fadeIn(effects),
        exit = slideOutHorizontally(spatial) { if (fromStart) -it else it } + shrinkHorizontally(size, shrinkTowards = if (fromStart) Alignment.Start else Alignment.End) + fadeOut(effects),
    ) {
        FilledTonalIconButton(
            onClick = onClick, shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.padding(start = if (fromStart) 0.dp else 8.dp, end = if (fromStart) 8.dp else 0.dp).size(48.dp),
        ) {
            Icon(icon, contentDescription)
        }
    }
}

/**
 * For a bar pinned at the bottom of a page that may itself sit above a navigation bar: lifts it exactly onto the
 * keyboard, without the gap plain imePadding() leaves when something below it already takes space.
 */
@Composable
fun Modifier.aboveKeyboard(): Modifier {
    val density = LocalDensity.current
    val ime = WindowInsets.ime.getBottom(density)
    var below by remember { mutableIntStateOf(0) }
    val lift = with(density) { (ime - below).coerceAtLeast(0).toDp() }
    return this
        .onGloballyPositioned { c ->
            val root = c.findRootCoordinates().size.height
            below = (root - (c.positionInWindow().y + c.size.height)).toInt()
        }
        .padding(bottom = lift)
}

/**
 * Short messages for the whole app. They run in the app's scope, so a message (and its Undo) outlives the page
 * that sent it, e.g. a recipe's page that closes once the recipe is deleted.
 */
class AppMessages(private val scope: kotlinx.coroutines.CoroutineScope, val host: SnackbarHostState) {
    fun show(message: String) {
        scope.launch { host.currentSnackbarData?.dismiss(); host.showSnackbar(message, withDismissAction = true) }
    }

    /** "Removed. Undo": [undo] runs if they tap Undo, [commit] once the message goes away without it. */
    fun undoable(message: String, undoLabel: String, undo: () -> Unit, commit: () -> Unit = {}) {
        scope.launch {
            host.currentSnackbarData?.dismiss()
            val result = host.showSnackbar(message, actionLabel = undoLabel, withDismissAction = true, duration = androidx.compose.material3.SnackbarDuration.Long)
            if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) undo() else commit()
        }
    }
}

val LocalMessages = staticCompositionLocalOf<AppMessages> { error("No messages") }
