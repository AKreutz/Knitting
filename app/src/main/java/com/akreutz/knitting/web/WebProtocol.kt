package com.akreutz.knitting.web

import androidx.compose.ui.graphics.Color
import com.akreutz.knitting.data.ActiveProject
import com.akreutz.knitting.data.PaintedGrid
import com.akreutz.knitting.data.ProjectColor
import com.akreutz.knitting.data.Step
import com.akreutz.knitting.data.StitchCount
import com.akreutz.knitting.data.stitchesNow
import com.akreutz.knitting.data.TrackedStep
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.completedFraction
import com.akreutz.knitting.data.decrement
import com.akreutz.knitting.data.increment
import com.akreutz.knitting.data.nextShaping
import com.akreutz.knitting.data.parseColorIds
import com.akreutz.knitting.data.progressTarget
import com.akreutz.knitting.data.shapingGapList
import com.akreutz.knitting.data.usesShapingRounds
import com.akreutz.knitting.ui.projects.names
import com.akreutz.knitting.ui.projects.yarnColorOrNull
import com.akreutz.knitting.ui.projects.yarns
import java.util.Locale

/** A tap from the browser on one step's counter. */
data class WebStep(val stepId: Long, val delta: Int)

/**
 * The JSON the browser page and the phone exchange.
 *
 * Phone to browser: `{"project": name, "part": the part copy worked on, e.g. "Sock 2", or null, "description": text or
 * null, "progress": 0..1 (of the whole project) or null, "steps": [{"id", "name",
 * "type", "prog", "max", "inc", "dec", "current", "done"}]}`, plus
 * `"color"` (the names of its colors in one line), `"yarns"` (`[{"name", "shade"}]`, the shade as `#rrggbb` or null for a name the
 * app does not know), `"rowPattern"` and `"details"` (`{"k": method, needle,
 * shaping or description, "v": the entered text}`)
 * where the step has them, `"cols"` on a pattern step with a grid, with its `"stitches"` and `"colors"` as stored in the step and the shades of
 * its colors, which the digits count from 1, as `"customColors"`, and its guide lines as `"guides"` (`[[row, column, row, column], …]`, see
 * ProjectProtocol),
 * `"row"` and `"rows"` on pattern steps, `"round"` and `"every"` (rounds since the last one, and the interval) on
 * increases and decreases worked every few rounds, `"gaps"` (the stitches before each one as entered, e.g. "6, 4x7") on those spaced
 * by stitches, with `"next"` (`{"stitches", "repeat", "repeats", "index", "of"}`, see NextShaping) until they are done, `"needles"` (`{"before", "after", "now"}`, the
 * stitches on the needles, each only where known), and `"cm": true` when the counts are millimeters; `{"project": null}` when no
 * project is in progress. `inc` and `dec` are how much one tap adds or removes, as for the watch.
 *
 * Browser to phone: a form body `step=<id>&delta=1|-1`.
 */
object WebProtocol {
    fun encode(active: ActiveProject?): String {
        if (active == null) return """{"project":null}"""
        val steps = active.steps.joinToString(",") { encode(it, it.id == active.current?.id, active.colors, active.stitches[it.id]) }
        val description = active.project.description?.let(::quote) ?: "null"
        val part = active.partLabel?.let(::quote) ?: "null"
        val progress = active.progress?.let { "%.4f".format(Locale.ROOT, it) } ?: "null"
        return """{"project":${quote(active.project.name)},"part":$part,"description":$description,"progress":$progress,"steps":[$steps]}"""
    }

