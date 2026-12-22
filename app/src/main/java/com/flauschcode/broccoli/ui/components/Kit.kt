package com.flauschcode.broccoli.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.toShape
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import com.flauschcode.broccoli.R
import com.flauschcode.broccoli.ui.theme.SegGap
import com.flauschcode.broccoli.ui.theme.segShape

/** The search field: a filled pill with no underline. */
@Composable
fun SearchPill(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, container: Color = MaterialTheme.colorScheme.surfaceContainerHigh) {
    TextField(
        value = value, onValueChange = onValueChange, singleLine = true,
        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = if (value.isNotEmpty()) ({
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { onValueChange("") }) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.clear))
            }
        }) else null,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = container, unfocusedContainerColor = container,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = modifier,
    )
}

/** One row of a segmented list: row [index] of [count], large outer corners, small inner ones, 2dp apart. */
@Composable
fun SegItem(
    index: Int, count: Int, headline: String, modifier: Modifier = Modifier, supporting: String? = null,
    leading: (@Composable () -> Unit)? = null, trailing: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null,
    container: Color = MaterialTheme.colorScheme.surfaceContainer,
) {
    ListItem(
        headlineContent = { Text(headline) },
        supportingContent = supporting?.let { { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
        leadingContent = leading, trailingContent = trailing,
        colors = ListItemDefaults.colors(containerColor = container),
        // [modifier] goes inside the gap, so it sees the row itself (the Backup row is measured as a return origin).
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = SegGap)
            .then(modifier)
            .clip(segShape(index, count))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    )
}

/** A segmented block of arbitrary rows. */
@Composable
fun SegBlock(index: Int, count: Int, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.surfaceContainer, content: @Composable () -> Unit) {
    Surface(color = color, shape = segShape(index, count), modifier = modifier.fillMaxWidth().padding(bottom = SegGap)) { content() }
}

/** A list section title in the primary colour. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, style = MaterialTheme.typography.titleSmallEmphasized, color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 4.dp, top = 20.dp, bottom = 8.dp).semantics { heading() },
    )
}

/** What a list shows when it is empty: an expressive shape that springs in, a title, a line and an optional action. */
@Composable
fun EmptyState(
    icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier,
    shape: RoundedPolygon = MaterialShapes.Cookie9Sided, action: (@Composable () -> Unit)? = null,
) {
    val grow = remember { Animatable(0.6f) }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) { grow.animateTo(1f, spec) }
    Column(
        modifier.fillMaxWidth().padding(top = 40.dp, bottom = 24.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(112.dp)
                .graphicsLayer { scaleX = grow.value; scaleY = grow.value; rotationZ = (1f - grow.value) * -60f }
                .clip(shape.toShape())
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(48.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(title, style = MaterialTheme.typography.headlineSmallEmphasized, textAlign = TextAlign.Center)
        Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (action != null) action()
    }
}

/** A small number in an expressive shape, for step numbers. */
@Composable
fun ShapeBadge(text: String, shape: RoundedPolygon, modifier: Modifier = Modifier, container: Color = MaterialTheme.colorScheme.primaryContainer, content: Color = MaterialTheme.colorScheme.onPrimaryContainer) {
    Box(modifier.size(36.dp).clip(shape.toShape()).background(container), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.labelLargeEmphasized, color = content)
    }
}

@Composable
fun InfoRow(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The colour of the flat bars at the top and bottom, and of the backdrop around the page's rounded panel. */
val barColor: Color
    @Composable get() {
        // Darker than the page in both themes: the darkest surface in dark, the dim surface in light.
        val c = MaterialTheme.colorScheme
        return if (c.surface.luminance() < 0.5f) c.surfaceContainerLowest else c.surfaceDim
    }

/** One button of the bar's group: a filled tile, as in the mock-up. [shape] says whether it is an end or a middle one. */
typealias BarAction = @Composable (shape: androidx.compose.ui.graphics.Shape, width: androidx.compose.ui.unit.Dp) -> Unit

/** [base] with all four corners moved toward the same moderate radius as [morph] goes from 0 to 1. */
private class SquareUp(val base: CornerBasedShape, val morph: () -> Float) : Shape {
    override fun createOutline(
        size: Size, layoutDirection: LayoutDirection, density: Density,
    ): Outline {
        val open = with(density) { 12.dp.toPx() }
        val limit = size.minDimension / 2
        val k = morph()
        fun r(c: CornerSize) = lerp(c.toPx(size, density), open, k).coerceIn(0f, limit)
        return Outline.Rounded(
            RoundRect(
                0f, 0f, size.width, size.height,
                topLeftCornerRadius = CornerRadius(r(base.topStart)),
                topRightCornerRadius = CornerRadius(r(base.topEnd)),
                bottomRightCornerRadius = CornerRadius(r(base.bottomEnd)),
                bottomLeftCornerRadius = CornerRadius(r(base.bottomStart)),
            ),
        )
    }
}

/**
 * A filled tile for a bar button. While it is pressed, and while [active] (the menu it opens is out), all four of its
 * corners spring to the same radius, and when active its fill turns lighter; both spring back after.
 */
@Composable
fun BarTile(
    onClick: () -> Unit, shape: Shape, width: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier, active: Boolean = false, content: @Composable () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val morph = androidx.compose.animation.core.animateFloatAsState(if (pressed || active) 1f else 0f, motion.fastSpatialSpec(), label = "tileMorph")
    val fill by androidx.compose.animation.animateColorAsState(
        if (active) lerp(c.surfaceContainerHigh, c.onSurface, 0.2f) else c.surfaceContainerHigh,
        motion.fastEffectsSpec(), label = "tileFill",
    )
    val morphed = remember(shape) {
        if (shape is CornerBasedShape) SquareUp(shape) { morph.value } else shape
    }
    Surface(
        onClick = onClick, interactionSource = interaction, shape = morphed, color = fill,
        contentColor = c.onSurface, modifier = modifier.size(width = width, height = 44.dp),
    ) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() } }
}

