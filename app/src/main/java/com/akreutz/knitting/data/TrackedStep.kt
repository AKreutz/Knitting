package com.akreutz.knitting.data

/**
 * One copy of a step with its counters: for a part knitted twice, every step is tracked once per copy.
 */
data class TrackedStep(
    val step: Step,
    /** The 0-based copy of the step's part, e.g. 1 for the second sock. */
    val copy: Int = 0,
    /**
     * Cast-on stitches, increases, decreases, plain rows or pattern repeats done so far; millimeters when the step's
     * trackInCm is set.
     */
    val progress: Int = 0,
    /** Pattern: rows of the current repeat already knitted; increases and decreases with an interval: rounds since the last one. */
    val patternRow: Int = 0,
) {
    val id: Long get() = step.id
}

/** [step]'s copy [copy] with the counters of [counter], or at the start when there is none. */
fun trackedStep(step: Step, copy: Int, counter: StepProgress?) =
    TrackedStep(step, copy, counter?.progress ?: 0, counter?.patternRow ?: 0)

/** The size of a regular tap on a step's counter: a whole centimeter, 10 cast-on stitches or a single count. */
private fun Step.chunk(): Int = when {
    trackInCm -> MM_PER_CM
    type == StepType.CastOn -> 10
    else -> 1
}

/** How much a tap on a step's counter adds; less than a full chunk when that is all that is left. */
fun TrackedStep.increment(): Int {
    val remaining = (step.progressTarget() ?: 0) - progress
    return if (remaining in 1 until step.chunk()) remaining else step.chunk()
}

/** How much a tap on a step's counter removes; a partial chunk (e.g. 2.5 cm or 25 stitches) goes first. */
fun TrackedStep.decrement(): Int {
    val partial = progress % step.chunk()
    return if (partial > 0) partial else step.chunk()
}

/** The share of this step already done, from 0 to 1, or null for steps without a counter. A pattern step includes its partial repeat. */
fun TrackedStep.completedFraction(): Float? {
    val target = step.progressTarget()?.takeIf { it > 0 } ?: return null
    if (step.type == StepType.Pattern && !step.trackInCm) {
        val rows = (step.patternRows ?: 1).coerceAtLeast(1)
        return ((progress * rows + patternRow).toFloat() / (target * rows)).coerceIn(0f, 1f)
    }
    return (progress.toFloat() / target).coerceIn(0f, 1f)
}

/** Whether the step has a counter and it has reached its target. */
fun TrackedStep.isDone(): Boolean = step.progressTarget()?.let { progress >= it } ?: false

/** Overall progress from 0 to 1, weighting each counted step by how much work it is; null when no step has a counter. */
fun List<TrackedStep>.weightedProgress(): Float? {
    var total = 0f
    var done = 0f
    for (tracked in this) {
        val weight = tracked.step.workWeight() ?: continue
        val fraction = tracked.completedFraction() ?: continue
        total += weight
        done += weight * fraction
    }
    return if (total > 0f) done / total else null
}

/**
 * These counters kept as far as they still fit [step] after it was edited: never beyond its targets (e.g. fewer
 * repeats than done), and the row or round count only where the step still counts rows or rounds.
 */
fun StepProgress.clampedTo(step: Step): StepProgress {
    val target = step.progressTarget() ?: 0
    val keptProgress = progress.coerceIn(0, target)
    val rows = step.patternRows
    val keptRow = if (step.type == StepType.Pattern && rows != null && (step.trackInCm || keptProgress < target)) {
        patternRow.coerceIn(0, rows - 1)
    } else if (step.usesShapingRounds() && keptProgress < target) {
        patternRow.coerceIn(0, (step.shapingInterval ?: 1) - 1)
    } else {
        0
    }
    return copy(progress = keptProgress, patternRow = keptRow)
}
