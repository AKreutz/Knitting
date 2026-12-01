package com.akreutz.knitting.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.io.Serializable

/** One step of a project. Which of the optional fields are used depends on [type]. */
@Entity(
    tableName = "steps",
    foreignKeys = [
        ForeignKey(
            entity = Project::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("projectId")],
)
data class Step(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val name: String,
    val type: StepType,
    /** The yarn color used for this step, e.g. "Forest green"; applies to every step type. */
    val color: String? = null,
    /** Number of rows this step should reach; unused by cast-on steps. */
    val targetRows: Int? = null,
    /** Cast-on: number of stitches to cast on. */
    val stitchCount: Int? = null,
    /** Cast-on: the cast-on method, e.g. "Long-tail". */
    val method: String? = null,
    /** Cast-on: the needle size, e.g. "4.0 mm". */
    val needleSize: String? = null,
    /** Increases and decreases: number of them to make. */
    val shapingCount: Int? = null,
    /** Increases and decreases: where they go, e.g. "every 4th row". */
    val pattern: String? = null,
    /** Increases and decreases: make one every this many rounds (at least 2), counted in [patternRow]. */
    val shapingInterval: Int? = null,
    /** Pattern: grid size. */
    val patternRows: Int? = null,
    val patternColumns: Int? = null,
    /** Pattern: how many repeats of the pattern need to be knitted. */
    val patternRepeats: Int? = null,
    /**
     * Pattern: the stitches of the grid, one digit (base 36) per cell, row by row (see StitchLabels; '0' is knit). Null while
     * all of them are knit.
     */
    val patternStitches: String? = null,
    /**
     * Pattern: the colors of the grid, one digit (base 36) per cell like [patternStitches], each the index of a
     * color: '0' is none, then come the ones of PatternPalette and those in [patternCustomColors]. Null while no cell has a color.
     */
    val patternColors: String? = null,
    /** Pattern: the names of the colors the user added to the grid, one per line. Null when there are none. */
    val patternCustomColors: String? = null,
    /** Plain rows: the stitch sequence worked. */
    val rowPattern: RowPattern? = null,
    /** Special: free-text description of what to do. */
    val description: String? = null,
    /** Plain rows and pattern: whether the section's length is tracked in centimeters instead of rows or repeats. */
    @ColumnInfo(defaultValue = "0")
    val trackInCm: Boolean = false,
    /** Plain rows and pattern: length in millimeters (so 2.5 cm is 25) this step should reach when [trackInCm] is set. */
    val targetMm: Int? = null,
    /**
     * Cast-on stitches, increases, decreases, plain rows or pattern repeats done so far, tracked while in
     * progress; millimeters when [trackInCm] is set.
     */
    val progress: Int = 0,
    /**
     * Pattern: rows of the current repeat already knitted; increases and decreases with a [shapingInterval]: rounds
     * since the last one. Tracked while in progress.
     */
    val patternRow: Int = 0,
    /** Where this step sits in its project; steps are shown and worked in ascending order. */
    @ColumnInfo(defaultValue = "0")
    val position: Int = 0,
) : Serializable

const val MM_PER_CM = 10

/** Whether this is an increases or decreases step that is worked every few rounds, so its rounds are counted too. */
fun Step.usesShapingRounds(): Boolean =
    (type == StepType.Increases || type == StepType.Decreases) && (shapingInterval ?: 0) >= 2

/** What [Step.progress] counts up to, or null for step types that have no counter. */
fun Step.progressTarget(): Int? = when (type) {
    StepType.CastOn -> stitchCount
    StepType.Increases, StepType.Decreases -> shapingCount
    StepType.PlainRows -> if (trackInCm) targetMm else targetRows
    StepType.Pattern -> if (trackInCm) targetMm else patternRepeats
    // A special step is checked off: 0 = open, 1 = done.
    StepType.Special -> 1
}

/** The size of a regular tap on a step's counter: a whole centimeter, 10 cast-on stitches or a single count. */
private fun Step.chunk(): Int = when {
    trackInCm -> MM_PER_CM
    type == StepType.CastOn -> 10
    else -> 1
}

/** How much a tap on a step's counter adds; less than a full chunk when that is all that is left. */
fun Step.increment(): Int {
    val remaining = (progressTarget() ?: 0) - progress
    return if (remaining in 1 until chunk()) remaining else chunk()
}

/** How much a tap on a step's counter removes; a partial chunk (e.g. 2.5 cm or 25 stitches) goes first. */
fun Step.decrement(): Int {
    val partial = progress % chunk()
    return if (partial > 0) partial else chunk()
}

/** Typical stockinette gauge (30 rows per 10 cm), used to compare length-tracked steps with row-counted ones. */
const val DEFAULT_ROWS_PER_CM = 3

/**
 * How much work this step is relative to others, in row-equivalents, or null for steps without a counter.
 * Cast-on and special steps count as one row; shaping counts one row per increase or decrease.
 */
fun Step.workWeight(): Float? {
    val target = progressTarget() ?: return null
    return when (type) {
        StepType.CastOn, StepType.Special -> 1f
        StepType.Increases, StepType.Decreases -> target.toFloat()
        StepType.PlainRows -> if (trackInCm) mmToRows(target) else target.toFloat()
        StepType.Pattern -> if (trackInCm) mmToRows(target) else target * (patternRows ?: 1).toFloat()
    }.coerceAtLeast(1f)
}

/** The share of this step already done, from 0 to 1, or null for steps without a counter. A pattern step includes its partial repeat. */
fun Step.completedFraction(): Float? {
    val target = progressTarget()?.takeIf { it > 0 } ?: return null
    if (type == StepType.Pattern && !trackInCm) {
        val rows = (patternRows ?: 1).coerceAtLeast(1)
        return ((progress * rows + patternRow).toFloat() / (target * rows)).coerceIn(0f, 1f)
    }
    return (progress.toFloat() / target).coerceIn(0f, 1f)
}

private fun mmToRows(mm: Int): Float = mm.toFloat() / MM_PER_CM * DEFAULT_ROWS_PER_CM

/** Overall progress from 0 to 1, weighting each counted step by how much work it is; null when no step has a counter. */
fun List<Step>.weightedProgress(): Float? {
    var total = 0f
    var done = 0f
    for (step in this) {
        val weight = step.workWeight() ?: continue
        val fraction = step.completedFraction() ?: continue
        total += weight
        done += weight * fraction
    }
    return if (total > 0f) done / total else null
}
