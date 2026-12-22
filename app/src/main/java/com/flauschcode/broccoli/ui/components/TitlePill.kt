package com.flauschcode.broccoli.ui.components

import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** The Cook button's colours on the recipe page. */
object TitleBarColors {
    val back: Color @Composable get() = FloatingToolbarDefaults.vibrantFloatingToolbarColors().fabContainerColor
    val onBack: Color @Composable get() = FloatingToolbarDefaults.vibrantFloatingToolbarColors().fabContentColor
}

/** How far a title has travelled into the bar (0 to 1) before it reaches its place: it arrives a little early. */
internal fun settle(t: Float) = (t / 0.85f).coerceIn(0f, 1f)

/** The last stretch, when the bar's own title takes over from the one flying in. */
internal fun handOver(t: Float) = ((t - 0.85f) / 0.15f).coerceIn(0f, 1f)
