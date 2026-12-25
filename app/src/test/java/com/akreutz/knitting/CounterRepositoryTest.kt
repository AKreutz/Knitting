package com.akreutz.knitting

import com.akreutz.knitting.data.Part
import com.akreutz.knitting.data.Project
import com.akreutz.knitting.data.ProjectStatus
import com.akreutz.knitting.data.Step
import com.akreutz.knitting.data.StepProgress
import com.akreutz.knitting.data.activeProject
import com.akreutz.knitting.data.clampedTo
import com.akreutz.knitting.data.currentCounter
import com.akreutz.knitting.data.tapTarget
import com.akreutz.knitting.data.trackProjects
import com.akreutz.knitting.data.CounterValue
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.TrackedStep
import com.akreutz.knitting.data.counterAfterPatternRowStep
import com.akreutz.knitting.data.counterAfterSettingProgress
import com.akreutz.knitting.data.NextShaping
import com.akreutz.knitting.data.counterAfterShapingRound
import com.akreutz.knitting.data.nextShaping
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CounterRepositoryTest {
    private fun pattern(progress: Int = 0, patternRow: Int = 0, trackInCm: Boolean = false) = TrackedStep(
        Step(
            projectId = 1,
            name = "Pattern",
            type = StepType.Pattern,
            patternRows = 4,
            patternRepeats = 3,
            trackInCm = trackInCm,
            targetMm = 100,
        ),
        progress = progress,
        patternRow = patternRow,
    )

    private fun plainRows(progress: Int = 0) = TrackedStep(
        Step(projectId = 1, name = "Body", type = StepType.PlainRows, targetRows = 10), progress = progress,
    )

    private fun decreases(progress: Int = 0, round: Int = 0, interval: Int? = 4) = TrackedStep(
        Step(projectId = 1, name = "Waist", type = StepType.Decreases, shapingCount = 3, shapingInterval = interval),
        progress = progress,
        patternRow = round,
    )

    @Test
    fun lastRoundOfTheIntervalMakesTheDecrease() {
        assertEquals(CounterValue(0, 1), decreases().counterAfterShapingRound(1))
        assertEquals(CounterValue(1, 0), decreases(round = 3).counterAfterShapingRound(1))
    }

    @Test
    fun takingARoundBackReopensTheLastRoundOfTheIntervalBefore() {
        assertEquals(CounterValue(1, 1), decreases(progress = 1, round = 2).counterAfterShapingRound(-1))
        assertEquals(CounterValue(0, 3), decreases(progress = 1).counterAfterShapingRound(-1))
        assertEquals(CounterValue(0, 0), decreases().counterAfterShapingRound(-1))
    }

    @Test
    fun shapingRoundsStopAtTheCount() {
        assertEquals(CounterValue(3, 0), decreases(progress = 3).counterAfterShapingRound(1))
    }

    @Test
    fun stepsWithoutAnIntervalHaveNoRounds() {
        assertNull(decreases(interval = null).counterAfterShapingRound(1))
        assertNull(decreases(interval = 1).counterAfterShapingRound(1))
    }

    @Test
    fun settingTheShapingCountByHandRestartsTheRound() {
        assertEquals(CounterValue(2, 0), decreases(progress = 1, round = 2).counterAfterSettingProgress(2))
    }

    @Test
    fun stitchesBetweenShapingStartOverWithEachRepeat() {
        fun next(progress: Int, count: Int = 10) = TrackedStep(
            Step(projectId = 1, name = "Yoke", type = StepType.Increases, shapingCount = count, shapingGaps = "6, 4x7"),
            progress = progress,
        ).nextShaping()
        assertEquals(NextShaping(6, repeat = 1, repeats = 2, index = 1, perRepeat = 5), next(0))
        assertEquals(NextShaping(7, repeat = 1, repeats = 2, index = 5, perRepeat = 5), next(4))
        assertEquals(NextShaping(6, repeat = 2, repeats = 2, index = 1, perRepeat = 5), next(5))
        assertNull(next(10))
        assertEquals(3, next(0, count = 11)?.repeats)
        assertNull(decreases().nextShaping())
    }

    @Test
    fun settingProgressClampsToTarget() {
        assertEquals(CounterValue(10, 0), plainRows().counterAfterSettingProgress(99))
        assertEquals(CounterValue(0, 0), plainRows(5).counterAfterSettingProgress(-3))
    }

    @Test
    fun settingPatternRepeatsRestartsRowCount() {
        assertEquals(CounterValue(2, 0), pattern(progress = 1, patternRow = 3).counterAfterSettingProgress(2))
    }

    @Test
    fun settingCentimetersKeepsPatternRow() {
        val step = pattern(patternRow = 2, trackInCm = true)
        assertEquals(CounterValue(30, 2), step.counterAfterSettingProgress(30))
    }

    @Test
    fun lastRowOfRepeatCompletesIt() {
        assertEquals(CounterValue(2, 0), pattern(progress = 1, patternRow = 3).counterAfterPatternRowStep(1))
    }

    @Test
    fun steppingBackCrossesIntoPreviousRepeat() {
        assertEquals(CounterValue(0, 3), pattern(progress = 1, patternRow = 0).counterAfterPatternRowStep(-1))
    }

    @Test
    fun rowsStopAtTheEnds() {
        assertEquals(CounterValue(0, 0), pattern().counterAfterPatternRowStep(-1))
        assertEquals(CounterValue(3, 0), pattern(progress = 3).counterAfterPatternRowStep(1))
    }

    @Test
    fun rowsCycleWhenTrackingCentimeters() {
        val step = pattern(progress = 20, patternRow = 3, trackInCm = true)
        assertEquals(CounterValue(20, 0), step.counterAfterPatternRowStep(1))
        assertEquals(CounterValue(20, 3), pattern(progress = 20, trackInCm = true).counterAfterPatternRowStep(-1))
    }

    @Test
    fun nonPatternStepsHaveNoRowStep() {
        assertNull(plainRows().counterAfterPatternRowStep(1))
    }

    private val socks = Project(id = 1, name = "Socks", description = null, status = ProjectStatus.InProgress)
    private val sock = Part(id = 10, projectId = 1, name = "Sock", count = 2)
    private val cuff = Part(id = 11, projectId = 1, name = "Cuff", position = 1)
    private val leg = Step(id = 100, projectId = 1, partId = 10, name = "Leg", type = StepType.PlainRows, targetRows = 4)
    private val heel = Step(id = 101, projectId = 1, partId = 10, name = "Heel", type = StepType.PlainRows, targetRows = 2, position = 1)
    private val bind = Step(id = 102, projectId = 1, partId = 11, name = "Bind off", type = StepType.Special)

    private fun socks(project: Project = socks, vararg counters: StepProgress) =
        trackProjects(listOf(project), listOf(cuff, sock), listOf(bind, heel, leg), counters.toList())

    @Test
    fun everyCopyOfAPartIsTrackedOnItsOwn() {
        val tracking = socks(socks, StepProgress(100, 1, 3, 0)).single()
        assertEquals(listOf("Sock 1", "Sock 2", "Cuff"), tracking.parts.map { it.label })
        assertEquals(listOf("Leg", "Heel"), tracking.parts[0].steps.map { it.step.name })
        assertEquals(listOf(0, 3), tracking.parts.take(2).map { it.steps[0].progress })
    }

    @Test
    fun theActivePartCopyIsThePickedOneElseTheFirstNotDone() {
        val legDone = StepProgress(100, 0, 4, 0)
        val heelDone = StepProgress(101, 0, 2, 0)
        assertEquals("Sock 1", socks().single().active?.label)
        assertEquals("Sock 2", socks(socks, legDone, heelDone).single().active?.label)
        assertEquals("Cuff", socks(socks.copy(activePartId = 11)).single().active?.label)
        // A pick that no longer exists falls back.
        assertEquals("Sock 1", socks(socks.copy(activePartId = 10, activeCopy = 5)).single().active?.label)
    }

    @Test
    fun remotesWorkOnTheActivePartCopy() {
        val tracking = socks(socks.copy(activePartId = 10, activeCopy = 1), StepProgress(100, 1, 4, 0))
        val current = currentCounter(tracking)
        assertEquals(Triple(101L, 1, "Sock 2"), Triple(current?.step?.id, current?.step?.copy, current?.partLabel))
        assertEquals(listOf(100L, 101L), activeProject(tracking)?.steps?.map { it.id })
    }

    @Test
    fun countingBackNeverLeavesThePartCopy() {
        val firstSockDone = arrayOf(StepProgress(100, 0, 4, 0), StepProgress(101, 0, 2, 0))
        val tracking = socks(socks.copy(activePartId = 10, activeCopy = 1), *firstSockDone)
        assertNull(tapTarget(tracking, -1))
        assertEquals(1, tapTarget(tracking, 1)?.copy)
    }

    @Test
    fun theProgressOfTheProjectCoversEveryPartCopy() {
        val tracking = socks(socks, StepProgress(100, 0, 4, 0), StepProgress(101, 0, 2, 0))
        // One sock of two done, the cuff (one row) not: 6 of 13 rows.
        assertEquals(6f / 13f, activeProject(tracking)?.progress ?: 0f, 0.0001f)
    }

    @Test
    fun editedCountersStayWithinTheNewTargets() {
        val shorter = leg.copy(targetRows = 2)
        assertEquals(StepProgress(100, 1, 2, 0), StepProgress(100, 1, 3, 0).clampedTo(shorter))
    }
}
