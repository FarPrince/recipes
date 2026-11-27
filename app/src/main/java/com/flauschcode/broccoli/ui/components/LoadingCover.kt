package com.flauschcode.broccoli.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * A solid page with a loading indicator, laid over a form while it fills in (importing a recipe). It hides the
 * empty form and takes every touch, so nothing underneath can be tapped or focused meanwhile.
 */
@Composable
fun LoadingCover(visible: Boolean, label: String?, modifier: Modifier = Modifier) {
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    AnimatedVisibility(visible, modifier = modifier, enter = fadeIn(effects), exit = fadeOut(effects)) {
        Column(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)
                .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            LoadingIndicator(Modifier.size(96.dp))
            if (label != null) Text(label, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium)
        }
    }
}
