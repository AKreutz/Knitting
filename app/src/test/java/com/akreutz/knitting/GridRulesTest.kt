package com.akreutz.knitting

import com.akreutz.knitting.data.PaintedGrid
import com.akreutz.knitting.data.hasValidCells
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GridRulesTest {
    private fun grid(stitches: String, colors: String = "0".repeat(stitches.length), ids: List<Long> = emptyList()) =
        PaintedGrid(1, stitches.length, stitches, colors, ids)

    @Test
    fun acceptsEveryStitchAndTheCrossEnds() = assertTrue(grid("0123456789ABCDE").hasValidCells())

    @Test
    fun rejectsAStitchPastTheCrossEnds() = assertFalse(grid("0F").hasValidCells())

    @Test
    fun rejectsAColorTheGridDoesNotHave() {
        assertTrue(grid("00", "12", listOf(5, 6)).hasValidCells())
        assertFalse(grid("00", "13", listOf(5, 6)).hasValidCells())
        assertFalse(grid("0", "1").hasValidCells())
    }

    @Test
    fun rejectsTooManyColorsAndRepeatedOnes() {
        assertTrue(grid("0", "Z", List(PaintedGrid.MAX_COLORS) { it + 1L }).hasValidCells())
        assertFalse(grid("0", "0", List(PaintedGrid.MAX_COLORS + 1) { it + 1L }).hasValidCells())
        assertFalse(grid("0", "0", listOf(5, 5)).hasValidCells())
    }

    @Test
    fun rejectsLayersOfTheWrongLength() {
        assertFalse(PaintedGrid(2, 2, "000", "0000").hasValidCells())
        assertFalse(PaintedGrid(2, 2, "0000", "00000").hasValidCells())
    }

    @Test
    fun rejectsNonAsciiDigits() = assertFalse(grid("٣").hasValidCells())

    @Test
    fun acceptsLowerCaseDigits() = assertTrue(grid("abcde").hasValidCells())

    @Test
    fun rejectsSizesOutsideTheLimit() {
        assertTrue(PaintedGrid(50, 50, "0".repeat(2500), "0".repeat(2500)).hasValidCells())
        assertFalse(PaintedGrid(51, 1, "0".repeat(51), "0".repeat(51)).hasValidCells())
        assertFalse(PaintedGrid(0, 1, "", "").hasValidCells())
        // 65536 * 65536 overflows an Int to 0, which empty layers would match.
        assertFalse(PaintedGrid(65536, 65536, "", "").hasValidCells())
    }
}
