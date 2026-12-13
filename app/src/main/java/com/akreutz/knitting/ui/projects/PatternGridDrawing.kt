package com.akreutz.knitting.ui.projects

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.akreutz.knitting.data.GuideLine
import com.akreutz.knitting.data.PaintedGrid

/** Laid over the completed rows so they read as done while keeping their colors and symbols. */
private val CompletedRowCover = Color.Black.copy(alpha = 0.5f)

/**
 * Guide lines are one bold color that stands out from the yarn colors, with a light edge that keeps them apart from
 * cells of a similar color. The browser draws them in the same colors.
 */
internal val GuideLineColor = Color(0xFFD7263D)
private val GuideLineEdge = Color(0xFFFBF5EC)

/** The width of a guide line: a share of the cell, within these bounds, so it neither swamps small cells nor gets lost. */
private val MinGuideWidth = 1.5.dp
private val MaxGuideWidth = 3.dp
private const val GuideWidthPerCell = 0.12f

/** Space reserved left of and below the viewport for the row and column numbers. */
internal val MinAxisGutter = 12.dp
internal val AxisLabelHeight = 16.dp
internal val AxisPadding = 4.dp
internal val AxisLabelOverhang = 12.dp

/** The colors a grid is drawn with, taken from the theme. */
internal class GridColors(
    /** Cells without a color. */
    val empty: Color,
    /** Symbols on cells without a color. */
    val stitch: Color,
    /** The thin lines between cells. */
    val line: Color,
    /** The heavier lines every 5th and 10th cell. */
    val marker: Color,
)

internal fun PaintedGrid.stitchAt(row: Int, column: Int) = stitches[row * columns + column].digitToInt(PaintedGrid.CELL_RADIX)

internal fun PaintedGrid.colorAt(row: Int, column: Int) = colors[row * columns + column].digitToInt(PaintedGrid.CELL_RADIX)

/**
 * Draws [grid] where [placement] puts it: the cells with their colors and symbols, the lines between them, a cover
 * over the bottom [completedRows] rows and the guide lines on top. [palette] holds the color of each color index. Only the cells inside the
 * viewport are drawn, which matters for large grids.
 */
internal fun DrawScope.drawPatternGrid(
    grid: PaintedGrid,
    palette: List<Color?>,
    placement: GridPlacement,
    completedRows: Int,
    colors: GridColors,
) {
    val visibleColumns = placement.visibleColumns(size.width)
    val visibleRows = placement.visibleRows(size.height)
    fun background(row: Int, column: Int) = palette.getOrNull(grid.colorAt(row, column))
    drawCells(grid, placement, visibleRows, visibleColumns, colors, ::background)
    drawLines(placement, visibleRows, visibleColumns, colors)
    drawCrosses(grid, placement, visibleRows, visibleColumns, colors, ::background)
    // Covers the lines between the cells too, so crosses dim evenly across them.
    if (completedRows > 0) {
        val top = placement.cellTop((placement.rows - completedRows).coerceAtLeast(0))
        drawRect(
            CompletedRowCover,
            Offset(placement.offset.x, top),
            Size(placement.width, placement.offset.y + placement.height - top),
        )
    }
    drawGuides(grid.guides, placement)
}

/** Draws each guide line from corner to corner, over everything else so it stays clear on finished rows too. */
private fun DrawScope.drawGuides(guides: List<GuideLine>, placement: GridPlacement) {
    val width = (placement.cellPx * GuideWidthPerCell).coerceIn(MinGuideWidth.toPx(), MaxGuideWidth.toPx())
    val edge = width + 2.dp.toPx()
    for (color in listOf(GuideLineEdge, GuideLineColor)) {
        for (line in guides) {
            drawLine(
                color = color,
                start = placement.corner(line.fromRow, line.fromColumn),
                end = placement.corner(line.toRow, line.toColumn),
                strokeWidth = if (color == GuideLineEdge) edge else width,
                cap = StrokeCap.Round,
            )
        }
    }
}

/** Fills each cell with its color and draws its symbol, except crosses, which [drawCrosses] draws. */
private fun DrawScope.drawCells(
    grid: PaintedGrid,
    placement: GridPlacement,
    visibleRows: IntRange,
    visibleColumns: IntRange,
    colors: GridColors,
    background: (row: Int, column: Int) -> Color?,
) {
    val cellPx = placement.cellPx
    val cell = Size(cellPx, cellPx)
    for (row in visibleRows) {
        for (column in visibleColumns) {
            val topLeft = Offset(placement.cellLeft(column), placement.cellTop(row))
            val color = background(row, column)
            drawRect(color ?: colors.empty, topLeft, cell)
            val stitch = grid.stitchAt(row, column)
            if (crossDirection(stitch) == null) drawStitch(stitch, topLeft, cellPx, symbolColor(color, colors.stitch))
        }
    }
}

/**
 * Lines on every 5th and 10th boundary are heavier so cells are easy to count. Boundaries are counted from the bottom
 * right, like the axis numbers. Each line fills the gap left for it between the cells, and they're drawn lightest first
 * so a heavy line is never covered by a thin one.
 */
