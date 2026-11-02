package com.akreutz.knitting

import com.akreutz.knitting.ui.projects.ImportedGrid
import com.akreutz.knitting.ui.projects.parseGridLines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GridImportTest {
    @Test
    fun readsRowsTopFirst() {
        assertEquals(ImportedGrid(2, 3, "012345"), parseGridLines(listOf("012", "345"), maxValue = 6))
    }

    @Test
    fun ignoresSeparatorsAndBlankLines() {
        val lines = listOf("﻿0, 1, 2", "", "3 4 5", "  ")
        assertEquals(ImportedGrid(2, 3, "012345"), parseGridLines(lines, maxValue = 6))
    }

    @Test
    fun rejectsRowsOfDifferentLength() {
        assertNull(parseGridLines(listOf("012", "34"), maxValue = 6))
    }

    @Test
    fun rejectsValuesAboveTheMaximum() {
        assertNull(parseGridLines(listOf("0123"), maxValue = 2))
        assertNull(parseGridLines(listOf("01x"), maxValue = 6))
    }

    @Test
    fun rejectsEmptyAndOversizedGrids() {
        assertNull(parseGridLines(emptyList(), maxValue = 6))
        assertNull(parseGridLines(listOf("  ", ""), maxValue = 6))
        assertNull(parseGridLines(listOf("0".repeat(51)), maxValue = 6))
        assertNull(parseGridLines(List(51) { "0" }, maxValue = 6))
    }
}
