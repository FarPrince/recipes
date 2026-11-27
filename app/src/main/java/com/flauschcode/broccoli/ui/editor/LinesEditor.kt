package com.flauschcode.broccoli.ui.editor

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import com.flauschcode.broccoli.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import kotlinx.coroutines.launch
import androidx.compose.ui.zIndex
import com.flauschcode.broccoli.ui.components.LocalMessages
import com.flauschcode.broccoli.ui.theme.FieldShape
import com.flauschcode.broccoli.ui.theme.SegGap
import com.flauschcode.broccoli.ui.theme.segShape

/**
 * Ingredients or directions as rows that can be dragged into order (long-press the handle), with section headers
 * between them. Pasting several lines into a row splits them into rows. [raw] edits the stored text directly.
 */
@Composable
fun LinesEditor(
    lines: SnapshotStateList<EditLine>, raw: Boolean, itemLabel: String, addItem: String, numbered: Boolean,
    modifier: Modifier = Modifier,
) {
    if (raw) {
        var text by remember(lines) { mutableStateOf(serializeLines(lines)) }
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; val parsed = parseLines(it); lines.clear(); lines.addAll(parsed) },
            label = { Text(itemLabel) },
            supportingText = { Text(stringResource(R.string.raw_sections_hint)) },
            minLines = 6, shape = FieldShape, modifier = modifier.fillMaxWidth(),
        )
        return
    }

    val heights = remember { mutableStateMapOf<Long, Int>() }
    var dragging by remember { mutableStateOf<Long?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    var focusId by remember { mutableStateOf<Long?>(null) }
    // Rows the user just added (or brought back) grow in; rows loaded with the recipe are simply there.
    val growing = remember { mutableStateSetOf<Long>() }
    fun added(vararg ids: Long) { growing.addAll(ids.toList()) }
    val haptics = LocalHapticFeedback.current
    val messages = LocalMessages.current
    val removedLine = stringResource(R.string.line_removed)
    val removedSection = stringResource(R.string.section_removed)
    val undoLabel = stringResource(R.string.undo)
    // Removing a line is instant; the snackbar puts it back where it was.
    fun remove(line: EditLine) {
        val at = lines.indexOfFirst { it.id == line.id }
        if (at < 0) return
        lines.removeAt(at)
        messages.undoable(if (line.header) removedSection else removedLine, undoLabel, undo = {
            if (lines.none { it.id == line.id }) { added(line.id); lines.add(at.coerceAtMost(lines.size), line) }
        })
    }

    Column(modifier) {
        var number = 0
        lines.forEachIndexed { index, line ->
            if (!line.header) number++
            val rowNumber = number
            key(line.id) {
            val isDragged = dragging == line.id
            val appear = remember { MutableTransitionState(line.id !in growing).apply { targetState = true } }
            if (appear.isIdle && appear.currentState) growing.remove(line.id)
            AnimatedVisibility(
                appear,
                // The dragged row draws above its neighbours, and they slide aside as it passes. Both sit on this
                // wrapper: its place in the column is what changes when rows swap.
                modifier = Modifier.zIndex(if (isDragged) 1f else 0f).slideToPlace(enabled = dragging != null && !isDragged),
                enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
            ) {
            val elevation by animateDpAsState(if (isDragged) 8.dp else 0.dp, label = "lift")
            val focus = remember(line.id) { FocusRequester() }
            LaunchedEffect(focusId) { if (focusId == line.id) { focus.requestFocus(); focusId = null } }

            Surface(
                color = if (line.header) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                shape = segShape(index, lines.size),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = SegGap)
                    .onSizeChanged { heights[line.id] = it.height }
                    .graphicsLayer { translationY = if (isDragged) offset else 0f; scaleX = if (isDragged) 1.02f else 1f; scaleY = scaleX }
                    .shadow(elevation, segShape(index, lines.size)),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.DragIndicator, contentDescription = stringResource(R.string.reorder),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .size(24.dp)
                            .pointerInput(line.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { dragging = line.id; offset = 0f; haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                                    onDragEnd = { dragging = null; offset = 0f },
                                    onDragCancel = { dragging = null; offset = 0f },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        offset += amount.y
                                        val i = lines.indexOfFirst { it.id == line.id }
                                        if (offset > 0 && i < lines.lastIndex) {
                                            val next = (heights[lines[i + 1].id] ?: 0) + SegGap.toPx()
                                            if (offset > next / 2) { lines.add(i + 1, lines.removeAt(i)); offset -= next; haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) }
                                        } else if (offset < 0 && i > 0) {
                                            val prev = (heights[lines[i - 1].id] ?: 0) + SegGap.toPx()
                                            if (-offset > prev / 2) { lines.add(i - 1, lines.removeAt(i)); offset += prev; haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) }
                                        }
                                    },
                                )
                            },
                    )
                    if (numbered && !line.header) {
                        Text("$rowNumber.", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 8.dp).width(24.dp))
                    } else if (line.header) {
                        Icon(Icons.Filled.Title, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(start = 8.dp).size(20.dp))
                    }
                    TextField(
                        value = line.text,
                        onValueChange = { value ->
                            val i = lines.indexOfFirst { it.id == line.id }
                            if (i < 0) return@TextField
                            if (value.contains('\n')) {
                                val parts = value.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
                                if (parts.isEmpty()) return@TextField
                                lines[i] = line.copy(text = parts.first())
                                val extra = parts.drop(1).map { p -> parseLines(p).firstOrNull() ?: editLine(p) }
                                added(*extra.map { it.id }.toLongArray())
                                lines.addAll(i + 1, extra)
                                if (extra.isNotEmpty()) focusId = extra.last().id
                            } else {
                                lines[i] = line.copy(text = value)
                            }
                        },
                        placeholder = { Text(if (line.header) stringResource(R.string.section_name) else itemLabel) },
                        textStyle = if (line.header) MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold) else MaterialTheme.typography.bodyLarge,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = if (numbered) ImeAction.Default else ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = {
                            val i = lines.indexOfFirst { it.id == line.id }
                            val new = editLine()
                            added(new.id)
                            lines.add(i + 1, new)
                            focusId = new.id
                        }),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                        ),
                        modifier = Modifier.weight(1f).focusRequester(focus),
                    )
                    IconButton(shapes = IconButtonDefaults.shapes(), onClick = { remove(line) }) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.remove_line), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            OutlinedButton(onClick = { val l = editLine(); added(l.id); lines.add(l); focusId = l.id }, shapes = ButtonDefaults.shapes()) {
                Icon(Icons.Filled.Add, null, Modifier.size(18.dp)); Text(addItem, Modifier.padding(start = 6.dp))
            }
            OutlinedButton(onClick = { val l = editLine(header = true); added(l.id); lines.add(l); focusId = l.id }, shapes = ButtonDefaults.shapes()) {
                Icon(Icons.Filled.Title, null, Modifier.size(18.dp)); Text(stringResource(R.string.add_section), Modifier.padding(start = 6.dp))
            }
        }
    }
}

/** Animates a row from where it was to where it is now, as LazyColumn's animateItem does for lists. */
@Composable
private fun Modifier.slideToPlace(enabled: Boolean): Modifier {
    val scope = rememberCoroutineScope()
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val shift = remember { Animatable(0f) }
    var last by remember { mutableStateOf<Float?>(null) }
    return onPlaced { coords ->
        val y = coords.positionInParent().y
        val before = last
        last = y
        if (before != null && before != y && enabled) scope.launch {
            shift.snapTo(shift.value + before - y)
            shift.animateTo(0f, spec)
        } else if (!enabled && shift.value != 0f) scope.launch { shift.snapTo(0f) }
    }.graphicsLayer { translationY = shift.value }
}
