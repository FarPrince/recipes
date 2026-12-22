package com.flauschcode.broccoli.ui

import android.content.Intent
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.flauschcode.broccoli.ui.components.LocalPopupHost
import com.flauschcode.broccoli.ui.components.PopupHost
import com.flauschcode.broccoli.ui.components.BottomBars
import com.flauschcode.broccoli.ui.components.BottomBarPage
import com.flauschcode.broccoli.ui.components.LocalBottomBars
import com.flauschcode.broccoli.ui.components.PopupLayer
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import com.flauschcode.broccoli.ui.components.LocalNavAnimatedScope
import com.flauschcode.broccoli.ui.components.LocalSharedTransition
import com.flauschcode.broccoli.ui.components.LocalReturns
import com.flauschcode.broccoli.ui.components.Origins
import com.flauschcode.broccoli.ui.components.RETURN_MILLIS
import com.flauschcode.broccoli.ui.components.ReturningPage
import com.flauschcode.broccoli.ui.components.Returns
import com.flauschcode.broccoli.ui.components.LocalSnackbar
import com.flauschcode.broccoli.ui.components.LocalMessages
import com.flauschcode.broccoli.ui.components.AppMessages
import androidx.compose.runtime.rememberCoroutineScope
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import com.flauschcode.broccoli.ui.components.ChromeHost
import com.flauschcode.broccoli.ui.components.PageChrome
import com.flauschcode.broccoli.ui.components.LocalChromeHost
import com.flauschcode.broccoli.ui.components.LocalEntryId
import com.flauschcode.broccoli.ui.components.LocalRootCoords
import com.flauschcode.broccoli.ui.components.barColor
import com.flauschcode.broccoli.ui.components.RETURN_MILLIS
import com.flauschcode.broccoli.ui.theme.Corner
import androidx.activity.enableEdgeToEdge
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.flauschcode.broccoli.R
import com.flauschcode.broccoli.ui.categories.CategoriesScreen
import com.flauschcode.broccoli.ui.cooking.CookingScreen
import com.flauschcode.broccoli.ui.details.RecipeDetailsScreen
import com.flauschcode.broccoli.ui.editor.EditorScreen
import com.flauschcode.broccoli.ui.recipes.RecipesScreen
import com.flauschcode.broccoli.ui.recipes.RecipesViewModel
import com.flauschcode.broccoli.ui.settings.BackupScreen
import com.flauschcode.broccoli.ui.settings.SettingsScreen
import com.flauschcode.broccoli.ui.theme.BroccoliTheme

class MainActivity : ComponentActivity() {

    /** A recipe link or file this activity was opened with, routed to the editor once. */
    private var pendingRoute by mutableStateOf<EditorRoute?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) pendingRoute = routeFor(intent)
        setContent {
            BroccoliTheme {
                App(pendingRoute) { pendingRoute = null }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        routeFor(intent)?.let { pendingRoute = it }
    }

    private fun routeFor(intent: Intent?): EditorRoute? = when (intent?.action) {
        Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)?.let(::firstUrl)?.let { EditorRoute(importUrl = it) }
        Intent.ACTION_VIEW -> intent.data?.let { EditorRoute(sharedFile = it.toString()) }
        else -> null
    }

    private fun firstUrl(text: String): String? = Regex("""https?://\S+""").find(text)?.value ?: text.trim().takeIf { it.isNotEmpty() }
}

