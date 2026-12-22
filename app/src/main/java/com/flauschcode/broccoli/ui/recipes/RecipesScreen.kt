package com.flauschcode.broccoli.ui.recipes

import com.flauschcode.broccoli.ui.components.Origins
import com.flauschcode.broccoli.ui.components.returnOrigin
import android.content.ClipboardManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import com.flauschcode.broccoli.ui.components.ConfirmButton
import com.flauschcode.broccoli.ui.components.DismissButton
import com.flauschcode.broccoli.ui.components.KitMenu
import com.flauschcode.broccoli.ui.components.sharedTitle
import com.flauschcode.broccoli.ui.components.KitMenuItem
import com.flauschcode.broccoli.ui.components.SlideButton
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import com.flauschcode.broccoli.ui.components.sharedPhoto
import kotlinx.coroutines.launch
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.flauschcode.broccoli.ui.components.bottomBarOf
import com.flauschcode.broccoli.ui.components.BottomBarPage
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.takeOrElse
import coil3.compose.AsyncImage
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ripple
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Switch
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import android.content.Intent
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.flauschcode.broccoli.ui.components.LocalMessages
import com.flauschcode.broccoli.R
import com.flauschcode.broccoli.category.Category
import com.flauschcode.broccoli.recipe.Recipe
import com.flauschcode.broccoli.recipe.images.RecipeImageService
import com.flauschcode.broccoli.ui.components.EmptyState
import com.flauschcode.broccoli.ui.components.SearchPill
import com.flauschcode.broccoli.ui.components.TopLevelBar
import com.flauschcode.broccoli.ui.theme.CardShape

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecipesScreen(vm: RecipesViewModel, open: (Long) -> Unit, edit: (Long) -> Unit, create: () -> Unit, importUrl: (String) -> Unit, settings: () -> Unit, editCategories: () -> Unit) {
    val filter by vm.filter.collectAsState()
    val recipes by vm.recipes.collectAsState()
    val categories by vm.categories.collectAsState()
    var importing by rememberSaveable { mutableStateOf(false) }
    val grid = vm.grid

    val scrolledDown by remember { derivedStateOf { grid.firstVisibleItemIndex >= 4 } }
    val filtered = filter.query.isNotBlank() || filter.category != vm.all || filter.maxMinutes != null
    val scope = rememberCoroutineScope()
    val sort by vm.sort.collectAsState()
    var sortMenu by remember { mutableStateOf(false) }
    var cardMenu by remember { mutableStateOf<Long?>(null) }
    val context = LocalContext.current
    val messages = LocalMessages.current
    val haptics = LocalHapticFeedback.current
    // The title and button pills fill in with colour once cards are scrolling underneath them.
    // When a filter, the search or the order changes, the cards deal in again, one after another.
    val dealtAt = remember(recipes) { vm.dealFor(Triple(filter, sort, recipes != null)) }
    // Cards that were already on screen glide to their new place; only the ones that appear deal in.
    val onScreen = remember { object { var ids = emptySet<Long>() } }
    val known = remember(dealtAt) { onScreen.ids }
    SideEffect { onScreen.ids = recipes?.map { it.recipeId }?.toSet().orEmpty() }
    val topFill by animateFloatAsState(if (grid.canScrollBackward) 1f else 0f, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "top")

    Scaffold(
        topBar = {
            TopLevelBar(
                onSettings = settings,
                fill = { topFill },
                actions = {
                    Box {
                        // The button squares up while its menu is out, and rounds again when the menu goes.
                        IconToggleButton(
                            checked = sortMenu, onCheckedChange = { sortMenu = it }, shapes = IconButtonDefaults.toggleableShapes(),
                            colors = IconButtonDefaults.iconToggleButtonColors(
                                checkedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                checkedContentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = stringResource(R.string.sort))
                        }
                        KitMenu(expanded = sortMenu, onDismiss = { sortMenu = false }) {
                            listOf(RecipeSort.TITLE to R.string.sort_title, RecipeSort.NEWEST to R.string.sort_newest, RecipeSort.COOKED to R.string.sort_cooked).forEach { (order, label) ->
                                KitMenuItem(stringResource(label), selected = sort == order, onClick = { sortMenu = false; vm.setSort(order) })
                            }
                        }
                    }
                    IconButton(onClick = { importing = true }, shapes = IconButtonDefaults.shapes()) {
                        Icon(Icons.Filled.Link, contentDescription = stringResource(R.string.import_from_web))
                    }
                    IconButton(onClick = create, shapes = IconButtonDefaults.shapes(), modifier = Modifier.returnOrigin(Origins.NEW_RECIPE)) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.new_recipe))
                    }
                },
            ) {
                Text(stringResource(R.string.recipes), style = MaterialTheme.typography.headlineMediumEmphasized)
            }
        },
        bottomBar = {
            // A floating bar with rounded corners, above the navigation bar; the grid scrolls under and around it,
            // and it rides up with the keyboard.
            Box(Modifier.windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)).padding(start = 12.dp, end = 12.dp, bottom = 12.dp).bottomBarOf(BottomBarPage.RECIPES)) {
                Surface(
                    shape = RoundedCornerShape(36.dp), color = MaterialTheme.colorScheme.surfaceContainer,
                    shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth(),
                ) {
                    // A chip already sits below the top of its larger touch target, so that part of the inset comes free.
                    val chipTouchInset = ((LocalMinimumInteractiveComponentSize.current.takeOrElse { 0.dp } - FilterChipDefaults.Height) / 2).coerceAtLeast(0.dp)
                    Column(Modifier.padding(top = BarInset - chipTouchInset)) {
                        FilterRow(vm, filter, categories, editCategories)
                        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = BarInset), verticalAlignment = Alignment.CenterVertically) {
                            SlideButton(
                                scrolledDown, Icons.Filled.ArrowUpward, stringResource(R.string.scroll_to_top),
                                onClick = { scope.launch { grid.animateScrollToItem(0) } },
                            )
                            SlideButton(filtered, Icons.Filled.Close, stringResource(R.string.clear_filters), onClick = vm::clear)
                            SearchPill(
                                value = filter.query, onValueChange = vm::setQuery,
                                placeholder = stringResource(R.string.search_in, filter.category.name.trim()),
                                container = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        LazyVerticalStaggeredGrid(
            state = grid,
            columns = StaggeredGridCells.Adaptive(168.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalItemSpacing = 12.dp,
            modifier = Modifier.fillMaxSize(),
        ) {
            val list = recipes
            when {
                list == null -> {}
                list.isEmpty() -> item(span = StaggeredGridItemSpan.FullLine) {
                    if (!filtered) EmptyState(Icons.Outlined.Restaurant, stringResource(R.string.no_recipes_yet), stringResource(R.string.create_first_recipe))
                    else EmptyState(
                        Icons.Outlined.Restaurant, stringResource(R.string.no_recipes_found), stringResource(R.string.no_recipes_found_hint),
                        action = { FilledTonalButton(onClick = vm::clear, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.clear_filters)) } },
                    )
                }
                else -> itemsIndexed(list, key = { _, r -> r.recipeId }) { index, recipe ->
                    Box(
                        Modifier
                            .animateItem(fadeInSpec = null, placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec())
                            .dealIn(dealtAt, index, recipe.recipeId in known),
                    ) {
                        RecipeCard(
                            recipe, vm.images, onClick = { open(recipe.recipeId) },
                            onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); cardMenu = recipe.recipeId },
                        )
                        // Long-press a card for its quick actions.
                        KitMenu(expanded = cardMenu == recipe.recipeId, onDismiss = { cardMenu = null }) {
                            KitMenuItem(
                                stringResource(if (recipe.isFavorite) R.string.remove_from_favorite_action else R.string.mark_as_favorite_action),
                                icon = if (recipe.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                onClick = { cardMenu = null; vm.toggleFavorite(recipe) },
                            )
                            KitMenuItem(stringResource(R.string.edit_action), icon = Icons.Filled.Edit, onClick = { cardMenu = null; edit(recipe.recipeId) })
                            KitMenuItem(stringResource(R.string.share_action), icon = Icons.Filled.Share, onClick = {
                                cardMenu = null; context.startActivity(Intent.createChooser(vm.shareText(recipe), null))
                            })
                            KitMenuItem(stringResource(R.string.delete_action), icon = Icons.Filled.Delete, destructive = true, onClick = {
                                cardMenu = null
                                vm.deleteWithUndo(recipe) { undo, commit ->
                                    messages.undoable(context.getString(R.string.recipe_deleted_message), context.getString(R.string.undo), undo, commit)
                                }
                            })
                        }
                    }
                }
            }
        }
    }

    if (importing) ImportDialog(onDismiss = { importing = false }, onImport = { importing = false; importUrl(it) })
}

