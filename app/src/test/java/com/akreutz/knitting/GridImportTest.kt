package com.akreutz.knitting

import com.akreutz.knitting.data.PaintedGrid
import com.akreutz.knitting.ui.projects.parseGridLines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GridImportTest {
    @Test
    fun readsStitchRowsTopFirst() {
        assertEquals(PaintedGrid(2, 3, "012345", "000000"), parseGridLines(listOf("012", "345")))
    }

    @Test
    fun readsStitchesPastNineInEitherCase() {
        assertEquals(PaintedGrid(1, 13, "0123456789ABC", "0".repeat(13)), parseGridLines(listOf("0123456789aBc")))
    }

    @Test
    fun readsColorsAlone() {
        assertEquals(PaintedGrid(2, 2, "0000", "0123"), parseGridLines(listOf("colors", "01", "23")))
    }

    @Test
    fun readsStitchesAndColors() {
        assertEquals(PaintedGrid(2, 2, "0156", "0123"), parseGridLines(listOf("01", "56", "colors", "01", "23")))
    }

    @Test
    fun ignoresSeparatorsBlankLinesAndHeaderCase() {
        val lines = listOf("\uFEFF0, 1, 2", "", "3 4 5", " Colors ", "", "0 1 2", "3|0|0", "  ")
        assertEquals(PaintedGrid(2, 3, "012345", "012300"), parseGridLines(lines))
        assertEquals(PaintedGrid(1, 1, "0", "1"), parseGridLines(listOf("\uFEFFcolors", "1")))
    }

    @Test
    fun rejectsRowsOfDifferentLength() {
        assertNull(parseGridLines(listOf("012", "34")))
        assertNull(parseGridLines(listOf("colors", "012", "30")))
    }

    @Test
    fun rejectsBlocksOfDifferentSize() {
        assertNull(parseGridLines(listOf("01", "colors", "01", "23")))
        assertNull(parseGridLines(listOf("01", "23", "colors", "012", "301")))
    }

    @Test
    fun rejectsUnknownValues() {
        assertNull(parseGridLines(listOf("01D")))
        assertNull(parseGridLines(listOf("01x")))
        assertNull(parseGridLines(listOf("0\u0661")))
        assertNull(parseGridLines(listOf("colors", "0124")))
    }

    @Test
    fun rejectsHeadersWithoutColorsOrTwice() {
        assertNull(parseGridLines(listOf("colors")))
        assertNull(parseGridLines(listOf("01", "colors")))
        assertNull(parseGridLines(listOf("01", "colors", "01", "colors", "01")))
    }

    @Test
    fun rejectsEmptyAndOversizedGrids() {
        assertNull(parseGridLines(emptyList()))
        assertNull(parseGridLines(listOf("  ", "")))
        assertNull(parseGridLines(listOf("0".repeat(51))))
        assertNull(parseGridLines(List(51) { "0" }))
        assertNull(parseGridLines(listOf("colors") + List(51) { "0" }))
    }
}
