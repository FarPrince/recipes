package com.flauschcode.broccoli.ui.details

import com.flauschcode.broccoli.ui.components.Origins
import com.flauschcode.broccoli.ui.components.returnOrigin
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.material3.IconButtonShapes
import com.flauschcode.broccoli.ui.components.BackCircle
import com.flauschcode.broccoli.ui.components.TitlePill
import com.flauschcode.broccoli.ui.components.TitleBarColors
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.unit.Dp
import com.flauschcode.broccoli.ui.components.handOver
import com.flauschcode.broccoli.ui.components.settle
import androidx.compose.ui.unit.Constraints
import com.flauschcode.broccoli.ui.components.statusBarScrim
import android.content.Intent
import androidx.compose.animation.animateContentSize
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.Surface
import androidx.compose.runtime.derivedStateOf
import com.flauschcode.broccoli.ui.components.InfoPill
import com.flauschcode.broccoli.ui.components.KitMenu
import com.flauschcode.broccoli.ui.components.KitMenuItem
import com.flauschcode.broccoli.ui.components.LocalMessages
import com.flauschcode.broccoli.ui.components.sharedPhoto
import com.flauschcode.broccoli.ui.components.sharedTitle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.filled.Toc
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import com.flauschcode.broccoli.recipe.cooking.NutritionScaler
import com.flauschcode.broccoli.recipe.directions.Direction
import com.flauschcode.broccoli.recipe.ingredients.Ingredient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.flauschcode.broccoli.R
import com.flauschcode.broccoli.backup.v2.BackupFormat
import com.flauschcode.broccoli.recipe.Recipe
import com.flauschcode.broccoli.category.Category
import com.flauschcode.broccoli.recipe.sections.RecipeSections
import com.flauschcode.broccoli.ui.components.SectionTitle
import com.flauschcode.broccoli.ui.components.SegBlock
import com.flauschcode.broccoli.ui.components.ShapeBadge
import com.flauschcode.broccoli.ui.graphViewModel
import com.flauschcode.broccoli.ui.recipes.RecipeImage
import com.flauschcode.broccoli.ui.theme.Corner
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset
import com.flauschcode.broccoli.ui.cooking.StepTimerChips
import com.flauschcode.broccoli.ui.cooking.rememberTimerStarter
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration

/** A fixed width read at layout time, so an animated width does not recompose its caller. */
private fun Modifier.animatedWidth(width: () -> Dp) = layout { m, c ->
    val w = width().roundToPx().coerceAtLeast(0)
    val placeable = m.measure(c.copy(minWidth = w, maxWidth = w))
    layout(w, placeable.height) { placeable.place(0, 0) }
}

