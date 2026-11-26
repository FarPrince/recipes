package com.flauschcode.broccoli.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** The M3 Expressive corner scale. */
object Corner {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val lgPlus = 20.dp
    val xl = 28.dp
    val xlPlus = 32.dp
    val xxl = 48.dp
}

val FieldShape = RoundedCornerShape(Corner.lg)
val CardShape = RoundedCornerShape(Corner.xl)

/** Space between the rows of a segmented list. */
val SegGap = 2.dp

/** Row [index] of [count] in a segmented list: large outer corners, small inner ones. */
fun segShape(index: Int, count: Int): Shape {
    val top = if (index == 0) Corner.lgPlus else Corner.xs
    val bottom = if (index == count - 1) Corner.lgPlus else Corner.xs
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

val BroccoliTypography = Typography()
