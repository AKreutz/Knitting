package com.akreutz.knitting

import com.akreutz.knitting.data.NewStep
import com.akreutz.knitting.data.Step
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.StitchCount
import com.akreutz.knitting.data.TrackedStep
import com.akreutz.knitting.data.stitchCounts
import com.akreutz.knitting.data.stitchesNow
import com.akreutz.knitting.data.stitchesWorked
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StitchCountsTest {
    private val castOn = NewStep("Cast on", StepType.CastOn, stitchCount = 68)
    private val rows = NewStep("Body", StepType.PlainRows, targetRows = 10)
    private val special = NewStep("Armholes", StepType.Special)
    private fun increases(count: Int) = NewStep("Yoke", StepType.Increases, shapingCount = count)
    private fun decreases(count: Int) = NewStep("Waist", StepType.Decreases, shapingCount = count)
    private fun chart(stitches: String?) =
        NewStep("Lace", StepType.Pattern, patternRows = 1, patternColumns = 4, patternRepeats = 2, patternStitches = stitches)

    private fun after(vararg steps: NewStep) = stitchCounts(steps.toList()).map { it.after }

    @Test fun followIncreasesAndDecreases() {
        assertEquals(listOf(68, 78, 78, 70), after(castOn, increases(10), rows, decreases(8)))
        assertEquals(StitchCount(68, 78), stitchCounts(listOf(castOn, increases(10)))[1])
        assertEquals(listOf(68, null), after(castOn, decreases(69)))
    }

    @Test fun areUnknownWhereTheAppCannotTell() {
        assertEquals(listOf(null, null), after(rows, increases(4)))
        assertEquals(listOf(68, null, null), after(castOn, special, rows))
        assertEquals(listOf(68, null), after(castOn, castOn))
        assertEquals(listOf(68, null, null), after(castOn, special, castOn))
    }

    @Test fun chartsKeepThemOnlyWhenBalanced() {
        assertEquals(listOf(68, 68, 68), after(castOn, chart(null), chart("4500")))
        assertEquals(listOf(68, null), after(castOn, chart("4000")))
        assertEquals(listOf(68, null), after(castOn, chart("C000")))
    }

    @Test fun enteredStitchesCount() {
        assertEquals(listOf(68, 60, 62), after(castOn, special.copy(stitchesAfter = 60), increases(2)))
        assertEquals(listOf(68, 148, 148), after(castOn, increases(10).copy(stitchesAfter = 148), rows))
        assertEquals(listOf(68, 0, 68), after(castOn, special.copy(stitchesAfter = 0), castOn))
    }

    @Test fun changeWithEveryIncrease() {
        fun now(progress: Int, before: Int?, after: Int?) = TrackedStep(
            Step(projectId = 1, name = "Yoke", type = StepType.Increases, shapingCount = 10), progress = progress,
        ).stitchesNow(StitchCount(before, after))
        assertEquals(68, now(0, 68, null))
        assertEquals(71, now(3, 68, 78))
        assertEquals(92, now(3, 68, 148))
        assertNull(now(3, 68, 75))
        assertNull(now(3, 68, null))
        assertEquals(75, now(10, 68, 75))
    }

    @Test fun workedWhileShaping() {
        val gaps = listOf(6, 7, 7, 7, 7)
        assertEquals(68, stitchesWorked(gaps, 10, decreases = false))
        assertEquals(47, stitchesWorked(gaps, 7, decreases = false))
        assertEquals(88, stitchesWorked(gaps, 10, decreases = true))
        assertEquals(98, stitchesWorked(gaps, 10, decreases = true, removed = 2))
    }
}
