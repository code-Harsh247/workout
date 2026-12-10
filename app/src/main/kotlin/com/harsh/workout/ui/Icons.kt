package com.harsh.workout.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private fun circle(x: Float, y: Float, r: Float) = "M${x - r} ${y}a$r $r 0 1 0 ${r * 2} 0a$r $r 0 1 0 ${-r * 2} 0Z"

/** The mockups' line icons, as SVG path data on a 24×24 grid. */
object Glyphs {
    const val BACK = "M15 18l-6-6 6-6"
    const val CHEVRON = "M9 6l6 6-6 6"
    const val UP = "M6 15l6-6 6 6"
    const val DOWN = "M6 9l6 6 6-6"
    const val PLUS = "M12 5v14M5 12h14"
    const val MINUS = "M5 12h14"
    const val CHECK = "M5 12.5l4.5 4.5L19 7.5"
    const val PLAY = "M7 5v14l12-7z"
    const val DUMBBELL = "M6 7v10M3 9.5v5M18 7v10M21 9.5v5M6 12h12"
    const val HOME = "M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z"
    const val BARS = "M5 20V11M12 20V4M19 20v-6"
    const val SWAP = "M17 1l4 4-4 4M3 11V9a4 4 0 0 1 4-4h14M7 23l-4-4 4-4M21 13v2a4 4 0 0 1-4 4H3"
    const val LIST = "M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01"
    const val PENCIL = "M12 20h9M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4Z"
    const val CHART = "M3 3v18h18M7 15l4-4 3 3 5-6"
    const val TRASH = "M3 6h18M8 6V4h8v2M19 6l-1 14H6L5 6"
    val CLOCK = circle(12f, 12f, 9f) + "M12 7v5l3 2"
    val SEARCH = circle(11f, 11f, 7f) + "M20 20l-4-4"
    val PERSON = circle(12f, 8f, 4f) + "M5 20a7 7 0 0 1 14 0"
    val MORE = circle(5f, 12f, 1.8f) + circle(12f, 12f, 1.8f) + circle(19f, 12f, 1.8f)
    val GRIP = circle(9f, 6f, 1.6f) + circle(15f, 6f, 1.6f) + circle(9f, 12f, 1.6f) +
        circle(15f, 12f, 1.6f) + circle(9f, 18f, 1.6f) + circle(15f, 18f, 1.6f)
}

@Composable
fun Glyph(
    path: String,
    size: Dp = 20.dp,
    color: Color = Palette.text,
    stroke: Float = 2f,
    filled: Boolean = false,
    description: String? = null,
    modifier: Modifier = Modifier,
) {
    val parsed = remember(path) { PathParser().parsePathString(path).toPath() }
    val labelled = if (description == null) modifier else modifier.semantics { contentDescription = description }
    Canvas(labelled.size(size)) {
        scale(this.size.width / 24f, pivot = Offset.Zero) {
            drawPath(
                parsed,
                color,
                style = if (filled) Fill else Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}
