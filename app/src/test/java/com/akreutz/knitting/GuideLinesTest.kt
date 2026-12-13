package com.akreutz.knitting

import androidx.compose.ui.geometry.Offset
import com.akreutz.knitting.data.GuideLine
import com.akreutz.knitting.data.MAX_GUIDES
import com.akreutz.knitting.data.NewStep
import com.akreutz.knitting.data.PaintedGrid
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.hasValidCells
import com.akreutz.knitting.data.paintedGrid
import com.akreutz.knitting.ui.projects.AxisGeometry
import com.akreutz.knitting.ui.projects.GridPlacement
import com.akreutz.knitting.web.ProjectProtocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// org.json, which the browser protocol uses, needs Robolectric.
@RunWith(RobolectricTestRunner::class)
class GuideLinesTest {
    private val diagonal = GuideLine.between(0, 0, 2, 2)
    private val edge = GuideLine.between(1, 2, 1, 0)

    @Test
    fun aLineIsTheSameWhicheverWayItWasDrawn() {
        assertEquals(GuideLine(1, 0, 1, 2), edge)
        assertEquals(GuideLine.between(2, 2, 0, 0), diagonal)
    }

    @Test
    fun linesAreStoredAndReadBack() {
        val stored = GuideLine.storeAll(listOf(diagonal, edge))
        assertEquals("0,0,2,2;1,0,1,2", stored)
        assertEquals(listOf(diagonal, edge), GuideLine.parseAll(stored))
        assertNull(GuideLine.storeAll(emptyList()))
        assertEquals(listOf(diagonal), GuideLine.parseAll("0,0,2,2;junk;1,2,3"))
    }

    @Test
    fun aGridKeepsOnlyLinesThatFit() {
        val grid = PaintedGrid.of(2, 2, null, null, guides = "0,0,2,2;0,0,3,0;1,1,1,1;2,2,0,0")
        assertEquals(listOf(diagonal), grid.guides)
        assertEquals("0,0,2,2", grid.storedGuides)
        assertEquals(1, grid.contentCount)
    }

    @Test
    fun linesMoveWithTheCellsWhenResized() {
        val grid = PaintedGrid(2, 2, "0000", "0000", guides = listOf(diagonal, edge))
        // Growing at the top and left moves every line down and right.
        assertEquals(listOf(GuideLine(1, 1, 3, 3), GuideLine(2, 1, 2, 3)), grid.resizedTo(3, 3).guides)
        // Cropping the top row drops the line that started there.
        assertEquals(listOf(GuideLine(0, 0, 0, 2)), grid.resizedTo(1, 2).guides)
    }

    @Test
    fun aStepWithOnlyLinesHasAGrid() {
        val step = NewStep("Motif", StepType.Pattern, patternRows = 2, patternColumns = 2, patternGuides = "0,0,2,2")
        assertEquals(listOf(diagonal), step.paintedGrid()?.guides)
        assertNull(step.copy(patternGuides = null).paintedGrid())
    }

    @Test
    fun togglingAddsAndRemoves() {
        val grid = PaintedGrid(2, 2, "0000", "0000")
        val drawn = grid.withGuideToggled(diagonal)
        assertEquals(listOf(diagonal), drawn.guides)
        assertEquals(grid, drawn.withGuideToggled(diagonal))
    }

    @Test
    fun validGridsHaveLinesInsideThemDrawnOnce() {
        val grid = PaintedGrid(2, 2, "0000", "0000")
        assertTrue(grid.copy(guides = listOf(diagonal, edge)).hasValidCells())
        assertFalse(grid.copy(guides = listOf(diagonal, diagonal)).hasValidCells())
        assertFalse(grid.copy(guides = listOf(GuideLine(0, 0, 3, 0))).hasValidCells())
        assertFalse(grid.copy(guides = listOf(GuideLine(1, 1, 1, 1))).hasValidCells())
        val many = (0..MAX_GUIDES).map { GuideLine(0, 0, 2, 2).copy(fromRow = 0, toColumn = it % 3, toRow = 1 + it % 2) }
        assertFalse(grid.copy(guides = many).hasValidCells())
    }

    @Test
    fun theBrowserGetsAndSendsTheLines() {
        assertEquals("[[0,0,2,2],[1,0,1,2]]", ProjectProtocol.encodeGuides(listOf(diagonal, edge)).toString())
        val body = """{"id":null,"revision":null,"name":"P","description":"","parts":[
            {"id":null,"name":"","count":1,"steps":[
            {"id":null,"name":"Motif","type":"Pattern","patternRows":2,"patternColumns":2,"patternRepeats":1,"trackInCm":false,
             "grid":{"rows":2,"cols":2,"stitches":"0000","colors":"0000","colorNames":[],"guides":[[2,2,0,0]]}}]}]}"""
        val grid = ProjectProtocol.parseSave(body)!!.parts.single().steps.single().grid!!
        assertEquals(listOf(diagonal), grid.guides)
        assertNull(ProjectProtocol.parseSave(body.replace("[[2,2,0,0]]", "[[2,2,0]]")))
    }

    @Test
    fun cornersSnapAndLinesAreFoundByTheirDistance() {
        // Two cells of 10 px each way, with lines 2 px wide: corners at 1, 13 and 25 px.
        val axis = AxisGeometry(2) { 2f }
        val placement = GridPlacement(axis, axis, 10f, Offset.Zero)
        assertEquals(Offset(13f, 25f), placement.corner(2, 1))
        assertEquals(1 to 1, placement.cornerAt(Offset(10f, 16f)))
        assertEquals(0 to 2, placement.cornerAt(Offset(40f, -5f)))
        val lines = listOf(diagonal, edge)
        assertEquals(diagonal, placement.guideAt(lines, Offset(20f, 22f), 3f))
        assertEquals(edge, placement.guideAt(lines, Offset(5f, 14f), 3f))
        assertNull(placement.guideAt(lines, Offset(20f, 5f), 3f))
    }
}
