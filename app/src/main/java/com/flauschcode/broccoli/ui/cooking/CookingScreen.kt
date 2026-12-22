package com.flauschcode.broccoli.ui.cooking

import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.foundation.focusable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.drop
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import com.flauschcode.broccoli.ui.details.IngredientTicks
import com.flauschcode.broccoli.ui.components.DismissButton
import com.flauschcode.broccoli.ui.components.ConfirmButton
import com.flauschcode.broccoli.ui.components.InfoPill
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.flauschcode.broccoli.R
import com.flauschcode.broccoli.recipe.Recipe
import com.flauschcode.broccoli.recipe.sections.RecipeSections
import com.flauschcode.broccoli.recipe.ingredients.StepIngredients
import com.flauschcode.broccoli.ui.components.SegBlock
import com.flauschcode.broccoli.ui.components.ShapeBadge
import com.flauschcode.broccoli.ui.details.RecipeDetailsViewModel
import com.flauschcode.broccoli.ui.graphViewModel
import com.flauschcode.broccoli.ui.theme.FieldShape
import kotlinx.coroutines.launch

private sealed interface CookPage {
    data object Ingredients : CookPage
    data class Step(val number: Int, val text: String, val section: String?) : CookPage
}

@Composable
fun CookingScreen(id: Long, close: () -> Unit) {
    val vm = graphViewModel(key = "details-$id") { RecipeDetailsViewModel(it, id) }
    val recipe by vm.recipe.collectAsState()
    val r = recipe ?: return
    var scale by rememberSaveable { mutableFloatStateOf(1f) }
    var scaling by remember { mutableStateOf(false) }

    val view = LocalView.current
    DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }

    val ingredientSections = remember(r.ingredients) { RecipeSections.ingredientSections(r.ingredients) }
    val pages = remember(r.ingredients, r.directions) {
        val steps = RecipeSections.directionSections(r.directions).flatMap { s -> s.items.map { CookPage.Step(it.position, it.text, s.title) } }
        (if (ingredientSections.isNotEmpty()) listOf(CookPage.Ingredients) else emptyList()) + steps
    }
    val pager = rememberPagerState { pages.size.coerceAtLeast(1) }
    val startTimer = rememberTimerStarter()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(id) { vm.markCooked() }
    // A tick each time you land on a new step.
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.drop(1).collect { haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) }
    }
    // Volume up and down turn the page, for when your hands are messy.
    val keys = remember { FocusRequester() }
    LaunchedEffect(Unit) { keys.requestFocus() }
    fun turn(by: Int) = scope.launch { pager.animateScrollToPage((pager.currentPage + by).coerceIn(0, (pages.size - 1).coerceAtLeast(0))) }

    com.flauschcode.broccoli.ui.components.PageFrame(
        top = {
            // Progress, the recipe's name and the ingredients adjuster in the header.
            Column {
                com.flauschcode.broccoli.ui.components.PageBar(
                    leading = { com.flauschcode.broccoli.ui.components.BarChip(close) { Icon(Icons.Filled.Close, stringResource(R.string.close)) } },
                    actions = if (ingredientSections.isEmpty()) emptyList() else listOf({ shape, width ->
                        com.flauschcode.broccoli.ui.components.BarTile({ scaling = true }, shape, width) { Icon(Icons.Filled.Tune, stringResource(R.string.adjust_ingredients)) }
                    }),
                    title = { com.flauschcode.broccoli.ui.components.BarTitle(r.title) },
                )
                if (pages.isNotEmpty()) Box(Modifier.fillMaxWidth().background(com.flauschcode.broccoli.ui.components.barColor)) {
                    LinearWavyProgressIndicator(
                        // Follows your finger while you swipe between steps.
                        progress = { ((pager.currentPage + pager.currentPageOffsetFraction + 1f) / pages.size).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 12.dp),
                    )
                }
            }
        },
        bottom = if (pages.isEmpty()) null else ({
            // Back and next in the footer.
            Row(
                Modifier.fillMaxWidth().background(com.flauschcode.broccoli.ui.components.barColor).padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FilledTonalButton(
                    onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } },
                    enabled = pager.currentPage > 0, shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f).size(height = 56.dp, width = 0.dp),
                ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.previous)) }
                val last = pager.currentPage == pages.lastIndex
                Button(
                    onClick = { if (last) close() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(2f).size(height = 56.dp, width = 0.dp),
                ) {
                    Icon(if (last) Icons.Filled.Check else Icons.AutoMirrored.Filled.ArrowForward, null)
                    Text(stringResource(if (last) R.string.done else R.string.next), Modifier.padding(start = 8.dp))
                }
            }
        }),
    ) {
        Column(
            Modifier.fillMaxSize()
            .focusRequester(keys)
            .onPreviewKeyEvent { e ->
                when (e.key) {
                    Key.VolumeDown -> { if (e.type == KeyEventType.KeyDown) turn(1); true }
                    Key.VolumeUp -> { if (e.type == KeyEventType.KeyDown) turn(-1); true }
                    else -> false
                }
            }
            .focusable(),
        ) {
            if (pages.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.no_ingredients_and_directions_message), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                }
                return@Column
            }
            HorizontalPager(pager, modifier = Modifier.weight(1f)) { index ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                        when (val page = pages[index]) {
                            CookPage.Ingredients -> IngredientsPage(r, ingredientSections, scale, vm)
                            is CookPage.Step -> {
                                StepPage(page, pages.count { it is CookPage.Step }) { secondsLabel, seconds ->
                                    startTimer("${r.title.trim()} · $secondsLabel", seconds)
                                }
                                val uses = remember(page, ingredientSections) { StepIngredients.find(page.text, ingredientSections, page.section) }
                                StepUses(r, uses, scale, vm)
                            }
                        }
                    }
                }
            }
            TimersPanel(Modifier.padding(top = 8.dp))
        }
    }

    if (scaling) ScalingDialog(r, vm, scale, onDismiss = { scaling = false }, onScale = { scale = it; scaling = false })
}

