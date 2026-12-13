package com.akreutz.knitting.data

/**
 * The values a grid cell can hold, shared by the importer and by the server that takes grids painted in the browser.
 * Stitches go from knit (0) to special (12), followed by the ends of a cross left (13) and right (14), which the cross
 * tools paint. Colors are none (0), the three fixed colors and then the added ones.
 */
const val MAX_STITCH = 14

/** The last of the fixed colors; the added colors follow it from [PaintedGrid.FIRST_CUSTOM_COLOR]. */
const val MAX_FIXED_COLOR = 3

/** The most guide lines a grid can have. */
const val MAX_GUIDES = 200

/** Whether [char] is a cell digit of at most [maxValue]: a plain ASCII digit of base 36, in either case. */
fun isCellDigit(char: Char, maxValue: Int): Boolean =
    char.code < 128 && char.digitToIntOrNull(PaintedGrid.CELL_RADIX).let { it != null && it <= maxValue }

/**
 * Whether every cell holds a value the app's grid editor could have painted: a size of 1 to [MAX_PATTERN_SIZE] each way,
 * both layers with a digit per cell, the
 * stitches are at most [MAX_STITCH], and the colors refer to none, a fixed color or one of the [PaintedGrid.customColors],
 * of which there are at most [PaintedGrid.MAX_CUSTOM_COLORS]. Its guide lines, at most [MAX_GUIDES] of them, all join two
 * different corners of the grid, with none drawn twice.
 */
fun PaintedGrid.hasValidCells(): Boolean {
    if (rows !in 1..MAX_PATTERN_SIZE || columns !in 1..MAX_PATTERN_SIZE) return false
    val size = rows * columns
    if (stitches.length != size || colors.length != size) return false
    if (customColors.size > PaintedGrid.MAX_CUSTOM_COLORS) return false
    if (guides.size > MAX_GUIDES || guides.distinct().size != guides.size || !guides.all { it.fits(rows, columns) }) {
        return false
    }
    val maxColor = PaintedGrid.FIRST_CUSTOM_COLOR - 1 + customColors.size
    return stitches.all { isCellDigit(it, MAX_STITCH) } && colors.all { isCellDigit(it, maxColor) }
}
