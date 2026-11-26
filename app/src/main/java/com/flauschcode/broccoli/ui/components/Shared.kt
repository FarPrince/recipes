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
fun Modifier.sharedPhoto(recipeId: Long): Modifier {
    val shared = LocalSharedTransition.current ?: return this
    val scope = LocalNavAnimatedScope.current ?: return this
    return with(shared) { this@sharedPhoto.sharedElement(rememberSharedContentState("photo-$recipeId"), scope) }
}
