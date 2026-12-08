package com.akreutz.knitting

import com.akreutz.knitting.data.PaintedGrid
import com.akreutz.knitting.data.hasValidCells
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GridRulesTest {
    private fun grid(stitches: String, colors: String = "0".repeat(stitches.length), names: List<String> = emptyList()) =
        PaintedGrid(1, stitches.length, stitches, colors, names)

    @Test
    fun acceptsEveryStitchAndTheCrossEnds() = assertTrue(grid("0123456789ABCDE").hasValidCells())

    @Test
    fun rejectsAStitchPastTheCrossEnds() = assertFalse(grid("0F").hasValidCells())

    @Test
    fun rejectsAColorPastTheAddedColors() {
        assertTrue(grid("00", "35", listOf("Navy", "Teal")).hasValidCells())
        assertFalse(grid("00", "36", listOf("Navy", "Teal")).hasValidCells())
        assertFalse(grid("0", "4").hasValidCells())
    }

    @Test
    fun rejectsTooManyAddedColors() {
        val names = List(PaintedGrid.MAX_CUSTOM_COLORS + 1) { "Navy" }
        assertFalse(grid("0", "0", names).hasValidCells())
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
