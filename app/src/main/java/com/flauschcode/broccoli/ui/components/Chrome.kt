package com.flauschcode.broccoli.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates

/**
 * What a page puts in the frame around it: the bar at the top and the bar at the bottom. The frame lives above the
 * navigation, so going to another page moves only the page's content; the bars stay and change to the new page's
 * (their size and buttons animate). [overlay] draws over the whole frame, for a title that travels from the page
 * into the top bar. A page that is not [framed] (the cooking screen) has the whole window.
 */
@Stable
class PageChrome {
    var top by mutableStateOf<(@Composable () -> Unit)?>(null)
    var bottom by mutableStateOf<(@Composable () -> Unit)?>(null)
    var overlay by mutableStateOf<(@Composable () -> Unit)?>(null)
    var framed by mutableStateOf(true)
}

/** The bars of the pages that are on screen, by back stack entry. */
@Stable
class ChromeHost {
    val pages = mutableStateMapOf<String, PageChrome>()
    /** The page being swiped away by a back gesture, so the bars can already show the page it goes back to. */
    var leavingId by mutableStateOf<String?>(null)
}

val LocalChromeHost = staticCompositionLocalOf<ChromeHost?> { null }
val LocalEntryId = compositionLocalOf<String?> { null }
/** The frame's own coordinates, so an overlay can be placed in them. */
val LocalRootCoords = staticCompositionLocalOf<MutableState<LayoutCoordinates?>?> { null }

/** The page's bars, and then the page's content, which goes inside the frame's rounded panel. */
@Composable
fun PageFrame(
    top: (@Composable () -> Unit)?,
    bottom: (@Composable () -> Unit)? = null,
    overlay: (@Composable () -> Unit)? = null,
    framed: Boolean = true,
    content: @Composable () -> Unit,
) {
    val host = LocalChromeHost.current
    val id = LocalEntryId.current
    if (host != null && id != null) {
        val chrome = remember(id) { PageChrome() }
        SideEffect { chrome.top = top; chrome.bottom = bottom; chrome.overlay = overlay; chrome.framed = framed }
        DisposableEffect(id) { host.pages[id] = chrome; onDispose { if (host.pages[id] === chrome) host.pages.remove(id) } }
    }
    Box(Modifier.fillMaxSize()) { content() }
}