private val stepShapes = listOf(
    MaterialShapes.Cookie4Sided, MaterialShapes.Sunny, MaterialShapes.Cookie6Sided, MaterialShapes.Clover4Leaf,
    MaterialShapes.Pentagon, MaterialShapes.Cookie7Sided, MaterialShapes.SoftBurst, MaterialShapes.Flower,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecipeDetailsScreen(id: Long, back: () -> Unit, edit: () -> Unit, duplicate: () -> Unit, cook: () -> Unit, hashtag: (String) -> Unit, category: (Category) -> Unit) {
    val vm = graphViewModel(key = "details-$id") { RecipeDetailsViewModel(it, id) }
    val recipe by vm.recipe.collectAsState()
    val r = recipe ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var scale by rememberSaveable(id) { mutableFloatStateOf(1f) }
    var menu by remember { mutableStateOf(false) }
    var outline by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    val labels = Labels(stringResource(R.string.ingredients), stringResource(R.string.directions), stringResource(R.string.nutritional_values), stringResource(R.string.notes))
    val blocks = remember(r.imageName, r.ingredients, r.directions, r.nutritionalValues, r.notes) { blocksFor(r, labels) }
    val headings = blocks.withIndex().filter { it.value.heading != null }
    val messages = LocalMessages.current

    // The toolbar folds into the Cook button when you scroll down, and opens again when you scroll up or reach the top.
    var expandedByScroll by remember { mutableStateOf(true) }
    val atTop by remember { derivedStateOf { !list.canScrollBackward } }
    val toolbarExpanded = expandedByScroll || atTop
    val foldOnScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -1f) expandedByScroll = false else if (available.y > 1f) expandedByScroll = true
                return Offset.Zero
            }
        }
    }
    val startTimer = rememberTimerStarter()
    val toolbarHaptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val topInset = WindowInsets.statusBars.getTop(density) + with(density) { 64.dp.roundToPx() }
    var pageTitle by remember { mutableStateOf<TextLayoutResult?>(null) }
    // Where the title lands in the pill, in the screen's box, and the height of that line.
    var landing by remember { mutableStateOf(Offset.Zero) }
    var landingHeight by remember { mutableIntStateOf(0) }
    var screenBox by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val hasPhoto = r.imageName.isNotEmpty()
    // The big title's top on screen, while its item is laid out.
    fun pageTitleY(): Float? = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 1 }?.let { it.offset + with(density) { 20.dp.toPx() } }
    // How far the big title has travelled into the pill, 0 to 1: it moves over the last stretch before it reaches it.
    val titleRise by remember(density) {
        derivedStateOf {
            val travel = with(density) { 48.dp.toPx() }
            val y = pageTitleY()
            when {
                y != null -> ((landing.y + travel - y) / travel).coerceIn(0f, 1f)
                list.firstVisibleItemIndex > 1 -> 1f
                else -> 0f
            }
        }
    }
    val pillShown by remember { derivedStateOf { titleRise >= 1f } }
    // How filled in the bar's background is: with a photo, once the page reaches the bar; without one, with the title.
    val barFill by remember(density, hasPhoto) {
        derivedStateOf {
            val header = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 1 }
            if (!hasPhoto) (titleRise * 2f).coerceAtMost(1f)
            else when {
                header != null -> with(density) { (topInset + 24.dp.toPx() - header.offset) / 24.dp.toPx() }.coerceIn(0f, 1f)
                list.firstVisibleItemIndex > 1 -> 1f
                else -> 0f
            }
        }
    }
    // The section you are in, and the next heading while it rises to the bar's edge.
    fun headingRise(index: Int): Float {
        val item = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return if (index < list.firstVisibleItemIndex) 1f else 0f
        // Rolls in over the heading's own height as it rises to the bar, and is in place once it touches it.
        return ((topInset + item.size - item.offset).toFloat() / item.size.coerceAtLeast(1)).coerceIn(0f, 1f)
    }
    // The heading you are under, the next one while it rolls in, and how far it has.
    val sections by remember(headings) {
        derivedStateOf {
            val rises = headings.map { headingRise(it.index) }
            val current = headings.getOrNull(rises.indexOfLast { it >= 1f })?.value?.heading
            val i = rises.indexOfFirst { it > 0f && it < 1f }
            Triple(current, headings.getOrNull(i)?.value?.heading, if (i >= 0) rises[i] else 0f)
        }
    }

    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch {
            val ok = vm.exportPdf(uri, scale)
            messages.show(context.getString(if (ok) R.string.pdf_saved else R.string.recipe_could_not_be_exported_message))
        }
    }

    Scaffold(contentWindowInsets = WindowInsets(0)) { _ ->
        Box(Modifier.fillMaxSize().onGloballyPositioned { screenBox = it }) {
            LazyColumn(state = list, contentPadding = PaddingValues(bottom = 120.dp), modifier = Modifier.fillMaxSize().nestedScroll(foldOnScroll)) {
                itemsIndexed(blocks, key = { i, b -> b.key ?: "b$i" }) { _, block ->
                    when (block) {
                        // The photo scrolls at half speed inside its own rounded slot, so the page slides up over it.
                        Block.Photo -> Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(bottomStart = Corner.xl, bottomEnd = Corner.xl))) {
                            RecipeImage(
                                r.imageName, vm.images,
                                Modifier
                                    .graphicsLayer { if (list.firstVisibleItemIndex == 0) translationY = list.firstVisibleItemScrollOffset / 2f }
                                    .fillMaxSize().sharedPhoto(r.recipeId, onPage = true),
                            )
                        }
                        Block.NoPhoto -> Spacer(Modifier.statusBarsPadding().height(56.dp))
                        Block.Header -> Header(r, hashtag, category, hidden = { titleRise > 0f }) { pageTitle = it }
                        is Block.IngredientsTitle -> IngredientsTitle(r, vm, scale) { scale = it }
                        is Block.DirectionsTitle -> SectionTitle(stringResource(R.string.directions), Modifier.padding(horizontal = 20.dp).padding(top = 12.dp))
                        is Block.Sub -> SubHeader(block.title)
                        is Block.IngredientRow -> IngredientRow(block, r.recipeId, vm, scale)
                        is Block.StepRow -> StepRow(block) { label, seconds -> startTimer("${r.title.trim()} · $label", seconds) }
                        is Block.TextBlock ->
                            if (block.title == R.string.nutritional_values) NutritionSection(block.text, vm.baseServings(r)?.let { it.quantity * scale }, hashtag)
                            else TextSection(stringResource(block.title), block.text, hashtag)
                    }
                }
            }

            // No bar: a round back button and, once the big title has moved up into it, a pill with the title and
            // the section you are in. The title travels from the page into the pill, shrinking as it goes; each
            // section name rolls in as its heading slides up to the pill. Tap the pill for the contents.
            Box(Modifier.fillMaxWidth().statusBarScrim { barFill }) {
                Row(
                    Modifier.statusBarsPadding().fillMaxWidth().height(64.dp).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BackCircle(back)
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f).padding(end = 8.dp)) {
                        TitlePill(
                            fill = { (titleRise - 0.3f) / 0.7f },
                            onClick = if (pillShown && headings.size >= 2) ({ outline = true }) else null,
                        ) {
                            Column(Modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())) {
                                Text(
                                    r.title, style = MaterialTheme.typography.titleMediumEmphasized, color = TitleBarColors.onPill,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .onGloballyPositioned { c ->
                                            landingHeight = c.size.height
                                            screenBox?.takeIf { it.isAttached }?.let { landing = it.localPositionOf(c, Offset.Zero) }
                                        }
                                        .graphicsLayer { alpha = if (titleRise <= 0f) 0f else handOver(titleRise) },
                                )
                                val (current, incoming) = sections
                                val rise = { sections.third }
                                if (current != null || incoming != null) Box(Modifier.clipToBounds()) {
                                    val style = MaterialTheme.typography.labelMedium
                                    val color = TitleBarColors.onPill.copy(alpha = 0.8f)
                                    Text(
                                        current.orEmpty(), style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.graphicsLayer { val k = rise(); alpha = 1f - k; translationY = -k * size.height },
                                    )
                                    if (incoming != null) Text(
                                        incoming, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.graphicsLayer { val k = rise(); alpha = k; translationY = (1f - k) * size.height },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // The big title itself on its way up: drawn where the page has it, then shrinking and sliding into the
            // pill. Lines after the first fold away as it goes, and the pill's own (ellipsized) title takes over at the end.
            val pageStyle = MaterialTheme.typography.headlineMediumEmphasized
            val barStyle = MaterialTheme.typography.titleMediumEmphasized
            val shrink = barStyle.fontSize.value / pageStyle.fontSize.value
            val fromColor = MaterialTheme.colorScheme.onSurface
            val toColor = TitleBarColors.onPill
            BasicText(
                r.title, style = pageStyle,
                // Read while drawing, so scrolling does not recompose the screen.
                color = { lerp(fromColor, toColor, settle(titleRise)) },
                modifier = Modifier
                    // Laid out at exactly the page title's width, so it wraps the same way.
                    .layout { m, c ->
                        val w = pageTitle?.layoutInput?.constraints?.maxWidth ?: (c.maxWidth - 40.dp.roundToPx())
                        val placeable = m.measure(Constraints(minWidth = 0, maxWidth = w))
                        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                    }
                    .graphicsLayer {
                        val t = titleRise
                        // It reaches the pill a little before the end, and the pill's own title takes over in place.
                        val p = settle(t)
                        alpha = if (t <= 0f) 0f else 1f - handOver(t)
                        val s = lerp(1f, shrink, p)
                        scaleX = s; scaleY = s
                        transformOrigin = TransformOrigin(0f, 0f)
                        val firstLine = pageTitle?.let { it.getLineBottom(0) - it.getLineTop(0) } ?: size.height
                        val landY = landing.y + (landingHeight - firstLine * shrink) / 2f
                        translationX = lerp(20.dp.toPx(), landing.x, p)
                        translationY = lerp(pageTitleY() ?: landY, landY, p)
                    }
                    .drawWithContent {
                        val firstLine = pageTitle?.getLineBottom(0) ?: size.height
                        clipRect(bottom = lerp(size.height, firstLine, settle(titleRise))) { this@drawWithContent.drawContent() }
                    },
            )

            // The toolbar and Cook share one width. Scrolling down folds the toolbar to just its contents button
            // (or ⋮ when the recipe has no sections), and Cook widens into the freed space with its label.
            // Read only in layout and drawing, so the fold animates without recomposing the screen.
            val fold = animateFloatAsState(if (toolbarExpanded) 0f else 1f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "fold")
            val showCookLabel by remember { derivedStateOf { fold.value > 0.5f } }
            val hasToc = headings.size >= 2
            val slot = 48.dp
            val folding = if (hasToc) 3 else 2
            val moreButton: @Composable () -> Unit = {
                Box {
                    IconButton(shapes = IconButtonShapes(CircleShape, CircleShape), onClick = { menu = true }, modifier = Modifier.size(slot)) { Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more)) }
                    KitMenu(expanded = menu, onDismiss = { menu = false }) {
                        KitMenuItem(stringResource(R.string.share_action), icon = Icons.Filled.Share, onClick = {
                            menu = false
                            vm.shareText()?.let { context.startActivity(Intent.createChooser(it, null)) }
                        })
                        KitMenuItem(stringResource(R.string.share_as_file_action), icon = Icons.Outlined.Description, onClick = {
                            menu = false
                            scope.launch {
                                val intent = try { vm.shareFile() } catch (e: Exception) { null }
                                if (intent != null) context.startActivity(Intent.createChooser(intent, null))
                                else messages.show(context.getString(R.string.recipe_could_not_be_exported_message))
                            }
                        })
                        KitMenuItem(stringResource(R.string.create_pdf), icon = Icons.Filled.PictureAsPdf, onClick = { menu = false; pdf.launch(BackupFormat.slug(r.title) + ".pdf") })
                        KitMenuItem(stringResource(R.string.duplicate_action), icon = Icons.Filled.ContentCopy, onClick = { menu = false; duplicate() })
                        KitMenuItem(stringResource(R.string.delete_action), icon = Icons.Filled.Delete, destructive = true, onClick = {
                            menu = false
                            // Remove, then offer Undo: no confirmation dialog.
                            vm.deleteWithUndo { undo, commit ->
                                messages.undoable(context.getString(R.string.recipe_deleted_message), context.getString(R.string.undo), undo, commit)
                                back()
                            }
                        })
                    }
                }
            }
            val editButton: @Composable () -> Unit = {
                IconButton(shapes = IconButtonDefaults.shapes(), onClick = edit, modifier = Modifier.size(slot)) { Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit_action)) }
            }
            val favoriteButton: @Composable () -> Unit = {
                IconToggleButton(shapes = IconButtonDefaults.toggleableShapes(), checked = r.isFavorite, modifier = Modifier.size(slot), onCheckedChange = {
                    toolbarHaptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff); vm.toggleFavorite()
                }) {
                    Icon(
                        if (r.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = stringResource(if (r.isFavorite) R.string.remove_from_favorite_action else R.string.mark_as_favorite_action),
                    )
                }
            }
            // The buttons that fold away: a window that narrows and fades, anchored so the kept button stays put.
            val foldingRow: @Composable () -> Unit = {
                Box(
                    Modifier.animatedWidth { slot * folding * (1f - fold.value) }.height(slot).clipToBounds().graphicsLayer { alpha = 1f - fold.value },
                    contentAlignment = if (hasToc) Alignment.CenterEnd else Alignment.CenterStart,
                ) {
                    Row(Modifier.wrapContentWidth(if (hasToc) Alignment.End else Alignment.Start, unbounded = true)) {
                        if (hasToc) moreButton()
                        editButton()
                        favoriteButton()
                    }
                }
            }
            Row(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().offset(y = (-16).dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(shape = CircleShape, color = TitleBarColors.pill, contentColor = TitleBarColors.onPill, shadowElevation = 3.dp) {
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (hasToc) {
                            foldingRow()
                            IconButton(shapes = IconButtonShapes(CircleShape, CircleShape), onClick = { outline = true }, modifier = Modifier.size(slot)) {
                                Icon(Icons.AutoMirrored.Filled.Toc, contentDescription = stringResource(R.string.jump_to))
                            }
                        } else {
                            moreButton()
                            foldingRow()
                        }
                    }
                }
                Surface(
                    onClick = cook, shape = MaterialTheme.shapes.large, color = TitleBarColors.back, contentColor = TitleBarColors.onBack,
                    shadowElevation = 3.dp, modifier = Modifier.returnOrigin(Origins.cook(r.recipeId)).height(64.dp).animatedWidth { 64.dp + slot * folding * fold.value },
                ) {
                    Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.cook_action))
                        // Once there is room, the label joins the icon.
                        if (showCookLabel) Text(
                            stringResource(R.string.cook_action), style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false,
                            modifier = Modifier.padding(start = 8.dp).graphicsLayer { alpha = (fold.value - 0.5f) * 2f },
                        )
                    }
                }
            }
        }
    }

    if (outline) OutlineSheet(
        headings = headings.map { (i, b) -> Triple(i, b.heading!!, b is Block.Sub) },
        current = list.firstVisibleItemIndex,
        onDismiss = { outline = false },
        onPick = { index ->
            outline = false
            scope.launch { list.animateScrollToItem(index, -topInset) }
        },
    )

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Header(r: Recipe, hashtag: (String) -> Unit, category: (Category) -> Unit, hidden: () -> Boolean, onTitleLayout: (TextLayoutResult) -> Unit) {
    val context = LocalContext.current
    Column(Modifier.padding(horizontal = 20.dp).padding(top = 20.dp)) {
        // Once it starts moving to the pill, the copy drawn over the page takes its place.
        Text(
            r.title, style = MaterialTheme.typography.headlineMediumEmphasized, onTextLayout = onTitleLayout,
            modifier = (if (r.imageName.isEmpty()) Modifier.sharedTitle(r.recipeId, onPage = true) else Modifier).graphicsLayer { alpha = if (hidden()) 0f else 1f },
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            if (r.servings.isNotBlank()) InfoPill(Icons.Outlined.People, r.servings, Modifier.align(Alignment.CenterVertically))
            if (r.preparationTime.isNotBlank()) InfoPill(Icons.Outlined.Schedule, r.preparationTime, Modifier.align(Alignment.CenterVertically))
            if (r.source.isNotBlank()) {
                val isUrl = r.source.startsWith("http")
                AssistChip(
                    onClick = { if (isUrl) context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(r.source))) },
                    label = { Text(if (isUrl) android.net.Uri.parse(r.source).host ?: r.source else r.source, maxLines = 1) },
                    leadingIcon = { Icon(Icons.Outlined.Link, null, Modifier.size(18.dp)) },
                    modifier = Modifier.widthIn(max = 280.dp),
                )
            }
            r.categories.forEach { c -> AssistChip(onClick = { category(c) }, label = { Text(c.name) }) }
        }
        if (r.description.isNotBlank()) {
            Text(linkified(r.description, hashtag), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp))
        }
    }
}

