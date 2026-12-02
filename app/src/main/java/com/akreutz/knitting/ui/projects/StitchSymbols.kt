package com.akreutz.knitting.ui.projects

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.akreutz.knitting.R
import com.akreutz.knitting.ui.theme.Cream
import com.akreutz.knitting.ui.theme.Espresso

/** Colors a pattern cell can be painted with. Index 0 is none; the stored colors are indices. */
internal val PatternPalette = listOf(
    null,
    Color(0xFFB5493B),
    Color(0xFFE0A526),
    Color(0xFF6E8B5B),
)

/** Fills the cells that stand for no stitch, whatever their color. */
private val NoStitchColor = Color(0xFFB8AB9C)

/** Names of the stitches, indexed by the value stored in a cell. Index 0 is the default. */
internal val StitchLabels = listOf(
    R.string.stitch_knit,
    R.string.stitch_purl,
    R.string.stitch_cross_left,
    R.string.stitch_cross_right,
    R.string.stitch_yo,
    R.string.stitch_ssk,
    R.string.stitch_k2tog,
    R.string.stitch_none,
    R.string.stitch_m1l,
    R.string.stitch_m1r,
    R.string.stitch_k_tbl,
    R.string.stitch_p_tbl,
    R.string.stitch_special,
)

/**
 * The largest stitch and, not counting added ones, color a cell can hold. Past the stitches with a tool come the ends of
 * crosses, which the cross tools paint.
 */
internal val MaxStitch = CrossRightEnd
internal val MaxColor = PatternPalette.lastIndex

/** The color of a symbol on a cell painted with [background], or [default] on one without a color. */
internal fun symbolColor(background: Color?, default: Color): Color = when {
    background == null -> default
    background.luminance() > 0.18f -> Espresso
    else -> Cream
}

/**
 * Draws a cable cross in [direction] over the rectangle of its cells, like printed charts do: the strand in front as two
 * parallel lines from the bottom edge to the top edge, leaning the way of the cross, and of the strand behind it only the
 * ends, short lines from the two other corners. So where a cross starts and ends shows even next to another one. Only the
 * part between [clipLeft] and [clipRight] is drawn, so each cell of a wide cross can take its own color.
 */
internal fun DrawScope.drawCross(
    direction: Int,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    color: Color,
    cellPx: Float,
    clipLeft: Float = left,
    clipRight: Float = right,
) {
    val width = maxOf(1.25.dp.toPx(), cellPx * 0.07f)
    // Points in fractions of the rectangle, mirrored for a cross left, whose front strand leans the other way.
    fun at(x: Float, y: Float) = Offset(
        left + (if (direction == CrossLeft) 1f - x else x) * (right - left),
        top + y * (bottom - top),
    )
    fun line(from: Offset, to: Offset) = drawLine(color, from, to, width)
    clipRect(clipLeft, top, clipRight, bottom) {
        line(at(0f, 1f), at(2f / 3f, 0f))
        line(at(1f / 3f, 1f), at(1f, 0f))
        line(at(0f, 0f), at(CrossTickLength, CrossTickLength))
        line(at(1f, 1f), at(1f - CrossTickLength, 1f - CrossTickLength))
    }
}

/** How far the ends of the strand behind reach from their corners, in fractions of the cross. */
private const val CrossTickLength = 0.28f

/**
 * Draws [stitch] in the square cell at [topLeft]: blank knit, centered dot purl, a one-cell cross left or right, ring
 * yarn over, left-leaning v (\|) SSK, right-leaning v (|/) K2tog,
 * gray cell no stitch, \ and / on a baseline M1L and M1R, twisted loop knit through the back loop, the same over a bar
 * for purl, asterisk special (any stitch without a symbol of its own). The web page draws the same symbols.
 * The grid draws its crosses over all of their cells, so it doesn't call this for them.
 */
internal fun DrawScope.drawStitch(stitch: Int, topLeft: Offset, cellPx: Float, color: Color) {
    val inset = cellPx * 0.32f
    val left = topLeft.x + inset
    val right = topLeft.x + cellPx - inset
    val top = topLeft.y + inset
    val bottom = topLeft.y + cellPx - inset
    val center = Offset(topLeft.x + cellPx / 2f, topLeft.y + cellPx / 2f)
    val width = maxOf(1.25.dp.toPx(), cellPx * 0.07f)
    val stroke = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)
    // For symbols described in fractions of the cell.
    fun at(x: Float, y: Float) = Offset(topLeft.x + x * cellPx, topLeft.y + y * cellPx)
    fun line(from: Offset, to: Offset) = drawLine(color, from, to, width, cap = StrokeCap.Round)
    fun twistedLoop(top: Float, bottom: Float) {
        val low = top + (bottom - top) * 0.55f
        val path = Path()
        fun curveTo(a: Offset, b: Offset, end: Offset) = path.cubicTo(a.x, a.y, b.x, b.y, end.x, end.y)
        at(0.34f, bottom).let { path.moveTo(it.x, it.y) }
        curveTo(at(0.64f, low), at(0.7f, top), at(0.5f, top))
        curveTo(at(0.3f, top), at(0.36f, low), at(0.66f, bottom))
        drawPath(path, color, style = stroke)
    }
    when (stitch) {
        1 -> drawCircle(color, radius = maxOf(1.5.dp.toPx(), cellPx * 0.08f), center = center)
        CrossLeft, CrossLeftEnd, CrossRight, CrossRightEnd -> {
            val direction = if (stitch == CrossLeft || stitch == CrossLeftEnd) CrossLeft else CrossRight
            drawCross(direction, topLeft.x, topLeft.y, topLeft.x + cellPx, topLeft.y + cellPx, color, cellPx)
        }
        4 -> drawCircle(color, radius = cellPx * 0.2f, center = center, style = Stroke(width))
        5 -> {
            // The point is at the bottom right; the right arm is vertical.
            val point = Offset(right, bottom)
            drawLine(color, Offset(left, top), point, width, cap = StrokeCap.Round)
            drawLine(color, Offset(right, top), point, width, cap = StrokeCap.Round)
        }
        6 -> {
            // The point is at the bottom left; the left arm is vertical.
            val point = Offset(left, bottom)
            drawLine(color, Offset(left, top), point, width, cap = StrokeCap.Round)
            drawLine(color, Offset(right, top), point, width, cap = StrokeCap.Round)
        }
        7 -> drawRect(NoStitchColor, topLeft, Size(cellPx, cellPx))
        8 -> {
            line(at(0.36f, 0.28f), at(0.6f, 0.68f))
            line(at(0.32f, 0.7f), at(0.68f, 0.7f))
        }
        9 -> {
            line(at(0.64f, 0.28f), at(0.4f, 0.68f))
            line(at(0.32f, 0.7f), at(0.68f, 0.7f))
        }
        10 -> twistedLoop(top = 0.24f, bottom = 0.74f)
        11 -> {
            twistedLoop(top = 0.18f, bottom = 0.62f)
            line(at(0.34f, 0.78f), at(0.66f, 0.78f))
        }
        12 -> {
            line(at(0.5f, 0.25f), at(0.5f, 0.75f))
            line(at(0.283f, 0.375f), at(0.717f, 0.625f))
            line(at(0.283f, 0.625f), at(0.717f, 0.375f))
        }
        // Knit (0) is a blank cell, like in written charts.
        else -> Unit
    }
}
