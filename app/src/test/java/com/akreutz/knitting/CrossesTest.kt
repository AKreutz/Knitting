package com.akreutz.knitting

import com.akreutz.knitting.data.PaintedGrid
import com.akreutz.knitting.ui.projects.CrossLeft
import com.akreutz.knitting.ui.projects.CrossRight
import com.akreutz.knitting.ui.projects.CrossRun
import com.akreutz.knitting.ui.projects.crossRuns
import com.akreutz.knitting.ui.projects.parseGridLines
import com.akreutz.knitting.ui.projects.withCross
import org.junit.Assert.assertEquals
import org.junit.Test

class CrossesTest {
    private fun runs(stitches: String) = PaintedGrid.of(1, stitches.length, stitches, null).crossRuns(0)

    @Test
    fun anEndValueSeparatesCrossesOfTheSameDirection() {
        assertEquals(
            listOf(CrossRun(0, 2, CrossLeft), CrossRun(3, 4, CrossLeft)),
            runs("22D2D"),
        )
    }

    @Test
    fun aRunWithoutAnEndValueEndsWhereTheDirectionChanges() {
        assertEquals(
            listOf(CrossRun(1, 2, CrossLeft), CrossRun(3, 4, CrossRight)),
            runs("02233"),
        )
        assertEquals(listOf(CrossRun(0, 1, CrossRight), CrossRun(2, 2, CrossLeft)), runs("3ED"))
    }

    @Test
    fun paintsACrossWithItsEndLast() {
        val grid = PaintedGrid.of(2, 5, "0".repeat(10), null)
        assertEquals("00000" + "033EE", grid.withCross(1, 1, 3, CrossRight).withCross(1, 4, 4, CrossRight).stitches)
    }

    @Test
    fun aNewCrossCutsOffTheOneReachingIntoIt() {
        val grid = PaintedGrid.of(1, 6, "2222D0", null)
        val painted = grid.withCross(0, 2, 3, CrossLeft)
        assertEquals("2D2DD0", painted.stitches)
        assertEquals(
            listOf(CrossRun(0, 1, CrossLeft), CrossRun(2, 3, CrossLeft), CrossRun(4, 4, CrossLeft)),
            painted.crossRuns(0),
        )
    }

    @Test
    fun importsCrossEnds() {
        assertEquals("22D33E", parseGridLines(listOf("22d33e"))?.stitches)
    }
}
