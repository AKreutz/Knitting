package com.akreutz.knitting

import com.akreutz.knitting.data.NewStep
import com.akreutz.knitting.data.PaintedGrid
import com.akreutz.knitting.data.RowPattern
import com.akreutz.knitting.data.StepInput
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.parseShapingGaps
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

    @Test fun readsStitchesBetweenShaping() {
        assertEquals(listOf(6, 7, 7, 7, 7), parseShapingGaps("6, 4x7"))
        assertEquals(listOf(3, 3, 0), parseShapingGaps(" 2 × 3,0 "))
        for (text in listOf(null, "", " ", "6,", "6 7", "x7", "0x7", "-1", "4x(7)", "501x1")) assertNull(text, parseShapingGaps(text))
    }

    @Test fun stitchesBetweenShapingReplaceTheInterval() {
        val step = StepInput("Inc", StepType.Increases, shapingCount = 10, shapingInterval = 4, shapingGaps = " 6,4 X 07 ").toNewStep(null)!!
        assertEquals("6, 4x7", step.shapingGaps)
        assertNull(step.shapingInterval)
        assertNull(StepInput("Inc", StepType.Increases, shapingCount = 10, shapingGaps = "six").toNewStep(null))
        assertNull(StepInput("Inc", StepType.Increases, shapingCount = 10, shapingGaps = " ").toNewStep(null)!!.shapingGaps)
    }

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