/** The page as a flat list, so the outline can jump to any heading by its index. */
private sealed interface Block {
    val key: String? get() = null
    val heading: String? get() = null

    data object Photo : Block
    data object NoPhoto : Block
    data object Header : Block
    data class IngredientsTitle(override val heading: String) : Block { override val key get() = "ingredients" }
    data class DirectionsTitle(override val heading: String) : Block { override val key get() = "directions" }
    data class Sub(val title: String, val id: String) : Block { override val key get() = id; override val heading get() = title }
    data class IngredientRow(val ingredient: Ingredient, val section: Int, val index: Int, val count: Int) : Block
    data class StepRow(val step: Direction, val index: Int, val count: Int) : Block
    data class TextBlock(val title: Int, val text: String, override val heading: String) : Block { override val key get() = "t$title" }
}

private class Labels(val ingredients: String, val directions: String, val nutrition: String, val notes: String)

private fun blocksFor(r: Recipe, labels: Labels): List<Block> = buildList {
    add(if (r.imageName.isEmpty()) Block.NoPhoto else Block.Photo)
    add(Block.Header)
    val ingredients = RecipeSections.ingredientSections(r.ingredients)
    if (ingredients.isNotEmpty()) {
        add(Block.IngredientsTitle(labels.ingredients))
        ingredients.forEachIndexed { s, section ->
            section.title?.let { add(Block.Sub(it, "is$s")) }
            section.items.forEachIndexed { i, ing -> add(Block.IngredientRow(ing, s, i, section.items.size)) }
        }
    }
    val directions = RecipeSections.directionSections(r.directions)
    if (directions.isNotEmpty()) {
        add(Block.DirectionsTitle(labels.directions))
        directions.forEachIndexed { s, section ->
            section.title?.let { add(Block.Sub(it, "ds$s")) }
            section.items.forEachIndexed { i, step -> add(Block.StepRow(step, i, section.items.size)) }
        }
    }
    if (r.nutritionalValues.isNotBlank()) add(Block.TextBlock(R.string.nutritional_values, r.nutritionalValues, labels.nutrition))
    if (r.notes.isNotBlank()) add(Block.TextBlock(R.string.notes, r.notes, labels.notes))
}

