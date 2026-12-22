package com.flauschcode.broccoli.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import com.flauschcode.broccoli.ui.theme.Corner

/** Keys shared by a page ([ReturningPage]) and the card or button that opens it ([returnOrigin]). */
object Origins {
    fun recipe(id: Long) = "origin-recipe-$id"
    fun cook(id: Long) = "origin-cook-$id"
    const val SETTINGS = "origin-settings"
    const val BACKUP = "origin-backup"
    const val NEW_RECIPE = "origin-new-recipe"
}

/**
 * Where pages go back to. Cards and buttons that open a page say where they are on screen ([returnOrigin]), and the
 * page going back ([ReturningPage]) shrinks into its own while that is on screen.
 */
@Stable
class Returns {
    // Read only while drawing a page that goes back, which redraws every frame anyway: no state needed.
    private val origins = HashMap<Any, LayoutCoordinates>()

    // Read only while drawing, so a plain set: a page is shrunk only when it goes back, not when the next page covers
    // it. A set, since two quick backs send two pages back at once.
    private val goingBackIds = HashSet<String>()

    /**
     * From the NavHost's pop exit: the page of back stack entry [id] is going back. The page cannot tell by itself:
     * during a back swipe it is still on the back stack, and a navigate with popUpTo removes it but uses the exit.
     */
    fun goingBack(id: String) { goingBackIds += id }

    /** From the NavHost's exit, or when the page leaves: the page of back stack entry [id] is no longer going back. */
    fun coveredOver(id: String) { goingBackIds -= id }

    internal fun isGoingBack(id: String) = id in goingBackIds

    internal fun place(key: Any, at: LayoutCoordinates) { if (origins[key] !== at) origins[key] = at }

    internal fun leave(key: Any, at: LayoutCoordinates?) { if (at != null && origins[key] === at) origins.remove(key) }

    /** Where [key]'s origin is in [frame], or null when it is not on screen. */
    internal fun bounds(key: Any, frame: LayoutCoordinates): Rect? {
        val origin = origins[key]?.takeIf { it.isAttached } ?: return null
        if (!frame.isAttached) return null
        val bounds = frame.localBoundingBoxOf(origin, clipBounds = false)
        return bounds.takeIf { !it.isEmpty && it.overlaps(Rect(Offset.Zero, frame.size.toSize())) }
    }
}

val LocalReturns = staticCompositionLocalOf<Returns?> { null }

private class Placed { var at: LayoutCoordinates? = null }

private class LastTarget { var rect: Rect? = null }

/** The card or button that opens the page keyed [key] (see [Origins]): that page shrinks back into it. */
@Composable
fun Modifier.returnOrigin(key: Any): Modifier {
    val returns = LocalReturns.current ?: return this
    val placed = remember(returns, key) { Placed() }
    DisposableEffect(returns, key) { onDispose { returns.leave(key, placed.at) } }
    return this.then(remember(returns, key) { Modifier.onPlaced { placed.at = it; returns.place(key, it) } })
}

/** How long a page takes to go back. The NavHost's pop exit fades the page out over the end of it. */
const val RETURN_MILLIS = 400

/**
 * A page that rounds its corners on its way out and, going back (by button, or following a predictive back gesture),
 * shrinks into the card or button it was opened from, marked [returnOrigin] with key [origin]. When that is not on
 * screen, or the page has no [origin], it shrinks to 90% about its middle instead. [id] is its back stack entry, and
 * [scope] its navigation transition, which a predictive back gesture seeks.
 */
@Composable
fun ReturningPage(id: String, origin: Any?, scope: AnimatedVisibilityScope, content: @Composable () -> Unit) {
    val returns = LocalReturns.current
    val transition = scope.transition
    // Only a page going back takes the return's time; one being covered over leaves as soon as its fade ends. The
    // NavHost's pop exit marks the page before this spec is read.
    val gone = transition.animateFloat(
        transitionSpec = { if (returns?.isGoingBack(id) == true) tween(RETURN_MILLIS, easing = FastOutSlowInEasing) else snap() },
        label = "return",
    ) { if (it == EnterExitState.PostExit) 1f else 0f }
    val corner = transition.animateDp(label = "corner") { if (it == EnterExitState.PostExit) 0.dp else 0.dp // PCRM does not round the page going back }
    // The page's place before it is moved: the origin is measured from here, since the shrunk page cannot measure itself.
    val frame = remember { Placed() }
    // Where the origin last was during this return, so the page keeps heading there if the origin leaves or the list
    // refilters under it (a hashtag or category tapped on the recipe page) instead of jumping to the plain shrink.
    val lastTarget = remember { LastTarget() }
    if (returns != null) DisposableEffect(returns, id) { onDispose { returns.coveredOver(id) } }
    Box(Modifier.fillMaxSize().onPlaced { frame.at = it }) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            val p = gone.value
            val cornerPx = corner.value.toPx()
            val goingBack = returns != null && p > 0f && returns.isGoingBack(id) && size.width > 0f
            if (!goingBack) lastTarget.rect = null
            val target = if (goingBack && origin != null) {
                frame.at?.let { returns.bounds(origin, it) }?.also { lastTarget.rect = it } ?: lastTarget.rect
            } else null
            when {
                target != null -> {
                    // The page's edges move onto the origin's. Its content scales with the width, from the top, and
                    // the bottom is cut off, so a tall page lands as a short card or a round button.
                    val width = lerp(size.width, target.width, p)
                    val height = lerp(size.height, target.height, p)
                    val s = width / size.width
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = s
                    scaleY = s
                    translationX = lerp(0f, target.left, p)
                    translationY = lerp(0f, target.top, p)
                    val radius = lerp(cornerPx, minOf(Corner.xl.toPx(), target.minDimension / 2f), p)
                    shape = TopPart(minOf(size.height, height / s), radius / s)
                    clip = true
                }
                else -> {
                    if (goingBack) {
                        val s = lerp(1f, 0.9f, p)
                        scaleX = s
                        scaleY = s
                    }
                    if (cornerPx > 0f) {
                        shape = RoundedCornerShape(cornerPx)
                        clip = true
                    }
                }
            }
        }) { content() }
    }
}

/** The top [height] of a layer, with round corners. */
private data class TopPart(val height: Float, val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) =
        Outline.Rounded(RoundRect(0f, 0f, size.width, height, CornerRadius(radius)))
}
