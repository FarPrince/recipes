package com.flauschcode.broccoli.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransition = compositionLocalOf<SharedTransitionScope?> { null }
val LocalNavAnimatedScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** The recipe photo flies from its card into the details page (and back) under this key. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedPhoto(recipeId: Long, joinWhenEntering: Boolean = true): Modifier {
    val shared = LocalSharedTransition.current ?: return this
    val scope = LocalNavAnimatedScope.current ?: return this
    // Going back (by button or by a predictive back gesture), the list's card does not take part: the photo stays
    // in the page being swiped away, which shrinks as one card. Flying it out on its own left a hole in the page.
    if (!joinWhenEntering) {
        val t = scope.transition
        if (t.targetState == androidx.compose.animation.EnterExitState.Visible && t.currentState != androidx.compose.animation.EnterExitState.Visible) return this
    }
    return with(shared) { this@sharedPhoto.sharedElement(rememberSharedContentState("photo-$recipeId"), scope) }
}

/**
 * For a recipe without a photo, its title flies from the card into the page header instead, scaling between the
 * two text sizes. Like [sharedPhoto], the card does not take part when going back.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedTitle(recipeId: Long, joinWhenEntering: Boolean = true): Modifier {
    val shared = LocalSharedTransition.current ?: return this
    val scope = LocalNavAnimatedScope.current ?: return this
    if (!joinWhenEntering) {
        val t = scope.transition
        if (t.targetState == androidx.compose.animation.EnterExitState.Visible && t.currentState != androidx.compose.animation.EnterExitState.Visible) return this
    }
    return with(shared) {
        this@sharedTitle.sharedBounds(
            rememberSharedContentState("title-$recipeId"), scope,
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(androidx.compose.ui.layout.ContentScale.Fit, androidx.compose.ui.Alignment.TopStart),
        )
    }
}
