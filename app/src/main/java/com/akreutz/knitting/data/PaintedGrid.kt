package com.akreutz.knitting.data

import java.io.Serializable

/**
 * A straight guide line drawn over a grid from one corner of its cells to another, in any direction. Corners are counted
 * from the top left like the cells: row 0 is the top edge and row `rows` the bottom one, column 0 the left edge and
 * column `columns` the right one. Made with [between], the ends are in order, so a line equals itself drawn backwards.
 */
data class GuideLine(val fromRow: Int, val fromColumn: Int, val toRow: Int, val toColumn: Int) : Serializable {
    /** Whether both ends are corners of a grid of [rows] × [columns] cells and are not the same corner. */
    fun fits(rows: Int, columns: Int): Boolean =
        fromRow in 0..rows && toRow in 0..rows && fromColumn in 0..columns && toColumn in 0..columns &&
            (fromRow != toRow || fromColumn != toColumn)

    /** The line moved by [rows] and [columns] corners. */
    fun shifted(rows: Int, columns: Int) = GuideLine(fromRow + rows, fromColumn + columns, toRow + rows, toColumn + columns)

    companion object {
        /** The line between the corners ([row1], [column1]) and ([row2], [column2]), whichever way it was drawn. */
        fun between(row1: Int, column1: Int, row2: Int, column2: Int): GuideLine =
            if (row1 < row2 || row1 == row2 && column1 <= column2) {
                GuideLine(row1, column1, row2, column2)
            } else {
                GuideLine(row2, column2, row1, column1)
            }

        /** The stored [text], "row,column,row,column" per line, lines separated by ";"; parts that are not that are skipped. */
        fun parseAll(text: String?): List<GuideLine> = text.orEmpty().split(';').mapNotNull { part ->
            val numbers = part.split(',').map { it.trim().toIntOrNull() ?: return@mapNotNull null }
            if (numbers.size != 4) null else between(numbers[0], numbers[1], numbers[2], numbers[3])
        }

        /** [lines] as [parseAll] reads them; null when there are none. */
        fun storeAll(lines: List<GuideLine>): String? =
            lines.joinToString(";") { "${it.fromRow},${it.fromColumn},${it.toRow},${it.toColumn}" }.ifEmpty { null }
    }
}

/**
 * A pattern step's grid. Every cell has a stitch and a color, held in [stitches] and [colors] with one digit per cell,
 * row by row; '0' is a knit stitch and no color. The digits are of base 36. After none, the colors count
 * through [colorIds], the ids of project colors. [guides] are lines drawn over the cells.
 */
