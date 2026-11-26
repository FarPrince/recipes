package com.flauschcode.broccoli.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flauschcode.broccoli.BroccoliApplication
import com.flauschcode.broccoli.di.ApplicationComponent

/** The Dagger graph, for code that is not member-injected (Compose screens, workers). */
val Context.graph: ApplicationComponent get() = (applicationContext as BroccoliApplication).component

/** A ViewModel built from the Dagger graph. */
@Composable
inline fun <reified VM : ViewModel> graphViewModel(key: String? = null, noinline create: (ApplicationComponent) -> VM): VM {
    val graph = LocalContext.current.graph
    return viewModel(key = key) { create(graph) }
}
