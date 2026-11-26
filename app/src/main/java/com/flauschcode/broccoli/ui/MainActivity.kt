package com.flauschcode.broccoli.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material3.Icon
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
import com.flauschcode.broccoli.ui.seasons.SeasonsScreen
import com.flauschcode.broccoli.ui.settings.AboutScreen
import com.flauschcode.broccoli.ui.settings.BackupScreen
import com.flauschcode.broccoli.ui.settings.SettingsScreen
import com.flauschcode.broccoli.ui.settings.SupportScreen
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

private data class TopLevel(val route: Any, val label: Int, val icon: ImageVector, val selectedIcon: ImageVector)

private val topLevel = listOf(
    TopLevel(RecipesRoute, R.string.recipes, Icons.AutoMirrored.Outlined.MenuBook, Icons.AutoMirrored.Filled.MenuBook),
    TopLevel(CategoriesRoute, R.string.categories, Icons.Outlined.Category, Icons.Filled.Category),
    TopLevel(SeasonsRoute, R.string.seasons, Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth),
)

@Composable
private fun App(pendingRoute: EditorRoute?, onRouteConsumed: () -> Unit) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    val current = topLevel.firstOrNull { t -> destination?.hasRoute(t.route::class) == true }
    // The Recipes list is shared: the seasonal calendar and hashtags in recipes filter it.
    val recipes = graphViewModel { RecipesViewModel(it) }

    LaunchedEffect(pendingRoute) {
        if (pendingRoute != null) { nav.navigate(pendingRoute); onRouteConsumed() }
    }

    val adaptive = NavigationSuiteScaffoldDefaults.navigationSuiteType(currentWindowAdaptiveInfo())
    NavigationSuiteScaffold(
        layoutType = if (current != null) adaptive else NavigationSuiteType.None,
        navigationSuiteItems = {
            topLevel.forEach { t ->
                val selected = t == current
                item(
                    selected = selected,
                    onClick = { nav.navigateTopLevel(t.route) },
                    icon = { Icon(if (selected) t.selectedIcon else t.icon, contentDescription = null) },
                    label = { Text(stringResource(t.label)) },
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        NavHost(nav, startDestination = RecipesRoute) {
            composable<RecipesRoute> {
                RecipesScreen(
                    vm = recipes,
                    open = { nav.navigate(DetailsRoute(it)) },
                    create = { nav.navigate(EditorRoute()) },
                    importUrl = { nav.navigate(EditorRoute(importUrl = it)) },
                    settings = { nav.navigate(SettingsRoute) },
                )
            }
            composable<CategoriesRoute> {
                CategoriesScreen(open = { category -> recipes.setCategory(category); nav.navigateTopLevel(RecipesRoute) }, settings = { nav.navigate(SettingsRoute) })
            }
            composable<SeasonsRoute> {
                SeasonsScreen(
                    pick = { food -> recipes.setFood(food); nav.navigateTopLevel(RecipesRoute) },
                    configure = { nav.navigate(SettingsRoute) },
                    settings = { nav.navigate(SettingsRoute) },
                )
            }
            composable<DetailsRoute> { back ->
                val id = back.toRoute<DetailsRoute>().id
                RecipeDetailsScreen(
                    id = id,
                    back = { nav.popBackStack() },
                    edit = { nav.navigate(EditorRoute(id = id)) },
                    duplicate = { nav.navigate(EditorRoute(duplicateOf = id)) },
                    cook = { nav.navigate(CookingRoute(id)) },
                    hashtag = { tag -> recipes.search(tag); nav.popBackStack(RecipesRoute, inclusive = false) },
                )
            }
            composable<EditorRoute> { back ->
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
            composable<CookingRoute> { back -> CookingScreen(back.toRoute<CookingRoute>().id, close = { nav.popBackStack() }) }
            composable<SettingsRoute> {
                SettingsScreen(
                    back = { nav.popBackStack() },
                    backup = { nav.navigate(BackupRoute) },
                    about = { nav.navigate(AboutRoute) },
                    support = { nav.navigate(SupportRoute) },
                )
            }
            composable<BackupRoute> { BackupScreen(back = { nav.popBackStack() }) }
            composable<AboutRoute> { AboutScreen(back = { nav.popBackStack() }) }
            composable<SupportRoute> { SupportScreen(back = { nav.popBackStack() }) }
        }
    }
}

private fun NavHostController.navigateTopLevel(route: Any) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
