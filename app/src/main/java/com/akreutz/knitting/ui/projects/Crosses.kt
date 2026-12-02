package com.akreutz.knitting.ui.projects

import com.akreutz.knitting.data.PaintedGrid

/*
 * A cable cross spans one or more neighboring cells of a row. Its cells hold its direction, cross left or cross right,
 * except the last, which holds the matching end value. The end value is what keeps two crosses of the same direction
 * side by side apart. A run without one, as grids from before it had, ends where the direction changes.
 */

internal const val CrossLeft = 2
internal const val CrossRight = 3
internal const val CrossLeftEnd = 13
internal const val CrossRightEnd = 14

/** The direction of a cross cell, [CrossLeft] or [CrossRight], or null for any other stitch. */
internal fun crossDirection(stitch: Int): Int? = when (stitch) {
    CrossLeft, CrossLeftEnd -> CrossLeft
    CrossRight, CrossRightEnd -> CrossRight
    else -> null
}

internal fun crossEnd(direction: Int) = if (direction == CrossLeft) CrossLeftEnd else CrossRightEnd

/** A cross over the cells [start] to [end] of a row, both included, in [direction]. */
internal data class CrossRun(val start: Int, val end: Int, val direction: Int)

/** The crosses of a row of [columns] cells whose stitches [stitchAt] gives, left to right. */
internal fun crossRuns(columns: Int, stitchAt: (column: Int) -> Int): List<CrossRun> {
    val runs = mutableListOf<CrossRun>()
    var start = 0
    while (start < columns) {
        val direction = crossDirection(stitchAt(start))
        if (direction == null) {
            start++
            continue
        }
        val endValue = crossEnd(direction)
        var end = start
        while (stitchAt(end) != endValue && end + 1 < columns && crossDirection(stitchAt(end + 1)) == direction) end++
        runs += CrossRun(start, end, direction)
        start = end + 1
    }
    return runs
}

internal fun PaintedGrid.crossRuns(row: Int): List<CrossRun> = crossRuns(columns) { stitchAt(row, it) }

/**
 * The grid with one cross in [direction] over the cells [from] to [to] of [row]. A cross of the same direction that
 * reached into it from the left now ends before it.
 */
internal fun PaintedGrid.withCross(row: Int, from: Int, to: Int, direction: Int): PaintedGrid {
    val cells = StringBuilder(stitches)
    fun set(column: Int, stitch: Int) {
        cells[row * columns + column] = stitch.digitToChar(PaintedGrid.CELL_RADIX)
    }
    if (from > 0 && stitchAt(row, from - 1) == direction) set(from - 1, crossEnd(direction))
    for (column in from until to) set(column, direction)
    set(to, crossEnd(direction))
    return copy(stitches = cells.toString())
}
