package com.flauschcode.broccoli.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.util.lerp

/** Which pages are going back (rather than being covered by a new one), so only those shrink away. */
@Stable
class Returns {
    // Read only while drawing a page that goes back, which redraws every frame anyway: no state needed.
    // A set, since two quick backs send two pages back at once.
    private val goingBackIds = HashSet<String>()

    /**
     * From the NavHost's pop exit: the page of back stack entry [id] is going back. The page cannot tell by itself:
     * during a back swipe it is still on the back stack, and a navigate with popUpTo removes it but uses the exit.
     */
    fun goingBack(id: String) { goingBackIds += id }

    /** From the NavHost's exit, or when the page leaves: the page of back stack entry [id] is no longer going back. */
    fun coveredOver(id: String) { goingBackIds -= id }

    internal fun isGoingBack(id: String) = id in goingBackIds
}

val LocalReturns = staticCompositionLocalOf<Returns?> { null }

/** How long a page takes to go back. The NavHost's pop exit fades the page out over the end of it. */
const val RETURN_MILLIS = 400

/**
 * A page that, going back (by button, or following a predictive back gesture), shrinks to 90% about its middle, as in
 * PCRM. [id] is its back stack entry, and [scope] its navigation transition, which a predictive back gesture seeks.
 */
@Composable
fun ReturningPage(id: String, scope: AnimatedVisibilityScope, content: @Composable () -> Unit) {
    val returns = LocalReturns.current
    // Only a page going back takes the return's time; one being covered over leaves as soon as its fade ends. The
    // NavHost's pop exit marks the page before this spec is read.
    val gone = scope.transition.animateFloat(
        transitionSpec = { if (returns?.isGoingBack(id) == true) tween(RETURN_MILLIS, easing = FastOutSlowInEasing) else snap() },
        label = "return",
    ) { if (it == EnterExitState.PostExit) 1f else 0f }
    if (returns != null) DisposableEffect(returns, id) { onDispose { returns.coveredOver(id) } }
    Box(Modifier.fillMaxSize().graphicsLayer {
        val p = gone.value
        if (returns != null && p > 0f && returns.isGoingBack(id)) {
            val s = lerp(1f, 0.9f, p)
            scaleX = s
            scaleY = s
        }
    }) { content() }
}