/** The page's buttons as the mock-up draws them: separate tiles 3 dp apart, round at the ends of the group, square-ish inside. */
@Composable
private fun BarActions(actions: List<BarAction>) {
    val end = 22.dp
    val inner = 6.dp
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        actions.forEachIndexed { i, action ->
            val shape = when {
                actions.size == 1 -> CircleShape
                i == 0 -> androidx.compose.foundation.shape.RoundedCornerShape(end, inner, inner, end)
                i == actions.lastIndex -> androidx.compose.foundation.shape.RoundedCornerShape(inner, end, end, inner)
                else -> androidx.compose.foundation.shape.RoundedCornerShape(inner)
            }
            action(shape, if (actions.size == 1) 44.dp else 48.dp)
        }
    }
}

/**
 * The flat bar at the top of a page: the title on the left and all of the page's buttons grouped on the right.
 * [leading] is a back or close button, when the page has one.
 */
@Composable
fun PageBar(
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    actions: List<BarAction> = emptyList(),
    title: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Row(
        modifier.fillMaxWidth().background(barColor).statusBarsPadding()
            .height(64.dp).padding(start = if (leading == null) 20.dp else 14.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { leading(); Spacer(Modifier.size(12.dp)) }
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, content = title)
        if (actions.isNotEmpty()) BarActions(actions)
    }
}

@Composable
fun BarBack(onClick: () -> Unit) {
    BarChip(onClick) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
}

/** The round button at the leading side of a bar (back, or close), as in PCRM: a circle on the raised surface colour. */
@Composable
fun BarChip(onClick: () -> Unit, content: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(shape = CircleShape, color = c.surfaceContainerHigh, contentColor = c.onSurface) {
        IconButton(onClick = onClick, shapes = IconButtonDefaults.shapes()) { content() }
    }
}

/** How a page title looks in the bar, the same in every app. */
val BarTitleStyle: androidx.compose.ui.text.TextStyle
    @Composable get() = MaterialTheme.typography.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)

/** A page title in the bar. */
@Composable
fun BarTitle(text: String) {
    Text(text, style = BarTitleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/**
 * The bar at the top of every top-level page: a flat bar with the page's title on the left and all of its
 * buttons grouped on the right, the settings button last and always in the same place.
 */
@Composable
fun TopLevelBar(
    onSettings: () -> Unit, modifier: Modifier = Modifier,
    actions: List<BarAction> = emptyList(),
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val settings: BarAction = { shape, width ->
        BarTile(onSettings, shape, width) {
            Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.settings))
        }
    }
    PageBar(modifier, title = content, actions = actions + settings)
}

/**
 * A segmented row with its choices as a connected button group underneath, so picking one is a single tap
 * instead of opening a dialog.
 */
@Composable
fun SegChoice(
    index: Int, count: Int, headline: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit,
    leading: (@Composable () -> Unit)? = null,
) {
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    SegBlock(index, count) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 40.dp)) {
                if (leading != null) {
                    Box(Modifier.padding(end = 16.dp)) {
                        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) { leading() }
                    }
                }
                Text(headline, style = MaterialTheme.typography.bodyLarge)
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(androidx.compose.material3.ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                options.forEachIndexed { i, label ->
                    androidx.compose.material3.ToggleButton(
                        checked = i == selected,
                        onCheckedChange = { if (i != selected) { haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentTick); onSelect(i) } },
                        shapes = when (i) {
                            0 -> androidx.compose.material3.ButtonGroupDefaults.connectedLeadingButtonShapes()
                            options.lastIndex -> androidx.compose.material3.ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> androidx.compose.material3.ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        // Unchosen buttons get a tonal fill, so they still read as buttons on the row's own surface.
                        colors = androidx.compose.material3.ToggleButtonDefaults.colors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        modifier = Modifier.weight(1f).semantics { role = androidx.compose.ui.semantics.Role.RadioButton },
                    ) { Text(label, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                }
            }
        }
    }
}
