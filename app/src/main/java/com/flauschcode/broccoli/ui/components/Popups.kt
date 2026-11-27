package com.flauschcode.broccoli.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

// --- Floating pill buttons, as in PCRM ---

/** The colours of a floating button: the main one in the primary container, the others a raised surface. */
@Composable
private fun pillColors(primary: Boolean): Pair<Color, Color> {
    val c = MaterialTheme.colorScheme
    return if (primary) c.primaryContainer to c.onPrimaryContainer else c.surfaceContainerHighest to c.onSurface
}

/** A floating button: round with only its icon, or wide with [label] beside it while [expanded]. */
@Composable
fun Pill(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = false, expanded: Boolean = false) {
    val haptic = LocalHapticFeedback.current
    val (bg, fg) = pillColors(primary)
    Surface(
        onClick = { haptic.performHapticFeedback(HapticFeedbackType.VirtualKey); onClick() },
        shape = CircleShape, shadowElevation = 3.dp, color = bg, contentColor = fg, modifier = modifier,
    ) {
        Row(
            Modifier.height(56.dp).padding(horizontal = 16.dp).animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = if (expanded) null else label)
            if (expanded) {
                Spacer(Modifier.width(10.dp))
                Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            }
        }
    }
}

// --- Popup menus, as in PCRM: a card that grows out of its button while the page behind dims ---

internal class PopupRequest(val owner: Any, val anchor: Rect, val onDismiss: () -> Unit, val content: @Composable ColumnScope.() -> Unit)

/** The one popup shown at a time, drawn by [PopupLayer] above every page. */
class PopupHost {
    internal var request by mutableStateOf<PopupRequest?>(null)
    internal fun show(r: PopupRequest) { request = r }
    internal fun hide(owner: Any) { if (request?.owner === owner) request = null }
}

val LocalPopupHost = staticCompositionLocalOf<PopupHost?> { null }

/**
 * A menu for the button it sits beside: put it in the same Box as the button. While [expanded] it is drawn by
 * the app's [PopupLayer], opening below the button, or above it when the button is in the lower half.
 */
@Composable
fun KitMenu(expanded: Boolean, onDismiss: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val host = LocalPopupHost.current ?: return
    val owner = remember { Any() }
    var anchor by remember { mutableStateOf(Rect.Zero) }
    val dismiss by rememberUpdatedState(onDismiss)
    val body by rememberUpdatedState(content)
    Spacer(modifier.onGloballyPositioned { anchor = (it.parentLayoutCoordinates ?: it).boundsInRoot() })
    SideEffect {
        if (expanded) host.show(PopupRequest(owner, anchor, { dismiss() }, { body() }))
        else host.hide(owner)
    }
    DisposableEffect(owner) { onDispose { host.hide(owner) } }
}

/** Draws the open popup over the whole app, with the scrim behind it. Place it last in the root Box. */
@Composable
fun PopupLayer(host: PopupHost) {
    val request = host.request
    var last by remember { mutableStateOf<PopupRequest?>(null) }
    if (request != null) last = request
    val open = request != null
    val motion = MaterialTheme.motionScheme
    BackHandler(open) { request?.onDismiss?.invoke() }
    val dim by animateFloatAsState(if (open) 0.32f else 0f, motion.defaultEffectsSpec(), label = "dim")
    val scrim = MaterialTheme.colorScheme.scrim
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind { if (dim > 0f) drawRect(scrim.copy(alpha = dim)) }
            .then(if (open) Modifier.clickable(interactionSource = null, indication = null) { request?.onDismiss?.invoke() } else Modifier),
    )
    val shown = last ?: return
    val visible = remember { MutableTransitionState(false) }
    visible.targetState = open
    if (!open && visible.isIdle && !visible.currentState) return

    val density = LocalDensity.current
    val insets = WindowInsets.safeDrawing
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val a = shown.anchor
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val above = a.center.y > h / 2f
        val alignEnd = a.center.x > w / 2f
        // Grows from the corner nearest its button.
        val origin = TransformOrigin(if (alignEnd) 1f else 0f, if (above) 1f else 0f)
        Layout(content = { PopupCard(visible, origin, shown.content) }, modifier = Modifier.fillMaxSize()) { measurables, _ ->
            val margin = 12.dp.roundToPx()
            val gap = 4.dp.roundToPx()
            val top = insets.getTop(density) + margin
            val bottom = h - insets.getBottom(density) - margin
            val room = if (above) a.top.roundToInt() - gap - top else bottom - a.bottom.roundToInt() - gap
            val p = measurables.first().measure(Constraints(maxWidth = w, maxHeight = room.coerceAtLeast(0)))
            val x = (if (alignEnd) a.right.roundToInt() - p.width else a.left.roundToInt()).coerceIn(margin, (w - margin - p.width).coerceAtLeast(margin))
            val y = if (above) a.top.roundToInt() - gap - p.height else a.bottom.roundToInt() + gap
            layout(w, h) { p.place(x, y) }
        }
    }
}

@Composable
private fun PopupCard(visible: MutableTransitionState<Boolean>, origin: TransformOrigin, content: @Composable ColumnScope.() -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visibleState = visible,
        enter = scaleIn(motion.defaultSpatialSpec(), initialScale = 0.5f, transformOrigin = origin) + fadeIn(motion.defaultEffectsSpec()),
        exit = scaleOut(motion.fastSpatialSpec(), targetScale = 0.7f, transformOrigin = origin) + fadeOut(motion.fastEffectsSpec()),
    ) {
        Surface(shape = RoundedCornerShape(28.dp), shadowElevation = 3.dp, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            // A fixed width, as in PCRM: long names ellipsize rather than resize the card.
            Column(Modifier.width(240.dp).verticalScroll(rememberScrollState()).padding(8.dp), content = content)
        }
    }
}

/**
 * A row of a popup: 48dp tall with 20dp corners and its icon in front. The chosen one is filled with
 * secondaryContainer and ticked at the end.
 */
@Composable
fun KitMenuItem(
    text: String, onClick: () -> Unit, icon: ImageVector? = null, selected: Boolean = false,
    destructive: Boolean = false, enabled: Boolean = true,
    @Suppress("UNUSED_PARAMETER") showTick: Boolean = false,
) {
    val haptic = LocalHapticFeedback.current
    val c = MaterialTheme.colorScheme
    val fg = when {
        !enabled -> c.onSurface.copy(alpha = 0.38f)
        destructive -> c.error
        selected -> c.onSecondaryContainer
        else -> c.onSurface
    }
    Surface(
        onClick = { haptic.performHapticFeedback(HapticFeedbackType.VirtualKey); onClick() },
        enabled = enabled,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) c.secondaryContainer else Color.Transparent,
        contentColor = fg,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (selected) {
                Spacer(Modifier.width(12.dp))
                Icon(Icons.Filled.Check, contentDescription = null, Modifier.size(20.dp))
            }
        }
    }
}