@Composable
private fun IngredientsTitle(r: Recipe, vm: RecipeDetailsViewModel, scale: Float, setScale: (Float) -> Unit) {
    val haptics = LocalHapticFeedback.current
    // The stepper's right edge lines up with the ingredient rows below (16dp), with a gap before the first row.
    Row(Modifier.padding(start = 20.dp, end = 16.dp).padding(top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        SectionTitle(stringResource(R.string.ingredients), Modifier.weight(1f))
        val base = vm.baseServings(r)
        if (base != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 12.dp)) {
                FilledTonalIconButton(
                    onClick = { val n = (base.quantity * scale).toInt() - 1; if (n >= 1) { haptics.performHapticFeedback(HapticFeedbackType.SegmentTick); setScale(n.toFloat() / base.quantity) } },
                    shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(48.dp),
                ) { Icon(Icons.Filled.Remove, stringResource(R.string.fewer_servings)) }
                // The number rolls up for more servings and down for fewer.
                val spatial = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()
                val effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                AnimatedContent(
                    targetState = base.quantity * scale,
                    transitionSpec = {
                        val up = targetState > initialState
                        (slideInVertically(spatial) { if (up) it else -it } + fadeIn(effects)) togetherWith
                            (slideOutVertically(spatial) { if (up) -it else it } + fadeOut(effects))
                    },
                    contentAlignment = Alignment.Center, label = "servings",
                ) { n ->
                    Text(
                        if (n % 1f == 0f) n.toInt().toString() else "%.1f".format(n),
                        style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.widthIn(min = 28.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
                FilledTonalIconButton(
                    onClick = { val n = (base.quantity * scale).toInt() + 1; haptics.performHapticFeedback(HapticFeedbackType.SegmentTick); setScale(n.toFloat() / base.quantity) },
                    shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(48.dp),
                ) { Icon(Icons.Filled.Add, stringResource(R.string.more_servings)) }
            }
        }
    }
}

@Composable
private fun IngredientRow(block: Block.IngredientRow, recipeId: Long, vm: RecipeDetailsViewModel, scale: Float) {
    val ingredient = block.ingredient
    val key = IngredientTicks.key(block.section, block.index, ingredient.text)
    val ticked = IngredientTicks.isTicked(recipeId, key)
    val haptics = LocalHapticFeedback.current
    val alpha by animateFloatAsState(if (ticked) 0.45f else 1f, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "tick")
    // Tap an ingredient once you have it: it is struck through and dimmed.
    SegBlock(block.index, block.count, Modifier.padding(horizontal = 16.dp)) {
        Row(
            Modifier
                .toggleable(ticked, role = Role.Checkbox) { haptics.performHapticFeedback(HapticFeedbackType.SegmentTick); IngredientTicks.toggle(recipeId, key) }
                .padding(horizontal = 16.dp, vertical = 12.dp).heightIn(min = 24.dp)
                .graphicsLayer { this.alpha = alpha },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val quantity = if (scale != 1f && ingredient.quantity.isNotEmpty()) vm.scaler.from(ingredient.quantity, scale) else ingredient.quantity
            // Scaled amounts crossfade when the servings change.
            Crossfade(quantity, Modifier.weight(1f), MaterialTheme.motionScheme.defaultEffectsSpec(), label = "quantity") { q ->
                Text(
                    buildAnnotatedString {
                        if (q.isNotBlank()) {
                            pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold)); append(q.trim()); pop(); append(" ")
                        }
                        append(ingredient.text.trim())
                    },
                    style = MaterialTheme.typography.bodyLarge.copy(textDecoration = if (ticked) TextDecoration.LineThrough else null),
                )
            }
        }
    }
}