/** The gap between the floating bar's edges and what it holds: above the chips' visible tops and below the search pill. */
private val BarInset = 20.dp

/**
 * How much time you have (a clock), favourites (a heart), and a dropdown with the categories and "No category",
 * on one line. Nothing chosen means all recipes; tap a chosen filter again to drop it.
 */
@Composable
private fun FilterRow(vm: RecipesViewModel, filter: RecipeFilter, categories: List<Category>, editCategories: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var timeMenu by remember { mutableStateOf(false) }
    val includeUntimed by vm.includeUntimed.collectAsState()
    val chosen = categories.firstOrNull { it == filter.category } ?: filter.category.takeIf { it == vm.unassigned }
    val chosenName = when (chosen) { null -> null; vm.unassigned -> stringResource(R.string.no_category); else -> chosen.name.trim() }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            val max = filter.maxMinutes
            FilterChip(
                selected = max != null, onClick = { timeMenu = true }, modifier = Modifier.fillMaxWidth(),
                label = {
                    Centered {
                        Icon(Icons.Outlined.Schedule, contentDescription = stringResource(R.string.time_filter), modifier = Modifier.size(FilterChipDefaults.IconSize))
                        if (max != null) Text(minutesLabel(max), maxLines = 1, modifier = Modifier.padding(start = 6.dp))
                    }
                },
            )
            KitMenu(expanded = timeMenu, onDismiss = { timeMenu = false }) {
                KitMenuItem(stringResource(R.string.time_any), selected = max == null, onClick = { timeMenu = false; vm.setMaxMinutes(null) })
                TIME_CHOICES.forEach { m ->
                    KitMenuItem(stringResource(R.string.time_up_to, minutesLabel(m)), selected = max == m, onClick = { timeMenu = false; vm.setMaxMinutes(m) })
                }
                HorizontalDivider(Modifier.padding(vertical = 4.dp, horizontal = 12.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .toggleable(includeUntimed, role = Role.Switch) { vm.setIncludeUntimed(it) }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.time_include_untimed), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f).padding(end = 12.dp))
                    Switch(checked = includeUntimed, onCheckedChange = null)
                }
            }
        }
        val fav = filter.category == vm.favorites
        FilterChip(
            selected = fav, onClick = { vm.toggleCategory(vm.favorites) }, modifier = Modifier.weight(1f),
            label = {
                Centered {
                    Icon(
                        if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, contentDescription = stringResource(R.string.favorites),
                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                    )
                }
            },
        )
        Box(Modifier.weight(1f)) {
            // Just the arrow until a category is chosen; then its name too.
            FilterChip(
                selected = chosen != null, onClick = { menu = true }, modifier = Modifier.fillMaxWidth(),
                label = {
                    Centered {
                        if (chosenName != null) Text(chosenName, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false).padding(end = 4.dp))
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = stringResource(R.string.category), Modifier.size(FilterChipDefaults.IconSize))
                    }
                },
            )
            KitMenu(expanded = menu, onDismiss = { menu = false }) {
                categories.forEach { c ->
                    KitMenuItem(c.name.trim(), onClick = { menu = false; vm.toggleCategory(c) }, selected = c == chosen)
                }
                KitMenuItem(stringResource(R.string.no_category), onClick = { menu = false; vm.toggleCategory(vm.unassigned) }, selected = chosen == vm.unassigned)
                HorizontalDivider(Modifier.padding(vertical = 4.dp, horizontal = 12.dp))
                KitMenuItem(stringResource(R.string.edit_categories), icon = Icons.Filled.Edit, onClick = { menu = false; editCategories() })
            }
        }
    }
}

