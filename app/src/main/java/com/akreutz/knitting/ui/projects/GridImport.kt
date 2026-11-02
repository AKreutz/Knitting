package com.akreutz.knitting.ui.projects

/** A grid read from a text file: [cells] holds one digit per cell, row by row, top row first. */
internal data class ImportedGrid(val rows: Int, val columns: Int, val cells: String)

/** Characters that may separate the cells of a line; they are ignored, so "0 1 2" reads like "012". */
private val CellSeparators = Regex("[\\s,;|\\uFEFF]")

/**
 * Reads a grid from the lines of a text file: one line per row, top row first, left column first, with one
 * digit per cell (see the cell values in PatternGrid). Blank lines are skipped. Returns null when a row has a
 * character that is not a digit up to [maxValue], when the rows differ in length, or when the grid is empty or
 * bigger than [MAX_PATTERN_SIZE] in either direction.
 */
internal fun parseGridLines(lines: List<String>, maxValue: Int): ImportedGrid? {
    val rows = lines.map { it.replace(CellSeparators, "") }.filter { it.isNotEmpty() }
    val columns = rows.firstOrNull()?.length ?: return null
    if (rows.size > MAX_PATTERN_SIZE || columns > MAX_PATTERN_SIZE) return null
    if (rows.any { it.length != columns }) return null
    if (rows.any { row -> row.any { it !in '0'..('0' + maxValue) } }) return null
    return ImportedGrid(rows.size, columns, rows.joinToString(""))
}
