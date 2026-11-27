package com.flauschcode.broccoli.ui.recipes

import android.content.ClipboardManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.filled.ArrowUpward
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
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import coil3.compose.AsyncImage
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.draw.shadow
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ripple
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import android.content.Intent
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.flauschcode.broccoli.ui.components.LocalMessages
import com.flauschcode.broccoli.ui.components.KitMenu
import com.flauschcode.broccoli.ui.components.KitMenuItem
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
    val grid = rememberLazyStaggeredGridState()

    val scrolledDown by remember { derivedStateOf { grid.firstVisibleItemIndex >= 4 } }
    val filtered = filter.query.isNotBlank() || filter.category != vm.all
    val scope = rememberCoroutineScope()
    val sort by vm.sort.collectAsState()
    var sortMenu by remember { mutableStateOf(false) }
    var cardMenu by remember { mutableStateOf<Long?>(null) }
    val context = LocalContext.current
    val messages = LocalMessages.current
    val haptics = LocalHapticFeedback.current
    // The bars take on a container tint once cards are scrolling underneath them.
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<androidx.compose.ui.graphics.Color>()
    // The top bar takes a clear container tint plus a soft shadow once cards pass under it (surfaceContainer alone was too faint to notice).
    val topColor by animateColorAsState(if (grid.canScrollBackward) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface, effects, label = "top")
    val topShadow by animateDpAsState(if (grid.canScrollBackward) 3.dp else 0.dp, label = "topShadow")

    Scaffold(
        topBar = {
            TopLevelBar(
                onSettings = settings,
                color = topColor,
                modifier = Modifier.shadow(topShadow, RectangleShape, clip = false),
                actions = {
                    Box {
                        IconButton(onClick = { sortMenu = true }, shapes = IconButtonDefaults.shapes()) {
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
                    IconButton(onClick = create, shapes = IconButtonDefaults.shapes()) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.new_recipe))
                    }
                },
            ) {
                Text(stringResource(R.string.recipes), style = MaterialTheme.typography.headlineMediumEmphasized, modifier = Modifier.padding(start = 4.dp))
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
                    Column(Modifier.padding(top = 4.dp)) {
                        FilterRow(vm, filter, categories, editCategories)
                        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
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
                    val nothingAtAll = filter.query.isBlank() && filter.category == vm.all
                    if (nothingAtAll) EmptyState(Icons.Outlined.Restaurant, stringResource(R.string.no_recipes_yet), stringResource(R.string.create_first_recipe))
                    else EmptyState(
                        Icons.Outlined.Restaurant, stringResource(R.string.no_recipes_found), stringResource(R.string.no_recipes_found_hint),
                        action = { FilledTonalButton(onClick = vm::clear, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.clear_filters)) } },
                    )
                }
                else -> items(list, key = { it.recipeId }) { recipe ->
                    Box(Modifier.animateItem()) {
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

/**
 * All recipes, favourites (a heart), a dropdown with the categories, and recipes without a category, always on
 * one line: the category dropdown and the last chip give up width (and ellipsize) when the screen is narrow.
 */
@Composable
private fun FilterRow(vm: RecipesViewModel, filter: RecipeFilter, categories: List<Category>, editCategories: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val selectedCategory = categories.firstOrNull { it == filter.category }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 8.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = filter.category == vm.all, onClick = { vm.setCategory(vm.all) },
            label = { Text(stringResource(R.string.all_recipes), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        )
        val fav = filter.category == vm.favorites
        FilterChip(
            selected = fav, onClick = { vm.setCategory(if (fav) vm.all else vm.favorites) },
            label = {
                Icon(
                    if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, contentDescription = stringResource(R.string.favorites),
                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                )
            },
        )
        Box(Modifier.weight(1f, fill = false)) {
            FilterChip(
                selected = selectedCategory != null, onClick = { menu = true },
                label = { Text(selectedCategory?.name?.trim() ?: stringResource(R.string.category), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) },
            )
            KitMenu(expanded = menu, onDismiss = { menu = false }) {
                categories.forEach { c ->
                    KitMenuItem(c.name.trim(), onClick = { menu = false; vm.setCategory(c) }, selected = c == selectedCategory)
                }
                if (categories.isEmpty()) KitMenuItem(stringResource(R.string.no_categories_message), onClick = {}, enabled = false)
                HorizontalDivider(Modifier.padding(vertical = 4.dp, horizontal = 12.dp))
                KitMenuItem(stringResource(R.string.edit_categories), icon = Icons.Filled.Edit, onClick = { menu = false; editCategories() })
            }
        }
        FilterChip(
            selected = filter.category == vm.unassigned, onClick = { vm.setCategory(vm.unassigned) },
            label = { Text(stringResource(R.string.no_category), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier.weight(1f, fill = false),
        )
    }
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
            .graphicsLayer { scaleX = squash; scaleY = squash }
            .clip(CardShape)
            .combinedClickable(interactionSource = interaction, indication = ripple(), onClick = onClick, onLongClick = onLongClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        val hasImage = recipe.imageName.isNotEmpty()
        if (hasImage) {
            Box {
                RecipeImage(recipe.imageName, images, Modifier.fillMaxWidth().aspectRatio(4f / 3f).sharedPhoto(recipe.recipeId, joinWhenEntering = false))
                if (recipe.isFavorite) FavoriteBadge(Modifier.align(Alignment.TopEnd).padding(8.dp))
            }
        }
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    recipe.title, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).then(if (hasImage) Modifier else Modifier.sharedTitle(recipe.recipeId, joinWhenEntering = false)),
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