@Composable
private fun StepRow(block: Block.StepRow, startTimer: (String, Long) -> Unit) {
    val step = block.step
    SegBlock(block.index, block.count, Modifier.padding(horizontal = 16.dp)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            ShapeBadge(step.position.toString(), stepShapes[(step.position - 1) % stepShapes.size])
            Spacer(Modifier.size(12.dp))
            Column {
                Text(step.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 6.dp))
                // A timer for every time the step mentions, as in cooking mode.
                StepTimerChips(step.text, stringResource(R.string.step_n, step.position), startTimer, Modifier.padding(top = 8.dp))
            }
        }
    }
}

/** Like the outline in Google Docs: every heading of the recipe, tap one to scroll to it. */
@Composable
private fun OutlineSheet(headings: List<Triple<Int, String, Boolean>>, current: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val active = headings.lastOrNull { it.first <= current }?.first
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Text(
            stringResource(R.string.jump_to), style = MaterialTheme.typography.titleLargeEmphasized,
            modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp),
        )
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            items(headings) { (index, title, sub) ->
                val selected = index == active
                Text(
                    title,
                    style = if (sub) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleMedium,
                    color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                        .clip(CircleShape)
                        .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable { onPick(index) }
                        .padding(start = if (sub) 36.dp else 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
                )
            }
        }
    }
}

