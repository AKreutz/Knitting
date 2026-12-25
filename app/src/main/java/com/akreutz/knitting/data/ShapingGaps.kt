package com.akreutz.knitting.data

/** The most increases or decreases one repeat of the gaps can have, and the most stitches one gap can have. */
private const val MAX_GAPS = 500
private const val MAX_GAP_STITCHES = 999

private val GapItem = Regex("""(?:(\d{1,3})\s*[x×*]\s*)?(\d{1,3})""", RegexOption.IGNORE_CASE)

/**
 * The stitches before each increase or decrease of one repeat, read from text such as "6, 4x7": 6, then four times 7.
 * Null when it is not such a list. The page's script reads the same text (`parseGaps` in projects.js).
 */
fun parseShapingGaps(text: String?): List<Int>? {
    if (text.isNullOrBlank()) return null
    val gaps = mutableListOf<Int>()
    for (item in text.split(',')) {
        val match = GapItem.matchEntire(item.trim()) ?: return null
        val times = match.groupValues[1].ifEmpty { "1" }.toInt()
        val stitches = match.groupValues[2].toInt()
        if (times < 1 || stitches > MAX_GAP_STITCHES || gaps.size + times > MAX_GAPS) return null
        repeat(times) { gaps += stitches }
    }
    return gaps
}

/** Gaps that [parseShapingGaps] accepts, written the way they are stored and shown: "6,4 X 7" becomes "6, 4x7". */
internal fun tidyShapingGaps(text: String): String = text.split(',').joinToString(", ") { item ->
    val (times, stitches) = GapItem.matchEntire(item.trim())!!.destructured
    if (times.isEmpty()) "${stitches.toInt()}" else "${times.toInt()}x${stitches.toInt()}"
}

/** The gaps of an increases or decreases step that is spaced by stitches, else null. */
fun Step.shapingGapList(): List<Int>? =
    if (type == StepType.Increases || type == StepType.Decreases) parseShapingGaps(shapingGaps) else null

/** The next increase or decrease of a step spaced by stitches; [repeat] and [index] count from 1. */
data class NextShaping(
    /** The stitches to knit before it. */
    val stitches: Int,
    val repeat: Int,
    /** All repeats, a last one that is cut short included. */
    val repeats: Int,
    /** Which one of its repeat it is, out of [perRepeat]. */
    val index: Int,
    val perRepeat: Int,
) {
    /** Whether [repeat] and [index] tell more than the step's count does. */
    val hasPosition: Boolean get() = repeats > 1 && perRepeat > 1
}

/** What comes next on a step spaced by stitches, or null for any other step and once it is done. */
fun TrackedStep.nextShaping(): NextShaping? {
    val gaps = step.shapingGapList() ?: return null
    val count = step.progressTarget() ?: return null
    if (progress >= count) return null
    return NextShaping(
        stitches = gaps[progress % gaps.size],
        repeat = progress / gaps.size + 1,
        repeats = (count + gaps.size - 1) / gaps.size,
        index = progress % gaps.size + 1,
        perRepeat = gaps.size,
    )
}