/**
 * A card dealt onto the grid: it rises, grows and fades in, a little after the one before it. Cards that only
 * scroll into view later, long after the deal, just appear.
 */
@Composable
private fun Modifier.dealIn(dealtAt: Long, index: Int, known: Boolean = false): Modifier {
    val fresh = remember(dealtAt) { !known && android.os.SystemClock.uptimeMillis() - dealtAt < 400 }
    val p = remember(dealtAt) { androidx.compose.animation.core.Animatable(if (fresh) 0f else 1f) }
    androidx.compose.runtime.LaunchedEffect(dealtAt) {
        if (fresh) {
            kotlinx.coroutines.delay(minOf(index, 8) * 35L)
            p.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.75f, stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow))
        }
    }
    return graphicsLayer {
        val v = p.value
        alpha = v.coerceIn(0f, 1f)
        val scale = 0.92f + 0.08f * v
        scaleX = scale; scaleY = scale
        translationY = (1f - v) * 28.dp.toPx()
    }
}

/** A chip label that takes the chip's whole width with its content in the middle. */
@Composable
private fun Centered(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, content = content)

private val TIME_CHOICES = listOf(15, 30, 45, 60, 90, 120)

@Composable
private fun minutesLabel(m: Int): String = when {
    m < 60 -> stringResource(R.string.time_minutes, m)
    m % 60 == 0 -> stringResource(R.string.time_hours, (m / 60).toString())
    m % 60 == 30 -> stringResource(R.string.time_hours, "${m / 60}½")
    else -> stringResource(R.string.time_minutes, m)
}

