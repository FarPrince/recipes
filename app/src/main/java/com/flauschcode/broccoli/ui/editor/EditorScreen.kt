package com.flauschcode.broccoli.ui.editor

import android.app.Activity
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.flauschcode.broccoli.R
import com.flauschcode.broccoli.ui.EditorRoute
import com.flauschcode.broccoli.ui.components.SectionTitle
import com.flauschcode.broccoli.ui.graph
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
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()

    vm.message?.let { msg -> LaunchedEffect(msg) { Toast.makeText(context, msg, Toast.LENGTH_LONG).show(); vm.message = null } }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val name = pendingCamera
        if (ok && name != null) vm.photoTaken(name)
        pendingCamera = null
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? -> uri?.let(vm::photoPicked) }

    fun tryClose() { if (vm.dirty) discard = true else close() }
    BackHandler { tryClose() }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (route.id != 0L) R.string.edit_recipe else R.string.new_recipe)) },
                navigationIcon = { IconButton(onClick = ::tryClose) { Icon(Icons.Filled.Close, stringResource(R.string.close)) } },
                actions = {
                    Button(
                        enabled = !vm.loading,
                        shapes = ButtonDefaults.shapes(),
                        onClick = {
                            if (vm.title.isBlank()) { Toast.makeText(context, R.string.title_should_not_be_empty_message, Toast.LENGTH_SHORT).show(); return@Button }
                            vm.save { id, wasNew ->
                                Toast.makeText(context, R.string.recipe_saved_message, Toast.LENGTH_SHORT).show()
                                if (wasNew && id % 5 == 0L) (context as? Activity)?.let { context.graph.ratingService().showRatingDialog(it) }
                                saved(id)
                            }
                        },
                        modifier = Modifier.padding(end = 8.dp),
                    ) { Text(stringResource(R.string.save_action)) }
                },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 16.dp).padding(bottom = 48.dp),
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
                        Icon(
                            Icons.Outlined.AddAPhoto, contentDescription = stringResource(R.string.change_photo),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp).size(28.dp),
                        )
                    }
                    DropdownMenu(expanded = photoMenu, onDismissRequest = { photoMenu = false }, shape = RoundedCornerShape(Corner.lg)) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.take_photo)) }, leadingIcon = { Icon(Icons.Filled.CameraAlt, null) }, onClick = {
                            photoMenu = false
                            try {
                                val (uri, name) = vm.cameraTarget(); pendingCamera = name; camera.launch(uri)
                            } catch (e: Exception) { Toast.makeText(context, R.string.image_could_not_be_created_message, Toast.LENGTH_SHORT).show() }
                        })
                        DropdownMenuItem(text = { Text(stringResource(R.string.pick_photo)) }, leadingIcon = { Icon(Icons.Filled.PhotoLibrary, null) }, onClick = {
                            photoMenu = false; picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        })
                        if (vm.imageName.isNotEmpty()) DropdownMenuItem(text = { Text(stringResource(R.string.remove_photo)) }, leadingIcon = { Icon(Icons.Filled.Delete, null) }, onClick = {
                            photoMenu = false; vm.removePhoto()
                        })
                    }
                }

                Spacer(Modifier.size(16.dp))
                Field(vm.title, { vm.title = it }, R.string.title, singleLine = true)
                Field(vm.description, { vm.description = it }, R.string.description)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(vm.servings, { vm.servings = it }, R.string.servings, Modifier.weight(1f), singleLine = true)
                    Field(vm.time, { vm.time = it }, R.string.preparation_time, Modifier.weight(1f), singleLine = true)
                }
                Field(vm.source, { vm.source = it }, R.string.source, singleLine = true)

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

            if (vm.loading) {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    LoadingIndicator(Modifier.size(96.dp))
                    if (route.importUrl != null) Text(stringResource(R.string.importing), Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }

    if (discard) AlertDialog(
        onDismissRequest = { discard = false },
        title = { Text(stringResource(R.string.discard_changes_question)) },
        confirmButton = { TextButton(onClick = { discard = false; close() }) { Text(stringResource(R.string.discard_action)) } },
        dismissButton = { TextButton(onClick = { discard = false }) { Text(stringResource(android.R.string.cancel)) } },
    )

    if (newCategory) CategoryNameDialog(
        title = stringResource(R.string.add_category), initial = "",
        onDismiss = { newCategory = false }, onConfirm = { vm.addCategory(it); newCategory = false },
    )
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, label: Int, modifier: Modifier = Modifier, singleLine: Boolean = false) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(stringResource(label)) }, singleLine = singleLine,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        shape = FieldShape, modifier = modifier.fillMaxWidth().padding(bottom = 8.dp),
    )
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
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), shape = FieldShape,
            )
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onConfirm(name.trim()) }) { Text(stringResource(R.string.save_action)) } },
        dismissButton = {
            Row { extra?.invoke(); TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } }
        },
    )
}
