package com.akreutz.knitting.data

import java.io.Serializable

/** A pattern step's grid with its [cells], one character per cell, row by row; '0' is empty. */
data class PaintedGrid(val type: PatternType, val rows: Int, val columns: Int, val cells: String) : Serializable {
    /** How many cells are not empty. */
    val paintedCount: Int get() = cells.count { it != '0' }

    /**
     * The cells left once the grid has this type and size. A resized grid keeps its bottom right corner, where the rows
     * and columns are counted from, and is cropped or filled up with empty cells at the top and left. Cells mean
     * something else in a grid of another type, so that has none of them.
     */
    fun cellsFor(type: PatternType, rows: Int, columns: Int): String? {
        if (type != this.type) return null
        val emptyRow = "0".repeat(columns)
        return List(rows) { newRow ->
            val row = newRow + this.rows - rows
            if (row < 0) {
                emptyRow
            } else {
                cells.substring(row * this.columns, (row + 1) * this.columns).takeLast(columns).padStart(columns, '0')
            }
        }.joinToString("")
    }
}

/** The grid of a pattern step, or null when nothing is painted in it. */
fun NewStep.paintedGrid(): PaintedGrid? {
    if (type != StepType.Pattern) return null
    val rows = patternRows ?: return null
    val columns = patternColumns ?: return null
    val cells = patternCells?.takeIf { it.length == rows * columns } ?: return null
    return PaintedGrid(patternType ?: return null, rows, columns, cells).takeIf { it.paintedCount > 0 }
}
