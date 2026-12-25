package com.akreutz.knitting.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** A step's counters after a change. */
data class CounterValue(val progress: Int, val patternRow: Int)

/**
 * The counters after setting [progress] by hand, or null for steps without a counter.
 * Changing a pattern's repeat count or a shaping step's count restarts the row or round count; centimeters are
 * independent of the rows.
 */
fun TrackedStep.counterAfterSettingProgress(progress: Int): CounterValue? {
    val max = step.progressTarget() ?: return null
    val clamped = progress.coerceIn(0, max)
    return CounterValue(clamped, if (usesPatternRows() || step.usesShapingRounds()) 0 else patternRow)
}

/**
 * The counters after knitting one round ([delta] = 1) of an increases or decreases step, or taking one back (-1);
 * null if the step has no interval. The last round of an interval is the one that makes the increase or decrease.
 */
fun TrackedStep.counterAfterShapingRound(delta: Int): CounterValue? {
    if (!step.usesShapingRounds()) return null
    val interval = step.shapingInterval ?: return null
    val count = step.progressTarget() ?: return null
    return when {
        delta > 0 && progress >= count -> CounterValue(progress, 0)
        delta > 0 -> if (patternRow + 1 >= interval) CounterValue(progress + 1, 0) else CounterValue(progress, patternRow + 1)
        patternRow > 0 -> CounterValue(progress, patternRow - 1)
        progress > 0 -> CounterValue(progress - 1, interval - 1)
        else -> CounterValue(0, 0)
    }
}

/** The counters after one row or round in direction [delta] on a pattern or shaping step, or null for any other. */
fun TrackedStep.counterAfterRowStep(delta: Int): CounterValue? =
    if (step.type == StepType.Pattern) counterAfterPatternRowStep(delta) else counterAfterShapingRound(delta)

/**
 * The counters after moving a pattern step [delta] rows, or null if it is not a pattern step.
 * Finishing a repeat's last row completes that repeat.
 */
fun TrackedStep.counterAfterPatternRowStep(delta: Int): CounterValue? {
    val rows = step.patternRows ?: return null
    if (step.trackInCm) {
        // The length is counted in centimeters by hand, so the rows just cycle through the grid.
        return CounterValue(progress, Math.floorMod(patternRow + delta, rows))
    }
    val repeats = step.progressTarget() ?: return null
    // Linear position over all rows of all repeats keeps the wrap-around arithmetic in one place.
    val position = (progress * rows + patternRow + delta).coerceIn(0, repeats * rows)
    return CounterValue(position / rows, position % rows)
}

private fun TrackedStep.usesPatternRows() = step.type == StepType.Pattern && !step.trackInCm

/**
 * The counters after one tap of a remote control (the watch) in direction [delta], or null for steps without a counter.
 * A pattern step moves one row and a shaping step with an interval one round; any other step moves like the + and -
 * buttons of its counter in the app do.
 */
fun TrackedStep.counterAfterStepping(delta: Int): CounterValue? =
    if (step.type == StepType.Pattern || step.usesShapingRounds()) counterAfterRowStep(delta)
    else counterAfterCountStep(delta)

/**
 * The counters after one tap of the + ([delta] = 1) or - (-1) button of the step's count, or null for steps without a
 * counter. A tap that finds the count already at its end changes nothing, so it can't restart the rows either.
 */
fun TrackedStep.counterAfterCountStep(delta: Int): CounterValue? =
    counterAfterSettingProgress(if (delta > 0) progress + increment() else progress - decrement())
        ?.let { if (it.progress == progress) CounterValue(progress, patternRow) else it }


/** What one tap on the current step did. */
enum class Tap {
    /** Nothing changed, e.g. counting up a finished step or nothing in progress. */
    Nothing,
    Counted,

    /** The count reached the step's target. */
    FinishedStep,
}

/** The step a remote control works on, together with its project and which part copy it belongs to. */
data class CurrentCounter(val project: Project, val step: TrackedStep, val partLabel: String? = null)

/** The project a remote control works on: the most recent one in progress. */
private fun List<ProjectTracking>.remoteProject(): ProjectTracking? =
    firstOrNull { it.project.status == ProjectStatus.InProgress }

/** The counted steps of the part copy worked on now. */
private fun ProjectTracking.activeCountedSteps(): List<TrackedStep> =
    active?.steps.orEmpty().filter { it.completedFraction() != null }

/**
 * The first unfinished counted step of the active part copy of the most recent in-progress project, or its last counted
 * step once all are done; null when no project is in progress or the part copy has no step with a counter.
 */
fun currentCounter(projects: List<ProjectTracking>): CurrentCounter? {
    val tracking = projects.remoteProject() ?: return null
    val counted = tracking.activeCountedSteps()
    val step = counted.firstOrNull { (it.completedFraction() ?: 1f) < 1f } ?: counted.lastOrNull() ?: return null
    return CurrentCounter(tracking.project, step, tracking.activeLabel)
}

/**
 * The project a remote control works on with the counted steps of its active part copy and the step that is current
 * among them; [progress] is that of the whole project, all part copies included.
 */
data class ActiveProject(
    val project: Project,
    val steps: List<TrackedStep>,
    val current: TrackedStep?,
    val partLabel: String? = null,
    val progress: Float? = steps.weightedProgress(),
    /** The project's colors in order, which its steps refer to. */
    val colors: List<ProjectColor> = emptyList(),
    /** The stitches before and after each step, by its id. */
    val stitches: Map<Long, StitchCount> = emptyMap(),
)