private fun DrawScope.drawLines(
    placement: GridPlacement,
    visibleRows: IntRange,
    visibleColumns: IntRange,
    colors: GridColors,
) {
    val offset = placement.offset
    val cellPx = placement.cellPx
    val columnAxis = placement.columnAxis
    val rowAxis = placement.rowAxis
    for (weight in LineWeight.entries) {
        val lineColor = if (weight == LineWeight.Thin) colors.line else colors.marker
        for (column in visibleColumns.first..visibleColumns.last + 1) {
            if (LineWeight.of(column, placement.columns) != weight) continue
            val x = offset.x + columnAxis.lineStart(column, cellPx)
            drawRect(lineColor, Offset(x, offset.y), Size(columnAxis.lineWidths[column], placement.height))
        }
        for (row in visibleRows.first..visibleRows.last + 1) {
            if (LineWeight.of(row, placement.rows) != weight) continue
            val y = offset.y + rowAxis.lineStart(row, cellPx)
            drawRect(lineColor, Offset(offset.x, y), Size(placement.width, rowAxis.lineWidths[row]))
        }
    }
}

/**
 * Draws each cross over all of its cells, cell by cell as their colors may differ, and covers the dividers inside it, so
 * a cross reads as one symbol and its first and last cell show where it starts and ends.
 */
private fun DrawScope.drawCrosses(
    grid: PaintedGrid,
    placement: GridPlacement,
    visibleRows: IntRange,
    visibleColumns: IntRange,
    colors: GridColors,
    background: (row: Int, column: Int) -> Color?,
) {
    val cellPx = placement.cellPx
    val columnAxis = placement.columnAxis
    for (row in visibleRows) {
        val top = placement.cellTop(row)
        for (run in grid.crossRuns(row)) {
            if (run.end < visibleColumns.first || run.start > visibleColumns.last) continue
            val left = placement.cellLeft(run.start)
            val right = placement.cellLeft(run.end) + cellPx
            for (column in maxOf(run.start, visibleColumns.first)..minOf(run.end, visibleColumns.last)) {
                // The divider after a cell inside the cross takes the colors of the cells on either side of it.
                if (column < run.end) {
                    val boundary = column + 1
                    val lineLeft = placement.offset.x + columnAxis.lineStart(boundary, cellPx)
                    val half = columnAxis.lineWidths[boundary] / 2f
                    drawRect(background(row, column) ?: colors.empty, Offset(lineLeft, top), Size(half, cellPx))
                    drawRect(
                        background(row, column + 1) ?: colors.empty,
                        Offset(lineLeft + half, top),
                        Size(half, cellPx),
                    )
                }
                drawCross(
                    direction = run.direction,
                    left = left,
                    top = top,
                    right = right,
                    bottom = top + cellPx,
                    color = symbolColor(background(row, column), colors.stitch),
                    cellPx = cellPx,
                    clipLeft = placement.cellLeft(column),
                    clipRight = if (column == run.end) right else placement.cellLeft(column + 1),
                )
            }
        }
    }
}

/** The row numbers left of the grid, counted from the bottom up and aligned with the rows next to them. */
@Composable
internal fun RowNumbers(
    width: Dp,
    height: Dp,
    placement: () -> GridPlacement,
    textMeasurer: TextMeasurer,
    style: TextStyle,
) {
    Canvas(modifier = Modifier.size(width, height).clipToBounds()) {
        val grid = placement()
        val sample = textMeasurer.measure("00", style).size
        val step = labelStep(grid.cellPx, sample.height * 1.3f)
        for (row in grid.visibleRows(size.height)) {
            val number = grid.rows - row
            if (number % step != 0) continue
            val text = textMeasurer.measure("$number", style)
            drawText(
                text,
                topLeft = Offset(
                    size.width - text.size.width - AxisPadding.toPx(),
                    grid.cellTop(row) + grid.cellPx / 2f - text.size.height / 2f,
                ),
            )
        }
    }
}

/**
 * The column numbers under the grid, counted from right to left and aligned with the columns above them. The canvas
 * reaches [AxisLabelOverhang] past the viewport of [viewWidthPx] on both sides so a number centered on an edge column
 * isn't cut off; only columns centered inside the viewport get one.
 */
@Composable
internal fun ColumnNumbers(
    viewWidth: Dp,
    viewWidthPx: Float,
    placement: () -> GridPlacement,
    textMeasurer: TextMeasurer,
    style: TextStyle,
) {
    Canvas(modifier = Modifier.size(viewWidth + AxisLabelOverhang * 2, AxisLabelHeight).clipToBounds()) {
        val grid = placement()
        val overhang = AxisLabelOverhang.toPx()
        val sample = textMeasurer.measure("00", style).size
        val step = labelStep(grid.cellPx, sample.width * 1.3f)
        for (column in grid.visibleColumns(viewWidthPx)) {
            val number = grid.columns - column
            if (number % step != 0) continue
            val center = grid.cellLeft(column) + grid.cellPx / 2f
            if (center < 0f || center > viewWidthPx) continue
            val text = textMeasurer.measure("$number", style)
            drawText(text, topLeft = Offset(overhang + center - text.size.width / 2f, AxisPadding.toPx()))
        }
    }
}
