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
fun Modifier.sharedPhoto(recipeId: Long, joinWhenEntering: Boolean = true): Modifier {
    // Going back (by button or by a predictive back gesture), the list's card does not take part: the photo stays
    // in the page being swiped away, which shrinks as one card. Flying it out on its own left a hole in the page.
    val (shared, scope) = sharedScopes(joinWhenEntering) ?: return this
    return with(shared) { this@sharedPhoto.sharedElement(rememberSharedContentState("photo-$recipeId"), scope) }
}

/**
 * For a recipe without a photo, its title flies from the card into the page header instead, scaling between the
 * two text sizes. Like [sharedPhoto], the card does not take part when going back.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedTitle(recipeId: Long, joinWhenEntering: Boolean = true): Modifier {
    val (shared, scope) = sharedScopes(joinWhenEntering) ?: return this
    return with(shared) {
        this@sharedTitle.sharedBounds(
            rememberSharedContentState("title-$recipeId"), scope,
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.Fit, Alignment.TopStart),
        )
    }
}