private val BarDecelerate = androidx.compose.animation.core.CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val BarAccelerate = androidx.compose.animation.core.CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun App(pendingRoute: EditorRoute?, onRouteConsumed: () -> Unit) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    // The Recipes list is shared: categories and hashtags in recipes filter it.
    val recipes = graphViewModel { RecipesViewModel(it) }

    LaunchedEffect(pendingRoute) {
        if (pendingRoute != null) { nav.navigate(pendingRoute); onRouteConsumed() }
    }

    val snackbar = remember { SnackbarHostState() }
    val appScope = rememberCoroutineScope()
    val messages = remember { AppMessages(appScope, snackbar) }
    val popups = remember { PopupHost() }
    val bottomBars = remember { BottomBars() }
    val returns = remember { Returns() }
    val chrome = remember { ChromeHost() }
    val rootCoords = remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    CompositionLocalProvider(
        LocalSnackbar provides snackbar, LocalMessages provides messages, LocalPopupHost provides popups, LocalBottomBars provides bottomBars,
        LocalReturns provides returns, LocalChromeHost provides chrome, LocalRootCoords provides rootCoords,
    ) {
    // The frame: the bars at the top and bottom stay while pages come and go; only the page between them (in its
    // rounded panel) moves, and the bars change to the new page's size and buttons.
    // While a back swipe is under way the bars already change to the page it goes back to, and change back if it is cancelled.
    val goingTo = if (chrome.leavingId != null && chrome.leavingId == entry?.id) nav.previousBackStackEntry?.id else null
    val target = (goingTo?.let { chrome.pages[it] }) ?: entry?.id?.let { chrome.pages[it] }
    val shownState = remember { mutableStateOf<PageChrome?>(null) }
    if (target != null && shownState.value !== target) shownState.value = target
    val shown = shownState.value
    val framed = shown?.framed ?: true
    val motion0 = MaterialTheme.motionScheme
    val margin by animateDpAsState(if (framed) 4.dp else 0.dp, motion0.defaultSpatialSpec(), label = "margin")
    val corner by animateDpAsState(if (framed) Corner.xl else 0.dp, motion0.defaultSpatialSpec(), label = "corner")
    val panelShape = RoundedCornerShape(corner)
    // As PCRM changes a heading's name: the old one fades out and the new one fades in, in place, while the bar
    // itself grows or shrinks to the new size. Nothing moves or scales, so nothing seems to come out of the page.
    val fade = motion0.fastEffectsSpec<Float>()
    val barSpec: AnimatedContentTransitionScope<PageChrome?>.() -> ContentTransform = {
        fadeIn(fade) togetherWith fadeOut(fade) using SizeTransform(clip = false) { _, _ -> androidx.compose.animation.core.snap() }
    }
    // The bars are drawn here, outside any Scaffold, so they need the text and icon colour set for them: without it
    // the default is black, which disappears on the dark bar.
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
    Box(Modifier.fillMaxSize().background(barColor).onGloballyPositioned { rootCoords.value = it }) {
        Column(Modifier.fillMaxSize().then(if (framed) Modifier.navigationBarsPadding().imePadding() else Modifier)) {
            AnimatedContent(shown, transitionSpec = barSpec, label = "top bar", modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopStart) { c ->
                Box(Modifier.fillMaxWidth()) { c?.top?.invoke() }
            }
            Box(
                Modifier.weight(1f).fillMaxWidth().padding(start = margin, end = margin, bottom = margin, top = margin * 2)
                    .clip(panelShape).background(MaterialTheme.colorScheme.surface)
                    .then(if (framed) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, panelShape) else Modifier),
            ) {
                Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                    SharedTransitionLayout {
                    CompositionLocalProvider(LocalSharedTransition provides this) {
        // The theme's springs, like every other animation in the app.
        val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
        val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        // Going back, as in the other apps: the page underneath is there at once and settles in from 104%, while the
        // page on top shrinks to 90% (following a back swipe), and fades only at the end.
        val settle = fadeIn(tween(RETURN_MILLIS / 4)) + scaleIn(tween(RETURN_MILLIS), initialScale = 1.04f)
        val land = fadeOut(tween(RETURN_MILLIS / 4, delayMillis = RETURN_MILLIS * 3 / 4))
        val goBack: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = { returns.goingBack(initialState.id); land }
                    NavHost(
            nav, startDestination = RecipesRoute,
            // A new page fades in from 94% while the old one grows to 104%; going back reverses it.
            enterTransition = { fadeIn(effects) + scaleIn(spatial, initialScale = 0.94f) },
            exitTransition = { returns.coveredOver(initialState.id); fadeOut(effects) + scaleOut(spatial, targetScale = 1.04f) },
            popEnterTransition = { settle },
            popExitTransition = goBack,
            // A back swipe has its own pair, which NavHost uses instead of the two above and which by default only
            // shrinks the page to 70% in the middle. It goes back the same way as the back button, following the finger.
            predictivePopEnterTransition = { settle },
            predictivePopExitTransition = { goBack() },
        ) {
            page<RecipesRoute>({ nav.currentBackStackEntry?.id }) {
                RecipesScreen(
                    vm = recipes,
                    open = { nav.navigate(DetailsRoute(it)) },
                    edit = { nav.navigate(EditorRoute(id = it)) },
                    create = { nav.navigate(EditorRoute()) },
                    importUrl = { nav.navigate(EditorRoute(importUrl = it)) },
                    settings = { nav.navigate(SettingsRoute) },
                    editCategories = { nav.navigate(CategoriesRoute) },
                )
            }
            page<CategoriesRoute>({ nav.currentBackStackEntry?.id }) {
                CategoriesScreen(open = { category -> recipes.setCategory(category); nav.popBackStack(RecipesRoute, inclusive = false) }, back = { nav.popBackStack() })
            }
            page<DetailsRoute>({ nav.currentBackStackEntry?.id }) { back ->
                val id = back.toRoute<DetailsRoute>().id
                RecipeDetailsScreen(
                    id = id,
                    back = { nav.popBackStack() },
                    edit = { nav.navigate(EditorRoute(id = id)) },
                    duplicate = { nav.navigate(EditorRoute(duplicateOf = id)) },
                    cook = { nav.navigate(CookingRoute(id)) },
                    hashtag = { tag -> recipes.search(tag); nav.popBackStack(RecipesRoute, inclusive = false) },
                    category = { c -> recipes.showCategory(c); nav.popBackStack(RecipesRoute, inclusive = false) },
                )
            }
            page<EditorRoute>({ nav.currentBackStackEntry?.id }) { back ->
                val route = back.toRoute<EditorRoute>()
                EditorScreen(
                    route = route,
                    close = { nav.popBackStack() },
                    saved = { id ->
                        if (route.id != 0L) nav.popBackStack()
                        else nav.navigate(DetailsRoute(id)) { popUpTo<EditorRoute> { inclusive = true } }
                    },
                )
            }
            page<CookingRoute>({ nav.currentBackStackEntry?.id }) { back -> CookingScreen(back.toRoute<CookingRoute>().id, close = { nav.popBackStack() }) }
            page<SettingsRoute>({ nav.currentBackStackEntry?.id }) {
                SettingsScreen(
                    back = { nav.popBackStack() },
                    backup = { nav.navigate(BackupRoute) },
                )
            }
            page<BackupRoute>({ nav.currentBackStackEntry?.id }) { BackupScreen(back = { nav.popBackStack() }) }
        }
                    }
                    }
                }
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp))
            }
            AnimatedContent(shown, transitionSpec = barSpec, label = "bottom bar", modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomStart) { c ->
                Box(Modifier.fillMaxWidth()) { c?.bottom?.invoke() }
            }
        }
        shown?.overlay?.invoke()
        PopupLayer(popups)
    }
    }
    }
}