/** A card that is only as tall as what it shows: the photo (if any), name, time, categories and description. */
@Composable
fun RecipeCard(recipe: Recipe, images: RecipeImageService, onClick: () -> Unit, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val squash by animateFloatAsState(if (pressed) 0.97f else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "press")
    Card(
        shape = CardShape,
        modifier = modifier
            .returnOrigin(Origins.recipe(recipe.recipeId))
            .graphicsLayer { scaleX = squash; scaleY = squash }
            .clip(CardShape)
            .combinedClickable(interactionSource = interaction, indication = ripple(), onClick = onClick, onLongClick = onLongClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        val hasImage = recipe.imageName.isNotEmpty()
        if (hasImage) {
            Box {
                RecipeImage(recipe.imageName, images, Modifier.fillMaxWidth().aspectRatio(4f / 3f).sharedPhoto(recipe.recipeId, onPage = false))
                if (recipe.isFavorite) FavoriteBadge(Modifier.align(Alignment.TopEnd).padding(8.dp))
            }
        }
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    recipe.title, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).then(if (hasImage) Modifier else Modifier.sharedTitle(recipe.recipeId, onPage = false)),
                )
                if (!hasImage && recipe.isFavorite) FavoriteBadge(Modifier.padding(start = 6.dp))
            }
            if (recipe.preparationTime.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Schedule, contentDescription = null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(4.dp))
                    Text(recipe.preparationTime, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
            if (recipe.categories.isNotEmpty()) {
                Text(
                    recipe.categories.joinToString(" · ") { it.name.trim() }, style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (recipe.description.isNotBlank()) {
                Text(
                    recipe.description.trim(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun FavoriteBadge(modifier: Modifier = Modifier) {
    Icon(
        Icons.Filled.Favorite, contentDescription = stringResource(R.string.favorites),
        tint = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier.background(MaterialTheme.colorScheme.primaryContainer, CircleShape).padding(6.dp).size(16.dp),
    )
}

/** A recipe photo, or a tinted placeholder with the broccoli when there is none (used by the editor's photo slot). */
@Composable
fun RecipeImage(imageName: String, images: RecipeImageService, modifier: Modifier = Modifier) {
    if (imageName.isEmpty()) {
        Box(modifier.background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
            Icon(
                androidx.compose.ui.res.painterResource(R.drawable.ic_broccoli), contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.5f), modifier = Modifier.size(48.dp),
            )
        }
    } else {
        val file = remember(imageName) { images.findImage(imageName) }
        val context = LocalContext.current
        // Photos fade in rather than pop in once loaded.
        val request = remember(file) { ImageRequest.Builder(context).data(file).crossfade(true).build() }
        AsyncImage(model = request, contentDescription = stringResource(R.string.recipe_photo_accessibility), contentScale = ContentScale.Crop, modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest))
    }
}

@Composable
private fun ImportDialog(onDismiss: () -> Unit, onImport: (String) -> Unit) {
    val context = LocalContext.current
    var url by rememberSaveable {
        val clip = (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
        val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString().orEmpty()
        mutableStateOf(Regex("""https?://\S+""").find(text)?.value.orEmpty())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Link, contentDescription = null) },
        title = { Text(stringResource(R.string.import_from_web)) },
        text = {
            Column {
                Text(stringResource(R.string.import_from_web_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.size(12.dp))
                OutlinedTextField(
                    value = url, onValueChange = { url = it }, singleLine = true, label = { Text("URL") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    shape = com.flauschcode.broccoli.ui.theme.FieldShape, modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { ConfirmButton(stringResource(R.string.import_action), onClick = { onImport(url.trim()) }, enabled = url.isNotBlank()) },
        dismissButton = { DismissButton(onDismiss) },
    )
}
