package com.flauschcode.broccoli.ui.recipes

import android.content.ClipboardManager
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.material3.animateFloatingActionButton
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
import com.flauschcode.broccoli.R
import com.flauschcode.broccoli.category.Category
import com.flauschcode.broccoli.recipe.Recipe
import com.flauschcode.broccoli.recipe.images.RecipeImageService
import com.flauschcode.broccoli.ui.components.EmptyState
import com.flauschcode.broccoli.ui.components.SearchPill
import com.flauschcode.broccoli.ui.theme.CardShape

@Composable
fun RecipesScreen(vm: RecipesViewModel, open: (Long) -> Unit, create: () -> Unit, importUrl: (String) -> Unit, settings: () -> Unit) {
    val filter by vm.filter.collectAsState()
    val recipes by vm.recipes.collectAsState()
    val categories by vm.categories.collectAsState()
    var fabOpen by rememberSaveable { mutableStateOf(false) }
    var importing by rememberSaveable { mutableStateOf(false) }
    val grid = rememberLazyGridState()
    val fabVisible by remember { derivedStateOf { grid.firstVisibleItemIndex == 0 || !grid.isScrollInProgress } }

    BackHandler(fabOpen) { fabOpen = false }

    Scaffold(
        floatingActionButton = {
            FloatingActionButtonMenu(
                expanded = fabOpen,
                button = {
                    ToggleFloatingActionButton(
                        checked = fabOpen,
                        onCheckedChange = { fabOpen = it },
                        modifier = Modifier
                            .animateFloatingActionButton(visible = fabVisible || fabOpen, alignment = Alignment.BottomEnd)
                            .semantics { stateDescription = if (fabOpen) "Expanded" else "Collapsed"; contentDescription = "Add recipe" },
                    ) {
                        val painter = if (checkedProgress > 0.5f) rememberVectorPainter(Icons.Filled.Close) else rememberVectorPainter(Icons.Filled.Add)
                        Icon(painter, contentDescription = null, modifier = Modifier.animateIcon({ checkedProgress }))
                    }
                },
            ) {
                FloatingActionButtonMenuItem(
                    onClick = { fabOpen = false; importing = true },
                    icon = { Icon(Icons.Filled.Link, contentDescription = null) },
                    text = { Text(stringResource(R.string.import_from_web)) },
                )
                FloatingActionButtonMenuItem(
                    onClick = { fabOpen = false; create() },
                    icon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                    text = { Text(stringResource(R.string.new_recipe)) },
                )
            }
        },
    ) { padding ->
        LazyVerticalGrid(
            state = grid,
            columns = GridCells.Adaptive(168.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                        SearchPill(
                            value = filter.query, onValueChange = vm::setQuery,
                            placeholder = stringResource(R.string.search_in, filter.food?.name ?: filter.category.name),
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = settings, shapes = IconButtonDefaults.shapes()) {
                            Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.settings))
                        }
                    }
                    FilterRow(vm, filter, categories)
                }
            }
            val list = recipes
            when {
                list == null -> {}
                list.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                    val nothingAtAll = filter.query.isBlank() && filter.category == vm.all && filter.food == null
                    when {
                        filter.category == vm.seasonal && !vm.seasonsConfigured -> EmptyState(
                            Icons.Filled.Eco, stringResource(R.string.seasonal_recipes), stringResource(R.string.seasons_not_configured_message),
                            action = { TextButton(onClick = settings) { Text(stringResource(R.string.configure_seasons_action)) } },
                        )
                        nothingAtAll -> EmptyState(
                            Icons.Outlined.Restaurant, stringResource(R.string.no_recipes_yet), stringResource(R.string.create_first_recipe),
                        )
                        else -> EmptyState(Icons.Outlined.Restaurant, stringResource(R.string.no_recipes_found), stringResource(R.string.no_recipes_found_hint))
                    }
                }
                else -> items(list, key = { it.recipeId }) { recipe ->
                    RecipeCard(recipe, vm.images, onClick = { open(recipe.recipeId) }, modifier = Modifier.animateItem())
                }
            }
        }
    }

    if (importing) ImportDialog(onDismiss = { importing = false }, onImport = { importing = false; importUrl(it) })
}

@Composable
private fun FilterRow(vm: RecipesViewModel, filter: RecipeFilter, categories: List<Category>) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
        filter.food?.let { food ->
            item {
                InputChip(
                    selected = true, onClick = vm::clearFood, label = { Text(food.name) },
                    leadingIcon = { Icon(Icons.Filled.Eco, contentDescription = null, Modifier.size(InputChipDefaults.IconSize)) },
                    trailingIcon = { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear), Modifier.size(InputChipDefaults.IconSize)) },
                )
            }
        }
        val fixed = listOf(vm.all, vm.favorites, vm.seasonal, vm.unassigned)
        items(fixed + categories, key = { it.categoryId }) { category ->
            val selected = filter.food == null && filter.category == category
            FilterChip(
                selected = selected,
                onClick = { vm.setCategory(category) },
                label = { Text(category.name) },
                leadingIcon = when (category) {
                    vm.favorites -> ({ Icon(Icons.Filled.Favorite, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) })
                    vm.seasonal -> ({ Icon(Icons.Filled.Eco, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) })
                    else -> null
                },
            )
        }
    }
}

@Composable
fun RecipeCard(recipe: Recipe, images: RecipeImageService, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = onClick, shape = CardShape, modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Box {
            RecipeImage(recipe.imageName, images, Modifier.fillMaxWidth().aspectRatio(4f / 3f))
            if (recipe.isFavorite) {
                Icon(
                    Icons.Filled.Favorite, contentDescription = stringResource(R.string.favorites),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, androidx.compose.foundation.shape.CircleShape).padding(6.dp).size(16.dp),
                )
            }
        }
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(recipe.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (recipe.preparationTime.isNotEmpty()) {
                Spacer(Modifier.size(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Schedule, contentDescription = null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(4.dp))
                    Text(recipe.preparationTime, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

/** A recipe photo, or a tinted placeholder with the broccoli when there is none. */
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
        AsyncImage(model = file, contentDescription = stringResource(R.string.recipe_photo_accessibility), contentScale = ContentScale.Crop, modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest))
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
        confirmButton = { TextButton(enabled = url.isNotBlank(), onClick = { onImport(url.trim()) }) { Text(stringResource(R.string.import_action)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}
