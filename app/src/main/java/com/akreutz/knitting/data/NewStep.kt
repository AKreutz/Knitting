package com.akreutz.knitting.data

/** What the user entered in the step form; only the fields that apply to [type] are set. */
data class NewStep(
    val name: String,
    val type: StepType,
    val color: String? = null,
    val targetRows: Int? = null,
    val stitchCount: Int? = null,
    val method: String? = null,
    val needleSize: String? = null,
    val description: String? = null,
    val shapingCount: Int? = null,
    val pattern: String? = null,
    val shapingInterval: Int? = null,
    val patternType: PatternType? = null,
    val rowPattern: RowPattern? = null,
    val patternRows: Int? = null,
    val patternColumns: Int? = null,
    val patternRepeats: Int? = null,
    val trackInCm: Boolean = false,
    val targetMm: Int? = null,
)

fun Step.toNewStep() = NewStep(
    name = name,
    type = type,
    color = color,
    targetRows = targetRows,
    stitchCount = stitchCount,
    method = method,
    needleSize = needleSize,
    description = description,
    shapingCount = shapingCount,
    pattern = pattern,
    shapingInterval = shapingInterval,
    patternType = patternType,
    rowPattern = rowPattern,
    patternRows = patternRows,
    patternColumns = patternColumns,
    patternRepeats = patternRepeats,
    trackInCm = trackInCm,
    targetMm = targetMm,
)

fun NewStep.toStep(projectId: Long) = Step(
    projectId = projectId,
    name = name.trim(),
    type = type,
    color = color,
    targetRows = targetRows,
    stitchCount = stitchCount,
    method = method,
    needleSize = needleSize,
    description = description,
    shapingCount = shapingCount,
    pattern = pattern,
    shapingInterval = shapingInterval,
    patternType = patternType,
    rowPattern = rowPattern,
    patternRows = patternRows,
    patternColumns = patternColumns,
    patternRepeats = patternRepeats,
    trackInCm = trackInCm,
    targetMm = targetMm,
)

/** A step in the project form, in the order shown: one that already exists (maybe edited) or one added in this form. */
sealed interface FormStep {
    data class Existing(val step: Step, val edited: NewStep? = null) : FormStep
    data class Added(val step: NewStep) : FormStep
}

/**
 * This step redefined as [new], keeping its identity, its position and what is still valid of its counters and grid.
 * Must be called on the step as it is in the database, as its counters may have moved since a form showed it.
 */
fun Step.withDefinition(new: NewStep): Step {
    // The painted cells only stay valid while the grid keeps its type and size.
    val sameGrid = type == StepType.Pattern && new.type == StepType.Pattern &&
        patternType == new.patternType &&
        patternRows == new.patternRows &&
        patternColumns == new.patternColumns
    val updated = new.toStep(projectId).copy(
        id = id,
        position = position,
        patternCells = patternCells.takeIf { sameGrid },
    )
    // Keep the counters, but never beyond the edited targets (e.g. fewer repeats than done).
    val target = updated.progressTarget() ?: 0
    val keptProgress = progress.coerceIn(0, target)
    val rows = updated.patternRows
    val keptRow = if (updated.type == StepType.Pattern && rows != null && (updated.trackInCm || keptProgress < target)) {
        patternRow.coerceIn(0, rows - 1)
    } else if (updated.usesShapingRounds() && keptProgress < target) {
        patternRow.coerceIn(0, (updated.shapingInterval ?: 1) - 1)
    } else {
        0
    }
    return updated.copy(progress = keptProgress, patternRow = keptRow)
}