/** The most recent in-progress project, or null when there is none; see [currentCounter] for which step is current. */
fun activeProject(projects: List<ProjectTracking>): ActiveProject? {
    val tracking = projects.remoteProject() ?: return null
    return ActiveProject(
        project = tracking.project,
        steps = tracking.activeCountedSteps(),
        current = currentCounter(projects)?.step,
        partLabel = tracking.activeLabel,
        progress = tracking.steps.weightedProgress(),
        colors = tracking.colors,
        stitches = stitchCounts(tracking.active?.steps.orEmpty().map { it.step }),
    )
}

/**
 * The step a tap in direction [delta] changes: the current step, or, when counting back from the very start of it,
 * the counted step before it in the same part copy, which then becomes the current one again. Null when there is
 * nothing to change.
 */
fun tapTarget(projects: List<ProjectTracking>, delta: Int): TrackedStep? {
    val current = currentCounter(projects)?.step ?: return null
    if (delta >= 0 || current.progress != 0 || current.patternRow != 0) return current
    val counted = projects.remoteProject()?.activeCountedSteps().orEmpty()
    return counted.getOrNull(counted.indexOfFirst { it.id == current.id } - 1)
}

/**
 * Changes step counters in the database; shared by the screens and anything else that drives the counters. Every change
 * is a move relative to the step as it is in the database, made in one transaction, so taps that arrive together from
 * the app, the watch and a browser all count.
 */
class CounterRepository(private val db: KnittingDatabase) {
    private val dao = db.projectDao()

    /** Every project with its parts and counters; emits again whenever any of them changes. */
    val tracking: Flow<List<ProjectTracking>> =
        combine(
            dao.observeAll(), dao.observeAllParts(), dao.observeAllSteps(), dao.observeAllCounters(), dao.observeAllColors(),
            ::trackProjects,
        )

    /** The step a remote control works on right now; emits again whenever it or its counters change. */
    val current: Flow<CurrentCounter?> = tracking.map(::currentCounter).distinctUntilChanged()

    /** Moves the current step one tap in direction [delta]. */
    suspend fun stepCurrent(delta: Int) {
        tapCurrent(delta)
    }

    /** Moves the current step one tap in direction [delta] and tells what the tap did, e.g. to confirm it with a buzz. */
    suspend fun tapCurrent(delta: Int): Tap = db.withTransaction {
        val step = tapTarget(load(), delta) ?: return@withTransaction Tap.Nothing
        val counter = step.counterAfterStepping(delta)
        if (counter == null || (counter.progress == step.progress && counter.patternRow == step.patternRow)) {
            return@withTransaction Tap.Nothing
        }
        save(step, counter)
        val finished = !step.isDone() && step.copy(progress = counter.progress, patternRow = counter.patternRow).isDone()
        if (finished) Tap.FinishedStep else Tap.Counted
    }

    /** The active project as a remote control shows it, read fresh from the database. */
    suspend fun active(): ActiveProject? = db.withTransaction { activeProject(load()) }

    /** Moves the step [stepId] of the active project's active part copy one tap in direction [delta]; other steps are left alone. */
    suspend fun stepStep(stepId: Long, delta: Int) = db.withTransaction {
        val step = activeProject(load())?.steps?.firstOrNull { it.id == stepId } ?: return@withTransaction
        save(step, step.counterAfterStepping(delta))
    }

    /** Moves the count of copy [copy] of the step [stepId] one tap of its + ([delta] = 1) or - (-1) button. */
    suspend fun stepCount(stepId: Long, copy: Int, delta: Int) = db.withTransaction {
        val step = read(stepId, copy) ?: return@withTransaction
        save(step, step.counterAfterCountStep(delta))
    }

    /** Moves copy [copy] of a pattern step one row, or of a shaping step one round. */
    suspend fun stepPatternRow(stepId: Long, copy: Int, delta: Int) = db.withTransaction {
        val step = read(stepId, copy) ?: return@withTransaction
        save(step, step.counterAfterRowStep(delta))
    }

    /** Makes copy [copy] of the part [partId] the one the project [projectId] is worked on. */
    suspend fun selectPart(projectId: Long, partId: Long, copy: Int) = dao.updateActivePart(projectId, partId, copy)

    private suspend fun load(): List<ProjectTracking> =
        trackProjects(dao.getAll(), dao.getAllParts(), dao.getAllSteps(), dao.getAllCounters(), dao.getAllColors())

    private suspend fun read(stepId: Long, copy: Int): TrackedStep? =
        dao.getStep(stepId)?.let { trackedStep(it, copy, dao.getCounter(stepId, copy)) }

    /**
     * Saves the step's new counters. When that finishes the part copy the user picked, the pick is let go of, so work
     * moves on to the next part copy that is not done, as it does from step to step.
     */
    private suspend fun save(step: TrackedStep, counter: CounterValue?) {
        if (counter == null) return
        val project = dao.getProject(step.step.projectId) ?: return
        val picked = project.activePartId == step.step.partId && project.activeCopy == step.copy
        val wasDone = picked && partCopy(project.id, step)?.isDone() == true
        dao.upsertCounter(StepProgress(step.id, step.copy, counter.progress, counter.patternRow))
        if (picked && !wasDone && partCopy(project.id, step)?.isDone() == true) {
            dao.updateActivePart(project.id, null, 0)
        }
    }

    private suspend fun partCopy(projectId: Long, step: TrackedStep): TrackedPart? =
        load().firstOrNull { it.project.id == projectId }?.parts?.firstOrNull { it.isPart(step.step.partId, step.copy) }
}