@Composable
private fun IngredientsPage(r: Recipe, sections: List<com.flauschcode.broccoli.recipe.sections.Section<com.flauschcode.broccoli.recipe.ingredients.Ingredient>>, scale: Float, vm: RecipeDetailsViewModel) {
    Text(stringResource(R.string.ingredients), style = MaterialTheme.typography.displaySmallEmphasized, color = MaterialTheme.colorScheme.primary)
    if (scale != 1f) Text("×" + "%.2f".format(scale).trimEnd('0').trimEnd('.'), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.size(16.dp))
    sections.forEachIndexed { s, section ->
        section.title?.let { Text(it, style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)) }
        section.items.forEachIndexed { i, ingredient ->
            SegBlock(i, section.items.size) {
                TickableIngredient(r, s, i, ingredient, scale, vm, MaterialTheme.typography.titleLarge, PaddingValues(16.dp))
            }
        }
    }
}

/** One ingredient, scaled, that a tap ticks off: here and on the recipe page alike. */
@Composable
private fun TickableIngredient(
    r: Recipe, section: Int, index: Int, ingredient: com.flauschcode.broccoli.recipe.ingredients.Ingredient,
    scale: Float, vm: RecipeDetailsViewModel, textStyle: TextStyle, padding: PaddingValues,
) {
    val haptics = LocalHapticFeedback.current
    val key = IngredientTicks.key(section, index, ingredient.text)
    val ticked = IngredientTicks.isTicked(r.recipeId, key)
    val alpha by animateFloatAsState(if (ticked) 0.45f else 1f, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "tick")
    val style = textStyle.copy(textDecoration = if (ticked) TextDecoration.LineThrough else null)
    val q = ingredient.quantity.let { if (scale != 1f && it.isNotEmpty()) vm.scaler.from(it, scale) else it }.trim()
    Row(
        Modifier
            .toggleable(ticked, role = Role.Checkbox) { haptics.performHapticFeedback(HapticFeedbackType.SegmentTick); IngredientTicks.toggle(r.recipeId, key) }
            .padding(padding).graphicsLayer { this.alpha = alpha },
    ) {
        if (q.isNotEmpty()) Text(q, style = style, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(end = 12.dp))
        Text(ingredient.text.trim(), style = style)
    }
}

@Composable
private fun StepPage(page: CookPage.Step, total: Int, startTimer: (String, Long) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ShapeBadge(page.number.toString(), MaterialShapes.Cookie9Sided, Modifier.size(56.dp))
        Spacer(Modifier.size(12.dp))
        Text(stringResource(R.string.step_of, page.number, total), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    page.section?.let { InfoPill(Icons.AutoMirrored.Filled.Label, it, Modifier.padding(top = 12.dp)) }
    Spacer(Modifier.size(16.dp))
    Text(page.text, style = MaterialTheme.typography.headlineSmall)
    val label = page.section ?: stringResource(R.string.step_of, page.number, total)
    StepTimerChips(page.text, label, startTimer, Modifier.padding(top = 16.dp))
}

/** The ingredients this step mentions, scaled like the ingredients page and ticked in step with it. */
@Composable
private fun StepUses(r: Recipe, uses: List<StepIngredients.Hit>, scale: Float, vm: RecipeDetailsViewModel) {
    if (uses.isEmpty()) return
    Text(
        stringResource(R.string.step_uses), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
    )
    uses.forEachIndexed { n, hit ->
        SegBlock(n, uses.size) {
            TickableIngredient(r, hit.section, hit.index, hit.ingredient, scale, vm, MaterialTheme.typography.titleMedium, PaddingValues(horizontal = 16.dp, vertical = 12.dp))
        }
    }
}

@Composable
private fun ScalingDialog(r: Recipe, vm: RecipeDetailsViewModel, current: Float, onDismiss: () -> Unit, onScale: (Float) -> Unit) {
    val base = vm.baseServings(r)
    var simple by rememberSaveable { mutableStateOf(base != null) }
    var servings by rememberSaveable { mutableStateOf(base?.let { (it.quantity * current).toInt().toString() } ?: "1") }
    var factor by rememberSaveable { mutableStateOf(current.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.adjust_ingredients)) },
        text = {
            Column {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(selected = simple, enabled = base != null, onClick = { simple = true }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text(stringResource(R.string.scaling_simple)) }
                    SegmentedButton(selected = !simple, onClick = { simple = false }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text(stringResource(R.string.scaling_pro)) }
                }
                Spacer(Modifier.size(16.dp))
                if (simple) OutlinedTextField(servings, { servings = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.servings)) }, suffix = { Text(base?.label.orEmpty()) }, singleLine = true, shape = FieldShape, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                else OutlinedTextField(factor, { factor = it }, label = { Text(stringResource(R.string.scaling_factor)) }, singleLine = true, shape = FieldShape, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            }
        },
        confirmButton = {
            ConfirmButton(stringResource(android.R.string.ok), onClick = {
                val s = if (simple && base != null) servings.toIntOrNull()?.takeIf { it > 0 }?.let { it.toFloat() / base.quantity }
                else factor.replace(',', '.').toFloatOrNull()?.takeIf { it > 0 }
                if (s != null) onScale(s)
            })
        },
        dismissButton = { DismissButton(onDismiss) },
    )
}
