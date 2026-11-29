package com.flauschcode.broccoli.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import com.flauschcode.broccoli.R

/**
 * The colours of the floating bars on pages with a back button: the back button takes the Cook button's accent,
 * and the title pill takes the colour of the toolbar that holds the contents button.
 */
object TitleBarColors {
    val back: Color @Composable get() = FloatingToolbarDefaults.vibrantFloatingToolbarColors().fabContainerColor
    val onBack: Color @Composable get() = FloatingToolbarDefaults.vibrantFloatingToolbarColors().fabContentColor
    val pill: Color @Composable get() = FloatingToolbarDefaults.vibrantFloatingToolbarColors().toolbarContainerColor
    val onPill: Color @Composable get() = FloatingToolbarDefaults.vibrantFloatingToolbarColors().toolbarContentColor
}

/** A round back button that floats over the page. It stays round when pressed. */
@Composable
fun BackCircle(onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledIconButton(
        onClick = onClick, shapes = IconButtonShapes(CircleShape, CircleShape), modifier = modifier.size(48.dp),
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = TitleBarColors.back, contentColor = TitleBarColors.onBack),
    ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
}

/**
 * The pill that holds a page's title once it has moved up from the page. [fill] fades its colour in (0 to 1);
 * the ripple follows the pill's shape.
 */
@Composable
fun TitlePill(
    fill: () -> Float, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, contentPadding: Dp = 18.dp,
    content: @Composable BoxScope.() -> Unit) {
    val color = TitleBarColors.pill
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .height(48.dp)
            .clip(CircleShape)
            .drawBehind { drawRect(color, alpha = fill().coerceIn(0f, 1f)) }
            .then(if (onClick != null) Modifier.clickable(interaction, ripple(), onClick = onClick) else Modifier)
            .padding(horizontal = contentPadding),
        contentAlignment = Alignment.CenterStart,
        content = content,
    )
}

/** How far a title travelling into the pill has come: in place at 85% of the way, leaving the rest for the hand-over. */
internal fun settle(t: Float) = (t / 0.85f).coerceIn(0f, 1f)

/** How far the pill's own title has taken over from the travelling one, over the last 15% of the way. */
internal fun handOver(t: Float) = ((t - 0.85f) / 0.15f).coerceIn(0f, 1f)

/** Keeps the status bar readable over content scrolling beneath it, without a bar: the page colour fades out below it. */
@Composable
fun Modifier.statusBarScrim(alpha: () -> Float = { 1f }): Modifier {
    val color = MaterialTheme.colorScheme.surface
    val insets = WindowInsets.statusBars
    return drawBehind {
        val top = insets.getTop(this).toFloat()
        val height = top + 12.dp.toPx()
        drawRect(Brush.verticalGradient(0f to color, top / height to color.copy(alpha = 0.85f), 1f to Color.Transparent, endY = height), size = size.copy(height = height), alpha = alpha().coerceIn(0f, 1f))
    }
}
