package com.flauschcode.broccoli.ui.details

import android.content.Intent
import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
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
import com.flauschcode.broccoli.recipe.sections.RecipeSections
import com.flauschcode.broccoli.ui.components.SectionTitle
import com.flauschcode.broccoli.ui.components.SegBlock
import com.flauschcode.broccoli.ui.components.ShapeBadge
import com.flauschcode.broccoli.ui.graphViewModel
import com.flauschcode.broccoli.ui.recipes.RecipeImage
import com.flauschcode.broccoli.ui.theme.Corner
import kotlinx.coroutines.launch

private val stepShapes = listOf(
    MaterialShapes.Cookie4Sided, MaterialShapes.Sunny, MaterialShapes.Cookie6Sided, MaterialShapes.Clover4Leaf,
    MaterialShapes.Pentagon, MaterialShapes.Cookie7Sided, MaterialShapes.SoftBurst, MaterialShapes.Flower,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecipeDetailsScreen(id: Long, back: () -> Unit, edit: () -> Unit, duplicate: () -> Unit, cook: () -> Unit, hashtag: (String) -> Unit) {
    val vm = graphViewModel(key = "details-$id") { RecipeDetailsViewModel(it, id) }
    val recipe by vm.recipe.collectAsState()
    val r = recipe ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var scale by rememberSaveable(id) { mutableFloatStateOf(1f) }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch {
            val ok = vm.exportPdf(uri, scale)
            Toast.makeText(context, if (ok) R.string.pdf_saved else R.string.recipe_could_not_be_exported_message, Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(contentWindowInsets = WindowInsets(0)) { _ ->
        Box(Modifier.fillMaxSize()) {
            LazyColumn(contentPadding = PaddingValues(bottom = 120.dp), modifier = Modifier.fillMaxSize()) {
                item {
                    RecipeImage(
                        r.imageName, vm.images,
                        Modifier.fillMaxWidth().aspectRatio(if (r.imageName.isEmpty()) 2.2f else 4f / 3f)
                            .clip(RoundedCornerShape(bottomStart = Corner.xl, bottomEnd = Corner.xl)),
                    )
                }
                item { Header(r, hashtag) }
                ingredients(r, vm, scale) { scale = it }
                directions(r)
                if (r.nutritionalValues.isNotBlank()) item { TextSection(stringResource(R.string.nutritional_values), r.nutritionalValues, hashtag) }
                if (r.notes.isNotBlank()) item { TextSection(stringResource(R.string.notes), r.notes, hashtag) }
            }

            FilledTonalIconButton(
                onClick = back, shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.statusBarsPadding().padding(12.dp),
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }

            HorizontalFloatingToolbar(
                expanded = true,
                colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().offset(y = (-16).dp),
            ) {
                IconToggleButton(checked = r.isFavorite, onCheckedChange = { vm.toggleFavorite() }) {
                    Icon(
                        if (r.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = stringResource(if (r.isFavorite) R.string.remove_from_favorite_action else R.string.mark_as_favorite_action),
                    )
                }
                IconButton(onClick = { vm.shareText()?.let { context.startActivity(Intent.createChooser(it, null)) } }) {
                    Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.share_action))
                }
                IconButton(onClick = edit) { Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit_action)) }
                FilledIconButton(onClick = cook, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(width = 64.dp, height = 48.dp)) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.cook_action))
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more)) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(Corner.lg)) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.share_as_file_action)) },
                            leadingIcon = { Icon(Icons.Outlined.Description, null) },
                            onClick = {
                                menu = false
                                scope.launch {
                                    val intent = try { vm.shareFile() } catch (e: Exception) { null }
                                    if (intent != null) context.startActivity(Intent.createChooser(intent, null))
                                    else Toast.makeText(context, R.string.recipe_could_not_be_exported_message, Toast.LENGTH_SHORT).show()
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.create_pdf)) },
                            leadingIcon = { Icon(Icons.Filled.PictureAsPdf, null) },
                            onClick = { menu = false; pdf.launch(BackupFormat.slug(r.title) + ".pdf") },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.duplicate_action)) },
                            leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                            onClick = { menu = false; duplicate() },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete_action), color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menu = false; confirmDelete = true },
                        )
                    }
                }
            }
        }
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        icon = { Icon(Icons.Filled.Delete, null) },
        title = { Text(stringResource(R.string.delete_recipe_question)) },
        text = { Text(r.title) },
        confirmButton = {
            TextButton(onClick = {
                confirmDelete = false
                vm.delete { Toast.makeText(context, R.string.recipe_deleted_message, Toast.LENGTH_SHORT).show(); back() }
            }) { Text(stringResource(R.string.delete_action), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Header(r: Recipe, hashtag: (String) -> Unit) {
    val context = LocalContext.current
    Column(Modifier.padding(horizontal = 20.dp).padding(top = 20.dp)) {
        Text(r.title, style = MaterialTheme.typography.headlineMediumEmphasized)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            if (r.servings.isNotBlank()) AssistChip(onClick = {}, label = { Text(r.servings) }, leadingIcon = { Icon(Icons.Outlined.People, null, Modifier.size(18.dp)) })
            if (r.preparationTime.isNotBlank()) AssistChip(onClick = {}, label = { Text(r.preparationTime) }, leadingIcon = { Icon(Icons.Outlined.Schedule, null, Modifier.size(18.dp)) })
            if (r.source.isNotBlank()) {
                val isUrl = r.source.startsWith("http")
                AssistChip(
                    onClick = { if (isUrl) context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(r.source))) },
                    label = { Text(if (isUrl) android.net.Uri.parse(r.source).host ?: r.source else r.source, maxLines = 1) },
                    leadingIcon = { Icon(Icons.Outlined.Link, null, Modifier.size(18.dp)) },
                    modifier = Modifier.widthIn(max = 280.dp),
                )
            }
            r.categories.forEach { c -> AssistChip(onClick = { hashtag(c.name) }, label = { Text(c.name) }) }
        }
        if (r.description.isNotBlank()) {
            Text(linkified(r.description, hashtag), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp))
        }
    }
}

