package com.flauschcode.broccoli.ui.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Surface
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import com.flauschcode.broccoli.ui.components.DismissButton
import com.flauschcode.broccoli.ui.components.ConfirmButton
import com.flauschcode.broccoli.ui.components.KitMenuItem
import com.flauschcode.broccoli.ui.components.KitMenu
import com.flauschcode.broccoli.ui.components.LocalMessages
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.flauschcode.broccoli.R
import com.flauschcode.broccoli.ui.components.LoadingCover
import com.flauschcode.broccoli.ui.components.BottomBarPage
import com.flauschcode.broccoli.ui.components.bottomBarOf
import com.flauschcode.broccoli.ui.components.PageBar
import com.flauschcode.broccoli.ui.components.BarTitle
import com.flauschcode.broccoli.ui.components.PageFrame
import com.flauschcode.broccoli.ui.components.barColor
import com.flauschcode.broccoli.ui.EditorRoute
import com.flauschcode.broccoli.ui.components.SectionTitle
import com.flauschcode.broccoli.ui.graphViewModel
import com.flauschcode.broccoli.ui.recipes.RecipeImage
import com.flauschcode.broccoli.ui.theme.Corner
import com.flauschcode.broccoli.ui.theme.FieldShape

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(route: EditorRoute, close: () -> Unit, saved: (Long) -> Unit) {
    val vm = graphViewModel(key = "editor-$route") { EditorViewModel(it, route) }
    val context = LocalContext.current
    val categories by vm.allCategories.collectAsState()
    var raw by rememberSaveable { mutableStateOf(false) }
    var discard by remember { mutableStateOf(false) }
    var photoMenu by remember { mutableStateOf(false) }
    var newCategory by remember { mutableStateOf(false) }
    var pendingCamera by rememberSaveable { mutableStateOf<String?>(null) }
    // Opening a saved recipe loads in a blink: the cover only comes if it takes longer, so the page itself can animate in.
    var coverShown by remember { mutableStateOf(false) }
    LaunchedEffect(vm.loading) {
        if (vm.loading) { kotlinx.coroutines.delay(300); coverShown = vm.loading } else coverShown = false
    }

    val messages = LocalMessages.current
    var titleError by rememberSaveable { mutableStateOf(false) }
    vm.message?.let { msg -> LaunchedEffect(msg) { messages.show(context.getString(msg)); vm.message = null } }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val name = pendingCamera
        if (ok && name != null) vm.photoTaken(name)
        pendingCamera = null
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? -> uri?.let(vm::photoPicked) }

    fun tryClose() { if (vm.dirty) discard = true else close() }
    // Only catch back when there are changes to lose, so a clean editor keeps the predictive back animation.
    BackHandler(enabled = vm.dirty) { tryClose() }

    PageFrame(
        top = {
            PageBar(
                leading = { com.flauschcode.broccoli.ui.components.BarChip(::tryClose) { Icon(Icons.Filled.Close, stringResource(R.string.close)) } },
                title = { BarTitle(stringResource(if (route.id != 0L) R.string.edit_recipe else R.string.new_recipe)) },
            )
        },
        bottom = {
            // Save stays in reach, pinned just above the keyboard.
            Surface(color = barColor) {
                Row(Modifier.fillMaxWidth().bottomBarOf(BottomBarPage.EDITOR).padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Button(
                        enabled = !vm.loading,
                        shapes = ButtonDefaults.shapes(),
                        onClick = {
                            if (vm.title.isBlank()) { titleError = true; return@Button }
                            vm.save { id, _ ->
                                messages.show(context.getString(R.string.recipe_saved_message))
                                saved(id)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    ) { Text(stringResource(R.string.save_action)) }
                }
            }
        },
    ) {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 16.dp, bottom = 24.dp),
            ) {
                Box(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 640.dp)) {
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(Corner.xl)).clickable { photoMenu = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (vm.imageName.isNotEmpty()) RecipeImage(vm.imageName, vm.images, Modifier.fillMaxSize())
                        else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            RecipeImage("", vm.images, Modifier.fillMaxSize())
                        }
                        // On a tonal disc, so it shows on dark photos as well as on the empty slot.
                        // While its menu is out the disc squares up and its fill turns lighter.
                        val discCorner by androidx.compose.animation.core.animateDpAsState(
                            if (photoMenu) 14.dp else 24.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "discShape",
                        )
                        val discFill by androidx.compose.animation.animateColorAsState(
                            MaterialTheme.colorScheme.surfaceContainerHigh.let { if (photoMenu) androidx.compose.ui.graphics.lerp(it, MaterialTheme.colorScheme.onSurface, 0.2f) else it }.copy(alpha = 0.85f),
                            MaterialTheme.motionScheme.fastEffectsSpec(), label = "discFill",
                        )
                        Surface(
                            shape = RoundedCornerShape(discCorner.coerceAtLeast(0.dp)), color = discFill,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp).size(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.AddAPhoto, contentDescription = stringResource(R.string.change_photo), Modifier.size(24.dp))
                            }
                        }
                    KitMenu(expanded = photoMenu, onDismiss = { photoMenu = false }) {
                        KitMenuItem(stringResource(R.string.take_photo), icon = Icons.Filled.CameraAlt, onClick = {
                            photoMenu = false
                            try {
                                val (uri, name) = vm.cameraTarget(); pendingCamera = name; camera.launch(uri)
                            } catch (e: Exception) { messages.show(context.getString(R.string.image_could_not_be_created_message)) }
                        })
                        KitMenuItem(stringResource(R.string.pick_photo), icon = Icons.Filled.PhotoLibrary, onClick = {
                            photoMenu = false; picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        })
                        if (vm.imageName.isNotEmpty()) KitMenuItem(stringResource(R.string.remove_photo), icon = Icons.Filled.Delete, destructive = true, onClick = {
                            photoMenu = false; vm.removePhoto()
                        })
                    }
                    }
                }

                Spacer(Modifier.size(16.dp))
                OutlinedTextField(
                    value = vm.title, onValueChange = { vm.title = it; if (it.isNotBlank()) titleError = false },
                    label = { Text(stringResource(R.string.title)) }, singleLine = true, isError = titleError,
                    supportingText = if (titleError) ({ Text(stringResource(R.string.title_should_not_be_empty_message)) }) else null,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                    shape = FieldShape, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                )
                Field(vm.description, { vm.description = it }, R.string.description)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(vm.servings, { vm.servings = it }, R.string.servings, Modifier.weight(1f), singleLine = true, keyboardType = KeyboardType.Number)
                    Field(vm.time, { vm.time = clockInput(it) }, R.string.preparation_time, Modifier.weight(1f), singleLine = true, keyboardType = KeyboardType.Number, placeholder = "h:mm", cursorAtEnd = true)
                }
                Field(vm.source, { vm.source = it }, R.string.source, singleLine = true, imeAction = ImeAction.Done)

                SectionTitle(stringResource(R.string.categories))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.forEach { c ->
                        FilterChip(selected = vm.categories.any { it.categoryId == c.categoryId }, onClick = { vm.toggleCategory(c) }, label = { Text(c.name) })
                    }
                    FilterChip(selected = false, onClick = { newCategory = true }, label = { Text(stringResource(R.string.add_category)) }, leadingIcon = { Icon(Icons.Filled.Add, null, Modifier.size(18.dp)) })
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle(stringResource(R.string.ingredients), Modifier.weight(1f))
                    SingleChoiceSegmentedButtonRow(Modifier.padding(top = 12.dp)) {
                        SegmentedButton(selected = !raw, onClick = { raw = false }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text(stringResource(R.string.rows)) }
                        SegmentedButton(selected = raw, onClick = { raw = true }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text(stringResource(R.string.text)) }
                    }
                }
                LinesEditor(vm.ingredients, raw, stringResource(R.string.ingredient), stringResource(R.string.add_ingredient), numbered = false)

                SectionTitle(stringResource(R.string.directions))
                LinesEditor(vm.directions, raw, stringResource(R.string.step), stringResource(R.string.add_step), numbered = true)

                SectionTitle(stringResource(R.string.more))
                Field(vm.nutrition, { vm.nutrition = it }, R.string.nutritional_values)
                Field(vm.notes, { vm.notes = it }, R.string.notes)
            }

            // While importing, a solid page covers the empty form and takes every tap.
            // Touches are blocked from the start; only the spinner waits, so a quick load lets the page animate in.
            if (vm.loading) Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } })
            LoadingCover(coverShown, if (route.importUrl != null) stringResource(R.string.importing) else null)
        }
    }

    if (discard) AlertDialog(
        onDismissRequest = { discard = false },
        title = { Text(stringResource(R.string.discard_changes_question)) },
        confirmButton = { ConfirmButton(stringResource(R.string.discard_action), onClick = { discard = false; close() }, destructive = true) },
        dismissButton = { DismissButton({ discard = false }) },
    )

    if (newCategory) CategoryNameDialog(
        title = stringResource(R.string.add_category), initial = "",
        onDismiss = { newCategory = false }, onConfirm = { vm.addCategory(it); newCategory = false },
    )
}

