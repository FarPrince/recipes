package com.flauschcode.broccoli.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.flauschcode.broccoli.ui.theme.Corner

private val PageShape = RoundedCornerShape(Corner.xl)

/**
 * A page's frame, as in PCRM: the bar at the top, the page itself in a rounded panel, and the bar at the bottom.
 * Each page has its own, so going back moves the whole screen, bars included. [overlay] draws over the whole frame,
 * for a title that travels from the page into the top bar.
 */
@Composable
fun PageFrame(
    top: (@Composable () -> Unit)?,
    bottom: (@Composable () -> Unit)? = null,
    overlay: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // The bars are drawn outside any Scaffold, so they get the text and icon colour set here.
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Box(modifier.fillMaxSize().background(barColor)) {
            Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
                Box(Modifier.fillMaxWidth()) { top?.invoke() }
                Box(
                    Modifier.weight(1f).fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 4.dp, top = 8.dp)
                        .clip(PageShape).background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, PageShape),
                ) { content() }
                Box(Modifier.fillMaxWidth()) { bottom?.invoke() }
            }
            overlay?.invoke()
        }
    }
}