    private fun encode(tracked: TrackedStep, current: Boolean, projectColors: List<ProjectColor>, stitches: StitchCount?): String {
        val step = tracked.step
        val pattern = step.type == StepType.Pattern
        // A tap on a pattern moves a row and on a shaping step with an interval a round, never the count itself.
        val byRow = pattern || step.usesShapingRounds()
        val fields = mutableListOf(
            """"id":${step.id}""",
            """"name":${quote(step.name)}""",
            """"type":${quote(step.type.name)}""",
            """"prog":${tracked.progress}""",
            """"max":${step.progressTarget() ?: 0}""",
            """"inc":${if (byRow) 1 else tracked.increment()}""",
            """"dec":${if (byRow) 1 else tracked.decrement()}""",
            """"current":$current""",
            """"done":${(tracked.completedFraction() ?: 0f) >= 1f}""",
        )
        if (pattern) {
            val rows = step.patternRows ?: 0
            val columns = step.patternColumns ?: 0
            fields += """"row":${tracked.patternRow}"""
            fields += """"rows":$rows"""
            if (rows > 0 && columns > 0) {
                fields += """"cols":$columns"""
                val size = rows * columns
                step.patternStitches?.takeIf { it.length == size }?.let { fields += """"stitches":${quote(it)}""" }
                step.patternColors?.takeIf { it.length == size }?.let { fields += """"colors":${quote(it)}""" }
                step.patternColorIds?.let { ids ->
                    // Every color keeps its place, as the cells refer to them by it.
                    val shades = parseColorIds(ids).joinToString(",") { id ->
                        val name = projectColors.firstOrNull { it.id == id }?.name
                        name?.let(::yarnColorOrNull)?.let { quote(hex(it)) } ?: "null"
                    }
                    fields += """"customColors":[$shades]"""
                }
                val guides = PaintedGrid.of(rows, columns, null, null, guides = step.patternGuides).guides
                if (guides.isNotEmpty()) fields += """"guides":${ProjectProtocol.encodeGuides(guides)}"""
            }
        }
        if (step.usesShapingRounds()) {
            fields += """"round":${tracked.patternRow}"""
            fields += """"every":${step.shapingInterval}"""
        }
        if (step.shapingGapList() != null) {
            fields += """"gaps":${quote(step.shapingGaps.orEmpty())}"""
            tracked.nextShaping()?.let {
                fields += """"next":{"stitches":${it.stitches},"repeat":${it.repeat},"repeats":${it.repeats},"index":${it.index},"of":${it.perRepeat}}"""
            }
        }
        if (stitches != null) {
            val known = listOf("before" to stitches.before, "after" to stitches.after, "now" to tracked.stitchesNow(stitches))
                .filter { it.second != null }
            if (known.isNotEmpty()) fields += """"needles":${known.joinToString(",", "{", "}") { (key, value) -> """"$key":$value""" }}"""
        }
        if (step.trackInCm) fields += """"cm":true"""
        val stepYarns = projectColors.yarns(step.colorIds)
        stepYarns.names()?.let { names ->
            fields += """"color":${quote(names)}"""
            val yarns = stepYarns.joinToString(",") { yarn ->
                """{"name":${quote(yarn.name)},"shade":${yarn.shade?.let { quote(hex(it)) } ?: "null"}}"""
            }
            fields += """"yarns":[$yarns]"""
        }
        step.rowPattern?.let { fields += """"rowPattern":${quote(it.name)}""" }
        val details = details(step).map { (key, value) -> """{"k":"$key","v":${quote(value)}}""" }
        if (details.isNotEmpty()) fields += """"details":${details.joinToString(",", "[", "]")}"""
        return fields.joinToString(",", "{", "}")
    }

    /** The texts the user entered for the step's type, with a key the page labels in its own language. */
    private fun details(step: Step): List<Pair<String, String>> = when (step.type) {
        StepType.CastOn -> listOfNotNull(step.method?.let { "method" to it }, step.needleSize?.let { "needle" to it })
        StepType.Increases, StepType.Decreases -> listOfNotNull(step.pattern?.let { "shaping" to it })
        StepType.Special -> listOfNotNull(step.description?.let { "description" to it })
        else -> emptyList()
    }

    fun parseStep(body: String): WebStep? {
        val fields = body.split('&').mapNotNull { pair ->
            val parts = pair.split('=', limit = 2)
            if (parts.size == 2) parts[0] to parts[1] else null
        }.toMap()
        val stepId = fields["step"]?.toLongOrNull() ?: return null
        val delta = when (fields["delta"]) {
            "1" -> 1
            "-1" -> -1
            else -> return null
        }
        return WebStep(stepId, delta)
    }

    /** The color as `#rrggbb`. */
    internal fun hex(color: Color): String =
        "#%02x%02x%02x".format(Locale.ROOT, (color.red * 255 + 0.5f).toInt(), (color.green * 255 + 0.5f).toInt(), (color.blue * 255 + 0.5f).toInt())

    private fun quote(text: String): String = buildString {
        append('"')
        for (c in text) {
            when {
                c == '"' -> append("\\\"")
                c == '\\' -> append("\\\\")
                c < ' ' -> append("\\u%04x".format(c.code))
                // Keeps the JSON safe to embed in HTML even though the page only ever reads it with fetch.
                c == '<' -> append("\\u003c")
                else -> append(c)
            }
        }
        append('"')
    }
}
