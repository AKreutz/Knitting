package com.akreutz.knitting.ui.projects

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.floor

/** Grid line weights, ordered lightest to heaviest. */
internal enum class LineWeight(val width: Dp) {
    Thin(0.5.dp),
    Fifth(1.5.dp),
    Tenth(3.dp),
    ;

    companion object {
        /**
         * The weight of the line at [boundary], one of the `count + 1` lines across an axis of
         * [count] cells. Boundaries are counted from the far end (bottom or right), matching the
         * axis numbers; the outer edges are always the heaviest, whatever the grid size.
         */
        fun of(boundary: Int, count: Int): LineWeight {
            if (boundary == 0 || boundary == count) return Tenth
            return when ((count - boundary) % 10) {
                0 -> Tenth
                5 -> Fifth
                else -> Thin
            }
        }
    }
}

/**
 * Positions along one axis of the grid. The divider lines take up room of their own between the
 * cells, wider for heavier lines, so a line never covers the inside of a cell. Cells are all the
 * same size and scale with zoom, while the dividers keep their width.
 *
 * Boundary `b` is the line before cell `b`, and boundary [count] is the one after the last cell.
 */
internal class AxisGeometry(val count: Int, lineWidth: (boundary: Int) -> Float) {
    val lineWidths = FloatArray(count + 1) { lineWidth(it) }

    /** Combined width of the lines up to and including each boundary. */
    private val linesUpTo = FloatArray(count + 1).also {
        var sum = 0f
        for (boundary in 0..count) {
            sum += lineWidths[boundary]
            it[boundary] = sum
        }
    }

    /** Combined width of all the lines. */
    val linesTotal = linesUpTo[count]

    /** Length of the whole axis for cells of size [cell]. */
    fun extent(cell: Float) = count * cell + linesTotal

    fun cellStart(index: Int, cell: Float) = index * cell + linesUpTo[index]

    fun lineStart(boundary: Int, cell: Float) = boundary * cell + linesUpTo[boundary] - lineWidths[boundary]

    /** The last cell starting at or before [position], or -1 if the position is before the first cell. */
    private fun cellAtOrBefore(position: Float, cell: Float): Int {
        var found = -1
        for (index in 0 until count) {
            if (cellStart(index, cell) <= position) found = index else break
        }
        return found
    }

    /** The cell containing [position], or null when it falls on a line or outside the grid. */
    fun cellAt(position: Float, cell: Float): Int? {
        val index = cellAtOrBefore(position, cell).takeIf { it >= 0 } ?: return null
        return index.takeIf { position < cellStart(it, cell) + cell }
    }

    /** [position] as a fractional cell index, so the same spot can be found again after the cell size changes. */
    fun fractionAt(position: Float, cell: Float): Float {
        val index = cellAtOrBefore(position, cell).coerceAtLeast(0)
        return index + (position - cellStart(index, cell)) / cell
    }

    /** The inverse of [fractionAt]. */
    fun positionOf(fraction: Float, cell: Float): Float {
        val index = floor(fraction).toInt().coerceIn(0, count - 1)
        return cellStart(index, cell) + (fraction - index) * cell
    }

    /** The cells that overlap a viewport of [viewport] pixels when the grid is shifted by [offset]. */
    fun visibleCells(offset: Float, viewport: Float, cell: Float): IntRange =
        cellAtOrBefore(-offset, cell).coerceAtLeast(0)..cellAtOrBefore(-offset + viewport, cell)
}

/**
 * Where a grid of `rowAxis.count` × `columnAxis.count` cells of [cellPx] sits in its viewport: shifted by [offset], which
 * is negative once the user pans past the top left corner.
 */
internal class GridPlacement(
    val columnAxis: AxisGeometry,
    val rowAxis: AxisGeometry,
    val cellPx: Float,
    val offset: Offset,
) {
    val rows get() = rowAxis.count
    val columns get() = columnAxis.count
    val width get() = columnAxis.extent(cellPx)
    val height get() = rowAxis.extent(cellPx)

    /** The left edge of [column] in the viewport. */
    fun cellLeft(column: Int) = offset.x + columnAxis.cellStart(column, cellPx)

    /** The top edge of [row] in the viewport. */
    fun cellTop(row: Int) = offset.y + rowAxis.cellStart(row, cellPx)

    /** The cell at [position] in the viewport as (row, column), or null on a line or outside the grid. */
    fun cellAt(position: Offset): Pair<Int, Int>? {
        val column = columnAxis.cellAt(position.x - offset.x, cellPx) ?: return null
        val row = rowAxis.cellAt(position.y - offset.y, cellPx) ?: return null
        return row to column
    }

    fun visibleColumns(viewportWidth: Float) = columnAxis.visibleCells(offset.x, viewportWidth, cellPx)

    fun visibleRows(viewportHeight: Float) = rowAxis.visibleCells(offset.y, viewportHeight, cellPx)
}

/**
 * How many cells apart axis numbers go so they don't overlap: every cell when there's room,
 * otherwise the smallest of 2, 5, 10, 20 or 50 that fits.
 */
internal fun labelStep(cellPx: Float, labelExtentPx: Float): Int {
    val needed = ceil(labelExtentPx / cellPx).toInt()
    return if (needed <= 1) 1 else listOf(2, 5, 10, 20, 50).firstOrNull { it >= needed } ?: needed
}
