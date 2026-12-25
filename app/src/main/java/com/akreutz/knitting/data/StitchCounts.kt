package com.akreutz.knitting.data

/** The stitches on the needles before and after a step; null where they are not known. */
data class StitchCount(val before: Int?, val after: Int?)

/**
 * The stitches before and after each of [steps], which are all steps of one part in order. They start with the first
 * cast-on and follow the increases and decreases, one stitch each. After a step that may change them in a way the app
 * doesn't know they are unknown, until a step says how many there are ([NewStep.stitchesAfter]), which always counts.
 * The page's script does the same (`stitchCounts` in projects.js).
 */
@JvmName("newStepStitchCounts")
fun stitchCounts(steps: List<NewStep>): List<StitchCount> {
    var stitches: Int? = null
    var castOn = false
    return steps.map { step ->
        val before = stitches
        val after = step.stitchesAfter ?: when (step.type) {
            // A later cast-on may add to the stitches or start another piece.
            StepType.CastOn -> step.stitchCount.takeIf { !castOn || before == 0 }
            StepType.Increases -> step.shapingCount?.let { before?.plus(it) }
            StepType.Decreases -> step.shapingCount?.let { before?.minus(it) }?.takeIf { it >= 0 }
            StepType.PlainRows -> before
            StepType.Pattern -> before.takeIf { step.keepsStitches() }
            StepType.Special -> null
        }
        if (step.type == StepType.CastOn || after != null) castOn = true
        stitches = after
        StitchCount(before, after)
    }
}

/** See above; by the steps' ids. */
fun stitchCounts(steps: List<Step>): Map<Long, StitchCount> =
    steps.map { it.id }.zip(stitchCounts(steps.map { it.toNewStep() })).toMap()

private val AddingStitches = setOf(4, 8, 9) // Yarn over, M1L, M1R.
private val RemovingStitches = setOf(5, 6) // SSK, K2tog.
private const val SPECIAL_STITCH = 12

/** Whether the chart has as many increases as decreases, and no special stitch, which could be either. */
private fun NewStep.keepsStitches(): Boolean {
    val stitches = patternStitches.orEmpty().map { it.digitToIntOrNull(PaintedGrid.CELL_RADIX) }
    return SPECIAL_STITCH !in stitches &&
        stitches.count { it in AddingStitches } == stitches.count { it in RemovingStitches }
}

/** The stitches on the needles right now, partway through the step, or null when they are not known. */
fun TrackedStep.stitchesNow(count: StitchCount): Int? {
    val (before, after) = count
    val target = step.progressTarget() ?: 0
    return when {
        isDone() -> after
        progress == 0 && patternRow == 0 -> before
        before == null || after == null -> null
        before == after -> before
        // Every increase or decrease changes them by the same number, as far as that is a whole one.
        (step.type == StepType.Increases || step.type == StepType.Decreases) && (after - before) % target == 0 ->
            before + (after - before) / target * progress
        else -> null
    }
}

/**
 * The stitches worked while making [count] increases or decreases spaced by [gaps]: those in between and, for each
 * decrease, the ones it knits together, which are one more than the [removed] stitches. An increase uses none.
 */
fun stitchesWorked(gaps: List<Int>, count: Int, decreases: Boolean, removed: Int = 1): Int =
    gaps.sum() * (count / gaps.size) + gaps.take(count % gaps.size).sum() + if (decreases) count * (removed + 1) else 0