private fun LazyListScope.ingredients(r: Recipe, vm: RecipeDetailsViewModel, scale: Float, setScale: (Float) -> Unit) {
    val sections = RecipeSections.ingredientSections(r.ingredients)
    if (sections.isEmpty()) return
    item {
        Row(Modifier.padding(horizontal = 20.dp).padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(stringResource(R.string.ingredients), Modifier.weight(1f))
            val base = vm.baseServings(r)
            if (base != null) {
                val servings = (base.quantity * scale).let { if (it % 1f == 0f) it.toInt().toString() else "%.1f".format(it) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 12.dp)) {
                    FilledTonalIconButton(
                        onClick = { val n = (base.quantity * scale).toInt() - 1; if (n >= 1) setScale(n.toFloat() / base.quantity) },
                        shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(36.dp),
                    ) { Icon(Icons.Filled.Remove, stringResource(R.string.fewer_servings)) }
                    Text(servings, style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.widthIn(min = 28.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    FilledTonalIconButton(
                        onClick = { val n = (base.quantity * scale).toInt() + 1; setScale(n.toFloat() / base.quantity) },
                        shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(36.dp),
                    ) { Icon(Icons.Filled.Add, stringResource(R.string.more_servings)) }
                }
            }
        }
    }
    sections.forEach { section ->
        section.title?.let { title -> item { SubHeader(title) } }
        val count = section.items.size
        section.items.forEachIndexed { i, ingredient ->
            item {
                SegBlock(i, count, Modifier.padding(horizontal = 16.dp)) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                        val quantity = if (scale != 1f && ingredient.quantity.isNotEmpty()) vm.scaler.from(ingredient.quantity, scale) else ingredient.quantity
                        Text(
                            buildAnnotatedString {
                                if (quantity.isNotBlank()) {
                                    pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold)); append(quantity.trim()); pop(); append(" ")
                                }
                                append(ingredient.text.trim())
                            },
                            style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f),
                        )
                        if (vm.isSeasonal(ingredient.text)) {
                            Icon(Icons.Filled.Eco, stringResource(R.string.seasonal_accessibility), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.directions(r: Recipe) {
    val sections = RecipeSections.directionSections(r.directions)
    if (sections.isEmpty()) return
    item { SectionTitle(stringResource(R.string.directions), Modifier.padding(horizontal = 20.dp).padding(top = 12.dp)) }
    sections.forEach { section ->
        section.title?.let { title -> item { SubHeader(title) } }
        val count = section.items.size
        section.items.forEachIndexed { i, step ->
            item {
                SegBlock(i, count, Modifier.padding(horizontal = 16.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                        ShapeBadge(step.position.toString(), stepShapes[(step.position - 1) % stepShapes.size])
                        Spacer(Modifier.size(12.dp))
                        Text(step.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 6.dp))
                    }
                }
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
