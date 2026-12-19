package com.akreutz.knitting

import com.akreutz.knitting.data.NewStep
import com.akreutz.knitting.data.PaintedGrid
import com.akreutz.knitting.data.RowPattern
import com.akreutz.knitting.data.StepInput
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.toNewStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StepRulesTest {
    @Test fun blankNameIsRejected() = assertNull(StepInput(name = "  ", type = StepType.Special).toNewStep(null))

    @Test fun castOnNeedsStitches() {
        assertNull(StepInput("Cast on", StepType.CastOn, stitchCount = 0).toNewStep(null))
        assertEquals(
            NewStep("Cast on", StepType.CastOn, stitchCount = 80, method = "Long-tail"),
            StepInput("Cast on", StepType.CastOn, stitchCount = 80, method = " Long-tail ", needleSize = " ", targetRows = 5).toNewStep(null),
        )
    }

    @Test fun intervalBelowTwoMeansNone() =
        assertNull(StepInput("Inc", StepType.Increases, shapingCount = 4, shapingInterval = 1).toNewStep(null)!!.shapingInterval)

    @Test fun plainRowsByLength() = assertEquals(
        NewStep("Body", StepType.PlainRows, rowPattern = RowPattern.AllKnit, trackInCm = true, targetMm = 250),
        StepInput("Body", StepType.PlainRows, targetRows = 40, rowPattern = RowPattern.AllKnit, trackInCm = true, targetMm = 250).toNewStep(null),
    )

    @Test fun patternNeedsSizeWithinLimits() {
        assertNull(StepInput("Cable", StepType.Pattern, patternRows = 51, patternColumns = 4, patternRepeats = 2).toNewStep(null))
        assertNull(StepInput("Cable", StepType.Pattern, patternRows = 4, patternColumns = 4, patternRepeats = 0).toNewStep(null))
    }

    @Test fun patternGridIsFittedFromTheBottomRight() {
        fun fitted(stitches: String) = StepInput("Cable", StepType.Pattern, patternRows = 1, patternColumns = 1, patternRepeats = 3)
            .toNewStep(PaintedGrid(rows = 2, columns = 2, stitches = stitches, colors = "0000"))!!.patternStitches
        assertEquals("1", fitted("0001"))
        assertNull(fitted("1000"))
    }

    @Test fun otherTypesDropTheGrid() = assertNull(
        StepInput("Rows", StepType.PlainRows, targetRows = 10).toNewStep(PaintedGrid(1, 1, "1", "0"))!!.patternStitches,
    )

    @Test fun everyTypeKeepsItsColors() =
        assertEquals("3,5", StepInput("Done", StepType.Special, colorIds = listOf(3, 5)).toNewStep(null)!!.colorIds)
}