/** A destination that hands its transition scope down, for the shared recipe photo. */
private inline fun <reified T : Any> NavGraphBuilder.page(
    crossinline topId: () -> String?,
    noinline origin: (T) -> Any? = { null },
    noinline content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit) =
    composable<T> { entry ->
        // On its way out a page rounds its corners; going back, it shrinks into the card or button it came from.
        val key = remember(entry) { origin(entry.toRoute<T>()) }
        // Tell the frame when this page is the one a back swipe is moving away (its transition is heading out while it is still on top).
        val host = LocalChromeHost.current
        val heading = this@composable.transition.targetState == androidx.compose.animation.EnterExitState.PostExit
        val onTop = topId() == entry.id
        SideEffect {
            if (host != null) {
                if (heading && onTop) host.leavingId = entry.id else if (host.leavingId == entry.id) host.leavingId = null
            }
        }
        DisposableEffect(entry.id) { onDispose { if (host != null && host.leavingId == entry.id) host.leavingId = null } }
        ReturningPage(entry.id, key, this@composable) {
            CompositionLocalProvider(LocalNavAnimatedScope provides this@composable, LocalEntryId provides entry.id) {
                // Each page is opaque, so while one shrinks away going back, the page under it does not show through.
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) { content(entry) }
            }
        }
    }