@Composable
private fun SubHeader(title: String) {
    Text(
        title, style = MaterialTheme.typography.titleMediumEmphasized, color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp),
    )
}

/**
 * Nutrition from recipe sites is per serving, so it stays the same when you change the servings. The toggle shows
 * the whole recipe instead: every number multiplied by the servings you are making.
 */
@Composable
private fun NutritionSection(text: String, servings: Float?, hashtag: (String) -> Unit) {
    var total by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(stringResource(R.string.nutritional_values), Modifier.padding(horizontal = 4.dp).weight(1f))
        }
        if (servings != null && servings > 0f) {
            val n = if (servings % 1f == 0f) servings.toInt().toString() else "%.1f".format(servings)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                SegmentedButton(selected = !total, onClick = { total = false }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text(stringResource(R.string.per_serving)) }
                SegmentedButton(selected = total, onClick = { total = true }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text(stringResource(R.string.all_servings, n)) }
            }
        }
        val shown = if (total && servings != null) NutritionScaler.scale(NutritionScaler.withoutServingLines(text), servings) else text
        SegBlock(0, 1) { Text(linkified(shown, hashtag), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(16.dp)) }
    }
}

@Composable
private fun TextSection(title: String, text: String, hashtag: (String) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        SectionTitle(title, Modifier.padding(horizontal = 4.dp).padding(top = 12.dp))
        SegBlock(0, 1) { Text(linkified(text, hashtag), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(16.dp)) }
    }
}

private val HASHTAG = Regex("""#[^\s!@#$%^&*()=+./,\[{\]};:'"?><]+""")
private val URL = Regex("""https?://\S+""")

/** Hashtags search the recipe list, links open in the browser. */
@Composable
private fun linkified(text: String, hashtag: (String) -> Unit): AnnotatedString {
    val style = TextLinkStyles(SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium))
    return remember(text, style) {
        buildAnnotatedString {
            val matches = (HASHTAG.findAll(text) + URL.findAll(text)).sortedBy { it.range.first }
            var i = 0
            for (m in matches) {
                if (m.range.first < i) continue
                append(text.substring(i, m.range.first))
                val link = if (m.value.startsWith("#")) LinkAnnotation.Clickable(m.value, style) { hashtag(m.value) } else LinkAnnotation.Url(m.value, style)
                withLink(link) { append(m.value) }
                i = m.range.last + 1
            }
            append(text.substring(i))
        }
    }
}
