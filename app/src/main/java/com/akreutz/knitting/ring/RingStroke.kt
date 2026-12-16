package com.akreutz.knitting.ring

import kotlin.math.abs

/** What the fake finger of a Bluetooth scroll ring did: each of its buttons makes one of these. */
enum class RingStroke { SwipeUp, SwipeDown, SwipeLeft, SwipeRight, Tap }

/**
 * The stroke that moved by [dx] and [dy] pixels on a screen of [width] × [height] pixels.
 *
 * The ring has no keys: each button fakes a finger. The ZL-03 swipes up and down over about 70 % of the height, sideways
 * over about 30 % of the width, and taps without moving, so a stroke under [TAP_LIMIT] of the screen both ways is a tap.
 */
fun ringStroke(dx: Float, dy: Float, width: Float, height: Float): RingStroke {
    val x = dx / width.coerceAtLeast(1f)
    val y = dy / height.coerceAtLeast(1f)
    return when {
        abs(x) < TAP_LIMIT && abs(y) < TAP_LIMIT -> RingStroke.Tap
        abs(y) >= abs(x) -> if (y < 0) RingStroke.SwipeUp else RingStroke.SwipeDown
        else -> if (x < 0) RingStroke.SwipeLeft else RingStroke.SwipeRight
    }
}

private const val TAP_LIMIT = 0.1f

/** Follows the fake finger of a ring from touching down to lifting off and says what stroke it made. */
class RingStrokeTracker {
    private var startX = 0f
    private var startY = 0f
    private var down = false

    fun down(x: Float, y: Float) {
        startX = x
        startY = y
        down = true
    }

    /** The stroke that ends at ([x], [y]); null when none began, e.g. after a cancel. */
    fun up(x: Float, y: Float, width: Float, height: Float): RingStroke? {
        if (!down) return null
        down = false
        return ringStroke(x - startX, y - startY, width, height)
    }

    fun cancel() {
        down = false
    }
}