data class PaintedGrid(
    val rows: Int,
    val columns: Int,
    val stitches: String,
    val colors: String,
    val colorIds: List<Long> = emptyList(),
    val guides: List<GuideLine> = emptyList(),
) : Serializable {
    /** How many cells have a stitch other than knit or a color. */
    val paintedCount: Int get() = stitches.indices.count { stitches[it] != '0' || colors[it] != '0' }

    /** How many painted cells and guide lines the grid has: what replacing or cropping it could lose. */
    val contentCount: Int get() = paintedCount + guides.size

    /** The guide lines as a step stores them: null when there are none. */
    val storedGuides: String? get() = GuideLine.storeAll(guides)

    /** The stitches as a step stores them: null when all are knit. */
    val storedStitches: String? get() = stitches.takeIf(::isPainted)

    /** The colors as a step stores them: null when no cell has one. */
    val storedColors: String? get() = colors.takeIf(::isPainted)

    /** The ids of the grid's colors as a step stores them: null when there are none. */
    val storedColorIds: String? get() = storeColorIds(colorIds)

    /** The grid without the colors no cell has, so ones that are not needed go away again. */
    fun withoutUnusedColors(): PaintedGrid {
        val used = colorIds.filterIndexed { index, _ -> (index + 1).digitToChar(CELL_RADIX) in colors }
        return mapColors { id -> id.takeIf { it in used } }
    }

    /** The grid with each color replaced by what [change] gives for its id; cells of one it gives null for get no color. */
    fun mapColors(change: (Long) -> Long?): PaintedGrid {
        val changed = colorIds.map(change)
        val ids = changed.filterNotNull().distinct()
        val cells = colors.map { digit ->
            val id = changed.getOrNull(digit.digitToInt(CELL_RADIX) - 1)
            (if (id == null) 0 else ids.indexOf(id) + 1).digitToChar(CELL_RADIX)
        }
        return copy(colors = cells.joinToString(""), colorIds = ids)
    }

    /** The grid with the cell at [index] in the color [id], or without a color for null. */
    fun withCellColor(index: Int, id: Long?): PaintedGrid {
        if (id == null) return copy(colors = colors.replaceRange(index, index + 1, "0"))
        if (id !in colorIds) {
            // Only a project from before the limit can have more colors than one grid; a full grid is then left as it is.
            val room = if (colorIds.size < MAX_COLORS) this else withoutUnusedColors()
            if (room.colorIds.size >= MAX_COLORS) return this
            return room.copy(colorIds = room.colorIds + id).withCellColor(index, id)
        }
        val digit = (colorIds.indexOf(id) + 1).digitToChar(CELL_RADIX)
        return copy(colors = colors.replaceRange(index, index + 1, digit.toString()))
    }

    /**
     * The grid with another size. It keeps its bottom right corner, where the rows and columns are counted from, and is
     * cropped or filled up with empty cells at the top and left. Guide lines move with the cells; those that no longer fit
     * are dropped.
     */
    fun resizedTo(rows: Int, columns: Int): PaintedGrid {
        val emptyRow = "0".repeat(columns)
        fun resize(cells: String) = List(rows) { newRow ->
            val row = newRow + this.rows - rows
            if (row < 0) {
                emptyRow
            } else {
                cells.substring(row * this.columns, (row + 1) * this.columns).takeLast(columns).padStart(columns, '0')
            }
        }.joinToString("")
        val guides = guides.map { it.shifted(rows - this.rows, columns - this.columns) }.filter { it.fits(rows, columns) }
        return PaintedGrid(rows, columns, resize(stitches), resize(colors), colorIds, guides)
    }

    /** The grid with [line] added, or without it if it is already there. */
    fun withGuideToggled(line: GuideLine): PaintedGrid =
        copy(guides = if (line in guides) guides - line else guides + line)

    companion object {
        /** A cell's stitch and its color are one digit of this base each. */
        const val CELL_RADIX = 36

        /** The most colors a grid can have, next to none. */
        const val MAX_COLORS = CELL_RADIX - 1

        private fun isPainted(cells: String) = cells.any { it != '0' }

        /**
         * The grid with these stored cells and lines; a layer that is missing or doesn't fit the size is empty, and lines
         * that don't fit are left out.
         */
        fun of(
            rows: Int,
            columns: Int,
            stitches: String?,
            colors: String?,
            colorIds: String? = null,
            guides: String? = null,
        ): PaintedGrid {
            val size = rows * columns
            fun layer(stored: String?) = stored?.takeIf { it.length == size } ?: "0".repeat(size)
            return PaintedGrid(
                rows,
                columns,
                layer(stitches),
                layer(colors),
                parseColorIds(colorIds),
                GuideLine.parseAll(guides).filter { it.fits(rows, columns) }.distinct(),
            )
        }
    }
}

/** The grid of a pattern step, or null when nothing is painted or drawn in it. */
fun NewStep.paintedGrid(): PaintedGrid? {
    if (type != StepType.Pattern) return null
    val rows = patternRows ?: return null
    val columns = patternColumns ?: return null
    return PaintedGrid.of(rows, columns, patternStitches, patternColors, patternColorIds, patternGuides)
        .takeIf { it.contentCount > 0 }
}
