package com.flauschcode.broccoli.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.flauschcode.broccoli.ui.theme.Corner

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransition = compositionLocalOf<SharedTransitionScope?> { null }
val LocalNavAnimatedScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * The shared-transition scopes a card and its page fly between, or null when there are none, or when going back
 * and the card should not take part ([joinWhenEntering] false).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun sharedScopes(joinWhenEntering: Boolean): Pair<SharedTransitionScope, AnimatedVisibilityScope>? {
    val shared = LocalSharedTransition.current ?: return null
    val scope = LocalNavAnimatedScope.current ?: return null
    if (!joinWhenEntering) {
        val t = scope.transition
        if (t.targetState == EnterExitState.Visible && t.currentState != EnterExitState.Visible) return null
    }
    return shared to scope
}

/** The recipe photo flies from its card into the details page (and back) under this key. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedPhoto(recipeId: Long, onPage: Boolean): Modifier {
    // Going back (by button or by a predictive back gesture), the list's card does not take part: the photo stays
    // in the page being swiped away, which shrinks as one card. Flying it out on its own left a hole in the page.
    val (shared, scope) = sharedScopes(joinWhenEntering = onPage) ?: return this
    // In flight the photo is drawn above both screens, outside the card's and the page's clips, so it carries its
    // own: the card's round top corners turn into the page's round bottom ones as it goes, instead of flying square
    // and snapping round on landing.
    val onPageState = if (onPage) EnterExitState.Visible else EnterExitState.PostExit
    val toPage = scope.transition.animateFloat(transitionSpec = { spring(stiffness = Spring.StiffnessMediumLow) }, label = "photo corners") {
        if (it == onPageState) 1f else 0f
    }
    val corners = remember(toPage) { PhotoCorners { toPage.value } }
    return with(shared) {
        this@sharedPhoto.sharedElement(
            rememberSharedContentState("photo-$recipeId"), scope,
            clipInOverlayDuringTransition = remember(corners) { OverlayClip(corners) },
        )
    }
}

/** Rounds the top corners at [toPage] 0 (the card) and the bottom ones at 1 (the page), read at draw time. */
private class PhotoCorners(private val toPage: () -> Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { Corner.xl.toPx() }
        val p = toPage().coerceIn(0f, 1f)
        // The top stays round all the way (the card's corners, then the page panel's), so nothing pops in on landing.
        val top = CornerRadius(r)
        val bottom = CornerRadius(r * p)
        return Outline.Rounded(RoundRect(size.toRect(), top, top, bottom, bottom))
    }
}

/**
 * For a recipe without a photo, its title flies from the card into the page header instead, scaling between the
 * two text sizes. Like [sharedPhoto], the card does not take part when going back.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedTitle(recipeId: Long, onPage: Boolean): Modifier {
    val (shared, scope) = sharedScopes(joinWhenEntering = onPage) ?: return this
    return with(shared) {
        this@sharedTitle.sharedBounds(
            rememberSharedContentState("title-$recipeId"), scope,
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.Fit, Alignment.TopStart),
        )
    }
}
