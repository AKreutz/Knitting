package com.akreutz.knitting.watch

import com.akreutz.knitting.data.CurrentCounter
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.decrement
import com.akreutz.knitting.data.increment
import com.akreutz.knitting.data.progressTarget
import com.akreutz.knitting.data.usesShapingRounds

/** What the watch asks of the phone. The phone always acts on its own current step, never on one the watch names. */
sealed interface WatchCommand {
    /** One tap forward ([delta] = 1) or back (-1) on the current step. */
    data class Step(val delta: Int) : WatchCommand

    /** Asks for the current state, e.g. when the watch app starts. */
    data object Sync : WatchCommand
}

/**
 * The messages exchanged with the watch app: small maps of strings and ints, as Connect IQ limits message size.
 *
 * Watch to phone: `{"cmd": "inc" | "dec" | "sync"}`.
 * Phone to watch: `{"p": project, followed by " · " and the part copy worked on (e.g. "Socks · Sock 2") when it has
 * parts, "s": step, "t": step type, "prog": n, "max": n, "inc": n, "dec": n}`, plus `"row"`
 * and `"rows"` for pattern steps (and for increases and decreases worked every few rounds, where they are the
 * rounds of the interval) and `"cm": 1` when the counts are millimeters; `{"idle": 1}` when there is nothing
 * to count. `inc` and `dec` are how much one tap adds or removes, in the units of `prog` (one row for a pattern step),
 * so the watch can label its buttons.
 */
object WatchProtocol {
    private const val MAX_NAME_LENGTH = 40

    /** Accepts the payload as the Connect IQ SDK delivers it: a list holding the map, or the map itself. */
    fun parseCommand(message: Any?): WatchCommand? {
        val map = (if (message is List<*>) message.firstOrNull() else message) as? Map<*, *> ?: return null
        return when (map["cmd"]) {
            "inc" -> WatchCommand.Step(1)
            "dec" -> WatchCommand.Step(-1)
            "sync" -> WatchCommand.Sync
            else -> null
        }
    }

    fun encode(current: CurrentCounter?): Map<String, Any> {
        val tracked = current?.step ?: return mapOf("idle" to 1)
        val step = tracked.step
        val project = listOfNotNull(current.project.name, current.partLabel).joinToString(" · ")
        val byRow = step.type == StepType.Pattern || step.usesShapingRounds()
        val message = mutableMapOf<String, Any>(
            "p" to project.take(MAX_NAME_LENGTH),
            "s" to step.name.take(MAX_NAME_LENGTH),
            "t" to step.type.name,
            "prog" to tracked.progress,
            "max" to (step.progressTarget() ?: 0),
            "inc" to if (byRow) 1 else tracked.increment(),
            "dec" to if (byRow) 1 else tracked.decrement(),
        )
        if (step.type == StepType.Pattern) {
            message["row"] = tracked.patternRow
            message["rows"] = step.patternRows ?: 0
        } else if (step.usesShapingRounds()) {
            // The watch counts these like the rows of a pattern: the rounds of the interval.
            message["row"] = tracked.patternRow
            message["rows"] = step.shapingInterval ?: 0
        }
        if (step.trackInCm) message["cm"] = 1
        return message
    }
}
