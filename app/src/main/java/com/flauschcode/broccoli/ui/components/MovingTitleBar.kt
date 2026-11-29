package com.flauschcode.broccoli.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.text.BasicText
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp

/**
 * A large top bar without a bar: a round back button, and a title that, as the page scrolls, shrinks and slides from
 * below the back button up into a pill beside it. The page shows through around them.
 */
@Composable
fun MovingTitleBar(
    title: String,
    scrollBehavior: TopAppBarScrollBehavior,
    back: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val density = LocalDensity.current
    val collapsed = 64.dp
    val expanded = 136.dp
    val range = with(density) { (expanded - collapsed).toPx() }
    SideEffect { if (scrollBehavior.state.heightOffsetLimit != -range) scrollBehavior.state.heightOffsetLimit = -range }
    val fraction = { scrollBehavior.state.collapsedFraction }
    val large = MaterialTheme.typography.headlineLargeEmphasized
    val small = MaterialTheme.typography.titleMediumEmphasized
    val scale = small.fontSize.value / large.fontSize.value
    var textHeight by remember { mutableStateOf(0) }
    var box by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var target by remember { mutableStateOf(Offset.Zero) }
    val start = MaterialTheme.colorScheme.onSurface
    val end = TitleBarColors.onPill

    Box(
        Modifier.statusBarScrim(fraction).windowInsetsPadding(WindowInsets.statusBars).fillMaxWidth()
            // Measured at layout time, so scrolling does not recompose the bar.
            .layout { m, c ->
                val h = (expanded.toPx() + scrollBehavior.state.heightOffset).roundToInt().coerceAtLeast(0)
                val placeable = m.measure(c.copy(minHeight = h, maxHeight = h))
                layout(placeable.width, h) { placeable.place(0, 0) }
            }
            .onGloballyPositioned { box = it },
    ) {
        Row(Modifier.fillMaxWidth().height(collapsed).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            BackCircle(back)
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) { TitlePill(fill = { ((fraction() - 0.4f) / 0.6f) }) {
                // Where the moving title lands; it takes over at the very end, ellipsized to the pill.
                Text(
                    title, style = small, color = end, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .onGloballyPositioned { c -> box?.takeIf { it.isAttached }?.let { target = it.localPositionOf(c, Offset.Zero) } }
                        .graphicsLayer { alpha = handOver(fraction()) },
                )
            } }
            actions()
        }
        BasicText(
            title, style = large, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(end = 20.dp)
                .onSizeChanged { textHeight = it.height }
                .graphicsLayer {
                    val f = fraction()
                    val p = settle(f)
                    val s = lerp(1f, scale, p)
                    scaleX = s; scaleY = s
                    transformOrigin = TransformOrigin(0f, 0f)
                    alpha = 1f - handOver(f)
                    // From the bottom left of the tall bar into the pill, line boxes lined up.
                    val bottomY = expanded.toPx() - 20.dp.toPx() - textHeight
                    val landY = target.y + (small.lineHeight.toPx() - textHeight * scale) / 2f
                    translationX = lerp(20.dp.toPx(), target.x, p)
                    translationY = lerp(bottomY, landY, p)
                },
            color = { lerp(start, end, fraction().coerceIn(0f, 1f)) },
        )
    }
}
