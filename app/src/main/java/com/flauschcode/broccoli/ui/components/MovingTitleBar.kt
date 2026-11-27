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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp

/**
 * A large top bar whose title is one piece of text: as the page scrolls, it shrinks and slides from below the
 * navigation icon up into the bar beside it, instead of the large title fading out while a small one fades in.
 */
@Composable
fun MovingTitleBar(
    title: String,
    scrollBehavior: TopAppBarScrollBehavior,
    navigationIcon: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val density = LocalDensity.current
    val collapsed = 64.dp
    val expanded = 136.dp
    val range = with(density) { (expanded - collapsed).toPx() }
    SideEffect { if (scrollBehavior.state.heightOffsetLimit != -range) scrollBehavior.state.heightOffsetLimit = -range }
    val fraction = scrollBehavior.state.collapsedFraction
    val large = MaterialTheme.typography.headlineLargeEmphasized
    val small = MaterialTheme.typography.titleLargeEmphasized
    val scale = small.fontSize.value / large.fontSize.value
    var textHeight by remember { mutableIntStateOf(0) }

    Surface(color = lerp(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceContainer, fraction)) {
        Box(
            Modifier.windowInsetsPadding(WindowInsets.statusBars).fillMaxWidth()
                .height(with(density) { (expanded.toPx() + scrollBehavior.state.heightOffset).toDp() })
                .clipToBounds(),
        ) {
            Row(Modifier.height(collapsed).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                navigationIcon()
                Spacer(Modifier.weight(1f))
                actions()
            }
            Text(
                title, style = large, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(end = 36.dp)
                    .onSizeChanged { textHeight = it.height }
                    .graphicsLayer {
                        val s = lerp(1f, scale, fraction)
                        scaleX = s; scaleY = s
                        transformOrigin = TransformOrigin(0f, 0f)
                        // From the bottom left of the tall bar to the middle of the short one, beside the icon.
                        val bottomY = expanded.toPx() - 20.dp.toPx() - textHeight
                        val barY = (collapsed.toPx() - textHeight * scale) / 2f
                        translationX = lerp(20.dp.toPx(), 60.dp.toPx(), fraction)
                        translationY = lerp(bottomY, barY, fraction)
                    },
            )
        }
    }
}
