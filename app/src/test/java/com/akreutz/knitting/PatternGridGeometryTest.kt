package com.akreutz.knitting

import com.akreutz.knitting.ui.projects.AxisGeometry
import com.akreutz.knitting.ui.projects.LineWeight
import com.akreutz.knitting.ui.projects.labelStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PatternGridGeometryTest {
    /** Three cells of 10 px, with lines 1 px wide except a 2 px one before the last cell. */
    private val axis = AxisGeometry(3) { if (it == 2) 2f else 1f }

    @Test
    fun linesAreCountedFromTheFarEnd() {
        val weights = (0..12).map { LineWeight.of(it, 12) }
        assertEquals(LineWeight.Tenth, weights[0])
        assertEquals(LineWeight.Tenth, weights[2])
        assertEquals(LineWeight.Fifth, weights[7])
        assertEquals(LineWeight.Thin, weights[6])
        assertEquals(LineWeight.Tenth, weights[12])
    }

    @Test
    fun cellsSitBetweenTheirLines() {
        assertEquals(35f, axis.extent(10f))
        assertEquals(1f, axis.cellStart(0, 10f))
        assertEquals(12f, axis.cellStart(1, 10f))
        assertEquals(24f, axis.cellStart(2, 10f))
        assertEquals(22f, axis.lineStart(2, 10f))
    }

    @Test
    fun findsTheCellUnderAPosition() {
        assertEquals(0, axis.cellAt(1f, 10f))
        assertEquals(1, axis.cellAt(21.9f, 10f))
        assertNull(axis.cellAt(0.5f, 10f))
        assertNull(axis.cellAt(23f, 10f))
        assertNull(axis.cellAt(40f, 10f))
    }

    @Test
    fun fractionsSurviveAChangeOfCellSize() {
        val fraction = axis.fractionAt(17f, 10f)
        assertEquals(1.5f, fraction)
        assertEquals(32f, axis.positionOf(fraction, 20f))
    }

    @Test
    fun visibleCellsCoverThePannedViewport() {
        assertEquals(1..2, axis.visibleCells(-15f, 15f, 10f))
        assertEquals(0..0, axis.visibleCells(0f, 5f, 10f))
    }

    @Test
    fun labelsSkipToARoundStepWhenCrowded() {
        assertEquals(1, labelStep(cellPx = 20f, labelExtentPx = 15f))
        assertEquals(5, labelStep(cellPx = 5f, labelExtentPx = 16f))
        assertEquals(50, labelStep(cellPx = 1f, labelExtentPx = 30f))
    }
}
