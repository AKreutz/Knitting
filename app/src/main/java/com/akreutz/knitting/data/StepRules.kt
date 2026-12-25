package com.akreutz.knitting.data

/** Largest pattern grid the user can create, so cells stay tappable. */
internal const val MAX_PATTERN_SIZE = 50

/** What a step form entered, numbers already parsed; only the fields that apply to [type] are used. */
data class StepInput(
    val name: String,
    val type: StepType,
    val colorIds: List<Long> = emptyList(),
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
    val trackInCm: Boolean = false,
    val targetMm: Int? = null,
)

private fun String?.trimmedOrNull(): String? = this?.trim()?.ifEmpty { null }

/** The step to save, or null when the phone's form would not accept it. */
fun StepInput.toNewStep(grid: PaintedGrid?): NewStep? {
    if (name.isBlank()) return null
    val lengthMm = targetMm?.takeIf { it > 0 }
    val step = when (type) {
        StepType.Pattern -> {
            val r = patternRows?.takeIf { it in 1..MAX_PATTERN_SIZE }
            val c = patternColumns?.takeIf { it in 1..MAX_PATTERN_SIZE }
            if (r == null || c == null) return null
            val length = (if (trackInCm) lengthMm else patternRepeats?.takeIf { it > 0 }) ?: return null
            val saved = grid?.resizedTo(r, c)?.withoutUnusedColors()
            NewStep(
                name = name,
                type = type,
                patternRows = r,
                patternColumns = c,
                patternRepeats = if (trackInCm) null else length,
                patternStitches = saved?.storedStitches,
                patternColors = saved?.storedColors,
                patternColorIds = saved?.storedColorIds,
                patternGuides = saved?.storedGuides,
                trackInCm = trackInCm,
                targetMm = if (trackInCm) length else null,
            )
        }
        StepType.Increases, StepType.Decreases -> {
            val count = shapingCount?.takeIf { it > 0 } ?: return null
            val gaps = shapingGaps.trimmedOrNull()
            if (gaps != null && parseShapingGaps(gaps) == null) return null
            NewStep(
                name = name,
                type = type,
                shapingCount = count,
                pattern = pattern.trimmedOrNull(),
                // An interval of 1 would be every round, which is just counting the increases or decreases.
                // Spacing by stitches takes the place of the interval.
                shapingInterval = shapingInterval?.takeIf { it >= 2 && gaps == null },
                shapingGaps = gaps?.let(::tidyShapingGaps),
            )
        }
        StepType.CastOn -> {
            val count = stitchCount?.takeIf { it > 0 } ?: return null
            NewStep(
                name = name,
                type = type,
                stitchCount = count,
                method = method.trimmedOrNull(),
                needleSize = needleSize.trimmedOrNull(),
            )
        }
        StepType.Special -> NewStep(name = name, type = type, description = description.trimmedOrNull())
        else -> {
            val length = (if (trackInCm) lengthMm else targetRows?.takeIf { it > 0 }) ?: return null
            NewStep(
                name = name,
                type = type,
                targetRows = if (trackInCm) null else length,
                rowPattern = rowPattern.takeIf { type == StepType.PlainRows },
                trackInCm = trackInCm,
                targetMm = if (trackInCm) length else null,
            )
        }
    }
    return step.copy(colorIds = storeColorIds(colorIds), stitchesAfter = stitchesAfter?.takeIf { it >= 0 })
}

/** Millimeters as the centimeter text the user edits, e.g. 25 -> "2.5". */
internal fun mmToText(mm: Int): String =
    if (mm % MM_PER_CM == 0) "${mm / MM_PER_CM}" else "${mm / MM_PER_CM}.${mm % MM_PER_CM}"

/** The millimeters of a centimeter text such as "2.5", or null when it is not a number. */
internal fun textToMm(text: String): Int? =
    text.toBigDecimalOrNull()?.movePointRight(1)?.toInt()

/** What the step form would show for this step, so saving it unchanged gives the same step again. */
internal fun Step.toStepInput(): StepInput = StepInput(
    name = name,
    type = type,
    colorIds = parseColorIds(colorIds),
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
    trackInCm = trackInCm,
    targetMm = targetMm,
)