/** Typed digits become h:mm (135 -> 1:35). Free text ("1h 15m", "overnight") is left alone. */
private fun clockInput(input: String): String {
    if (input.any { !it.isDigit() && it != ':' }) return input
    var d = input.filter { it.isDigit() }
    while (d.length > 3 && d[0] == '0') d = d.drop(1) // "0:45" plus a digit is 4:50, not 04:50.
    d = d.take(5) // Imports can run to 100+ hours (120:00).
    return if (d.length <= 2) d else d.dropLast(2) + ":" + d.takeLast(2)
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, label: Int, modifier: Modifier = Modifier, singleLine: Boolean = false, imeAction: ImeAction = ImeAction.Next, keyboardType: KeyboardType = KeyboardType.Text, placeholder: String? = null, cursorAtEnd: Boolean = false) {
    // Single-line fields move on with Next (the last one says Done); multi-line ones keep Enter for new lines.
    val labelText: @Composable () -> Unit = { Text(stringResource(label)) }
    val hint: (@Composable () -> Unit)? = placeholder?.let { { Text(it) } }
    val options = KeyboardOptions(keyboardType = keyboardType, capitalization = KeyboardCapitalization.Sentences, imeAction = if (singleLine) imeAction else ImeAction.Default)
    val fieldModifier = modifier.fillMaxWidth().padding(bottom = 8.dp)
    if (cursorAtEnd) {
        // Reformatting (1:12 after typing 112) leaves a plain String field's cursor where it was, so the next digit lands mid-text. Keep it at the end.
        OutlinedTextField(
            value = TextFieldValue(value, TextRange(value.length)), onValueChange = { onChange(it.text) }, label = labelText, singleLine = singleLine,
            placeholder = hint, keyboardOptions = options, shape = FieldShape, modifier = fieldModifier,
        )
    } else {
        OutlinedTextField(
            value = value, onValueChange = onChange, label = labelText, singleLine = singleLine,
            placeholder = hint, keyboardOptions = options, shape = FieldShape, modifier = fieldModifier,
        )
    }
}

@Composable
fun CategoryNameDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit, extra: (@Composable () -> Unit)? = null) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name, onValueChange = { name = it }, singleLine = true, label = { Text(stringResource(R.string.category_name)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (name.isNotBlank()) onConfirm(name.trim()) }), shape = FieldShape,
            )
        },
        confirmButton = { ConfirmButton(stringResource(R.string.save_action), onClick = { onConfirm(name.trim()) }, enabled = name.isNotBlank()) },
        dismissButton = {
            Row { extra?.invoke(); DismissButton(onDismiss) }
        },
    )
}
