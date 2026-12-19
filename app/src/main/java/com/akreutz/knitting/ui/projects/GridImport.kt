package com.akreutz.knitting.ui.projects

import com.akreutz.knitting.data.MAX_FILE_COLOR
import com.akreutz.knitting.data.MAX_PATTERN_SIZE
import com.akreutz.knitting.data.MAX_STITCH
import com.akreutz.knitting.data.PaintedGrid
import com.akreutz.knitting.data.isCellDigit
import java.util.Locale

/** Characters that may separate the cells of a line; they are ignored, so "0 1 2" reads like "012". */
private val CellSeparators = Regex("[\\s,;|\\uFEFF]")

/** The line between the stitches and the colors of a grid file. */
private const val COLORS_HEADER = "colors"

/**
 * Reads a grid from the lines of a text file: a block of stitches, then a line "colors" and a block of colors. Each
 * block has one line per row, top row first, left column first, with one digit of base 36 per cell (see the cell values in
 * PatternGrid). Either block can be left out, the stitches by starting with the "colors" line, the colors together with
 * it; its cells are then knit or have no color. Blank lines are skipped. Returns null when a digit is out of range,
 * when the rows or the blocks differ in size, or when the grid is empty or bigger than [MAX_PATTERN_SIZE] in either
 * direction.
 *
 * The grid's colors are the file's numbers, which stand for no project color until [withFileColors] says which.
 */
internal fun parseGridLines(lines: List<String>): PaintedGrid? {
    val content = lines.map { it.replace(CellSeparators, "") }.filter { it.isNotEmpty() }
    val header = content.indexOfFirst { it.equals(COLORS_HEADER, ignoreCase = true) }
    val stitches = if (header < 0) content else content.take(header)
    val colors = if (header < 0) emptyList() else content.drop(header + 1)
    // A "colors" line promises colors.
    if (header >= 0 && colors.isEmpty()) return null
    val first = stitches.ifEmpty { colors }
    val rows = first.size
    val columns = first.firstOrNull()?.length ?: return null
    if (rows > MAX_PATTERN_SIZE || columns > MAX_PATTERN_SIZE) return null

    // Other scripts have digits too, but a grid stores plain ones; files carry only a few colors.
    fun isValid(block: List<String>, maxValue: Int) = block.isEmpty() ||
        block.size == rows && block.all { row -> row.length == columns && row.all { isCellDigit(it, maxValue) } }
    if (!isValid(stitches, MAX_STITCH) || !isValid(colors, MAX_FILE_COLOR)) return null
    return PaintedGrid.of(rows, columns, stitches.joinToString("").uppercase(Locale.ROOT), colors.joinToString(""))
}

/** The color numbers a grid read by [parseGridLines] uses, in order. */
internal fun PaintedGrid.fileColors(): List<Int> =
    (1..MAX_FILE_COLOR).filter { it.digitToChar(PaintedGrid.CELL_RADIX) in colors }

/** A grid read by [parseGridLines] with the project color of each of its numbers in [ids]; cells of the others get no color. */
internal fun PaintedGrid.withFileColors(ids: Map<Int, Long?>): PaintedGrid =
    copy(colorIds = List(MAX_FILE_COLOR) { it + 1L }).mapColors { ids[it.toInt()] }.withoutUnusedColors()
