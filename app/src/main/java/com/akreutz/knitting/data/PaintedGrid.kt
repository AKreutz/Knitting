package com.akreutz.knitting.data

import java.io.Serializable

/**
 * A pattern step's grid. Every cell has a stitch and a color, held in [stitches] and [colors] with one digit per cell,
 * row by row; '0' is a knit stitch and no color. The digits are of base 36. After none and the fixed ones, the colors count
 * through [customColors], the names of the colors the user added.
 */
data class PaintedGrid(
    val rows: Int,
    val columns: Int,
    val stitches: String,
    val colors: String,
    val customColors: List<String> = emptyList(),
) : Serializable {
    /** How many cells have a stitch other than knit or a color. */
    val paintedCount: Int get() = stitches.indices.count { stitches[it] != '0' || colors[it] != '0' }

    /** The stitches as a step stores them: null when all are knit. */
    val storedStitches: String? get() = stitches.takeIf(::isPainted)

    /** The colors as a step stores them: null when no cell has one. */
    val storedColors: String? get() = colors.takeIf(::isPainted)

    /** The added colors as a step stores them: null when there are none. */
    val storedCustomColors: String? get() = customColors.joinToString("\n").ifEmpty { null }

    /** The grid without the added colors no cell has, so ones that are not needed go away again. */
    fun withoutUnusedColors(): PaintedGrid {
        val used = customColors.indices.filter { (FIRST_CUSTOM_COLOR + it).digitToChar(CELL_RADIX) in colors }
        val renumbered = colors.map { digit ->
            val custom = digit.digitToInt(CELL_RADIX) - FIRST_CUSTOM_COLOR
            val index = used.indexOf(custom)
            when {
                custom < 0 -> digit
                index < 0 -> '0'
                else -> (FIRST_CUSTOM_COLOR + index).digitToChar(CELL_RADIX)
            }
        }
        return copy(colors = renumbered.joinToString(""), customColors = used.map { customColors[it] })
    }

    /**
     * The grid with another size. It keeps its bottom right corner, where the rows and columns are counted from, and is
     * cropped or filled up with empty cells at the top and left.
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
        return PaintedGrid(rows, columns, resize(stitches), resize(colors), customColors)
    }

    companion object {
        /** A cell's stitch and its color are one digit of this base each. */
        const val CELL_RADIX = 36

        /** The index of the first added color, after none and the three fixed ones. */
        const val FIRST_CUSTOM_COLOR = 4

        const val MAX_CUSTOM_COLORS = CELL_RADIX - FIRST_CUSTOM_COLOR

        private fun isPainted(cells: String) = cells.any { it != '0' }

        /** The grid with these stored cells; a layer that is missing or doesn't fit the size is empty. */
        fun of(
            rows: Int,
            columns: Int,
            stitches: String?,
            colors: String?,
            customColors: String? = null,
        ): PaintedGrid {
            val size = rows * columns
            fun layer(stored: String?) = stored?.takeIf { it.length == size } ?: "0".repeat(size)
            return PaintedGrid(rows, columns, layer(stitches), layer(colors), customColors?.split("\n").orEmpty())
        }
    }
}

/** The grid of a pattern step, or null when nothing is painted in it. */
fun NewStep.paintedGrid(): PaintedGrid? {
    if (type != StepType.Pattern) return null
    val rows = patternRows ?: return null
    val columns = patternColumns ?: return null
    return PaintedGrid.of(rows, columns, patternStitches, patternColors, patternCustomColors)
        .takeIf { it.paintedCount > 0 }
}
