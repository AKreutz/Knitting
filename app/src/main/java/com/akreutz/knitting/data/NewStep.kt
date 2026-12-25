package com.akreutz.knitting.data

import java.io.Serializable

/** What the user entered in the step form; only the fields that apply to [type] are set. */
data class NewStep(
    val name: String,
    val type: StepType,
    val colorIds: String? = null,
    val targetRows: Int? = null,
    val stitchCount: Int? = null,
    val method: String? = null,
    val needleSize: String? = null,
    val description: String? = null,
    val shapingCount: Int? = null,
    val pattern: String? = null,
    val shapingInterval: Int? = null,
    val shapingGaps: String? = null,
    val stitchesAfter: Int? = null,
    val rowPattern: RowPattern? = null,
    val patternRows: Int? = null,
    val patternColumns: Int? = null,
    val patternRepeats: Int? = null,
    val patternStitches: String? = null,
    val patternColors: String? = null,
    val patternColorIds: String? = null,
    val patternGuides: String? = null,
    val trackInCm: Boolean = false,
    val targetMm: Int? = null,
) : Serializable

fun Step.toNewStep() = NewStep(
    name = name,
    type = type,
    colorIds = colorIds,
    targetRows = targetRows,
    stitchCount = stitchCount,
    method = method,
    needleSize = needleSize,
    description = description,
    shapingCount = shapingCount,
    pattern = pattern,
    shapingInterval = shapingInterval,
    shapingGaps = shapingGaps,
    stitchesAfter = stitchesAfter,
    rowPattern = rowPattern,
    patternRows = patternRows,
    patternColumns = patternColumns,
    patternRepeats = patternRepeats,
    patternStitches = patternStitches,
    patternColors = patternColors,
    patternColorIds = patternColorIds,
    patternGuides = patternGuides,
    trackInCm = trackInCm,
    targetMm = targetMm,
)

fun NewStep.toStep(projectId: Long, partId: Long) = Step(
    projectId = projectId,
    partId = partId,
    name = name.trim(),
    type = type,
    colorIds = colorIds,
    targetRows = targetRows,
    stitchCount = stitchCount,
    method = method,
    needleSize = needleSize,
    description = description,
    shapingCount = shapingCount,
    pattern = pattern,
    shapingInterval = shapingInterval,
    shapingGaps = shapingGaps,
    stitchesAfter = stitchesAfter,
    rowPattern = rowPattern,
    patternRows = patternRows,
    patternColumns = patternColumns,
    patternRepeats = patternRepeats,
    patternStitches = patternStitches,
    patternColors = patternColors,
    patternColorIds = patternColorIds,
    patternGuides = patternGuides,
    trackInCm = trackInCm,
    targetMm = targetMm,
)

/** A step in the project form, in the order shown: one that already exists (maybe edited) or one added in this form. */
sealed interface FormStep : Serializable {
    data class Existing(val step: Step, val edited: NewStep? = null) : FormStep
    data class Added(val step: NewStep) : FormStep
}

/**
 * A part in the project form with its steps in order: an existing one when [partId] is set, else one added in this form.
 * [key] tells the form's parts apart while they are moved around.
 */
data class FormPart(
    val partId: Long = 0,
    val name: String = "",
    val count: Int = 1,
    val steps: List<FormStep> = emptyList(),
    val key: Long = partId,
) : Serializable

/** A part of a new project and its steps. */
data class NewPart(val name: String = "", val count: Int = 1, val steps: List<NewStep> = emptyList())

/** This step redefined as [new], grid included, keeping its identity, its part and its position. */
fun Step.withDefinition(new: NewStep): Step =
    new.toStep(projectId, partId).copy(id = id, position = position)

/** See [NewStep.mapColors]. */
fun Step.withColors(change: (Long) -> Long?): Step = withDefinition(toNewStep().mapColors(change))
