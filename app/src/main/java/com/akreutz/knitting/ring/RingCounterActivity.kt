package com.akreutz.knitting.ring

import android.app.Application
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.GestureDetector
import android.view.InputDevice
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.getSystemService
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.akreutz.knitting.R
import com.akreutz.knitting.data.CurrentCounter
import com.akreutz.knitting.data.DataContainer
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.Tap
import com.akreutz.knitting.data.isDone
import com.akreutz.knitting.data.progressTarget
import com.akreutz.knitting.data.nextShaping
import com.akreutz.knitting.data.usesShapingRounds
import com.akreutz.knitting.ui.projects.instruction
import com.akreutz.knitting.ui.projects.amountText
import com.akreutz.knitting.ui.projects.formatCm
import com.akreutz.knitting.ui.projects.unitRes
import com.akreutz.knitting.ui.theme.KnittingTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * A black screen for counting with a Bluetooth scroll ring while the phone lies next to the knitting: Up counts the
 * current step up, Down counts it back, Middle shows the count for a moment. The screen stays on, as the ring's fake
 * touches only reach an app on screen, but black, which an OLED display shows at next to no power.
 *
 * Touches from the phone's own screen do nothing but a double-tap, which shows the count; Back leaves.
 */
class RingCounterActivity : AppCompatActivity() {
    private val model: RingCounterViewModel by viewModels()
    private val ring = RingStrokeTracker()
    private lateinit var doubleTap: GestureDetector

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        doubleTap = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                model.show()
                return true
            }
        })
        setContent {
            KnittingTheme {
                val counter by model.current.collectAsState()
                val shown by model.shown.collectAsState()
                RingCounterScreen(counter, shown)
            }
        }
    }

    /** Every touch is handled here, before the screen sees it, so neither the ring nor a finger can press anything. */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.isFromRing()) onRingTouch(event) else doubleTap.onTouchEvent(event)
        return true
    }

    /** Follows a fake finger of the ring and acts on its stroke once it lifts off. */
    private fun onRingTouch(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> ring.down(event.rawX, event.rawY)
            MotionEvent.ACTION_CANCEL -> ring.cancel()
            MotionEvent.ACTION_UP -> {
                val root = window.decorView
                // Worn on the finger, the ZL-03's Up button moves its fake finger down the screen, and Down moves it up.
                when (ring.up(event.rawX, event.rawY, root.width.toFloat(), root.height.toFloat())) {
                    RingStroke.SwipeDown -> tap(1)
                    RingStroke.SwipeUp -> tap(-1)
                    RingStroke.Tap -> model.show()
                    RingStroke.SwipeLeft, RingStroke.SwipeRight, null -> Unit
                }
            }
        }
    }

    private fun tap(delta: Int) = model.tap(delta) { result ->
        when (result) {
            Tap.Counted -> buzz(80)
            Tap.FinishedStep -> buzz(400)
            Tap.Nothing -> Unit
        }
    }

    @Suppress("DEPRECATION")
    private fun buzz(millis: Long) {
        val vibrator = getSystemService<Vibrator>() ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(millis, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            vibrator.vibrate(millis)
        }
    }
}

/**
 * Whether a touch comes from a ring rather than the phone's own screen: any input device that is paired or plugged in
 * counts as one. The ZL-03's touches come as a stylus. Android only tells external devices apart from 10 on; before that there is no ring.
 */
private fun MotionEvent.isFromRing(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && InputDevice.getDevice(deviceId)?.isExternal == true

class RingCounterViewModel(application: Application) : AndroidViewModel(application) {
    private val counters = DataContainer.get(application).counters

    val current: StateFlow<CurrentCounter?> =
        counters.current.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _shown = MutableStateFlow(false)

    /** Whether the count is shown right now; it is, for a moment, after every press. */
    val shown: StateFlow<Boolean> = _shown.asStateFlow()
    private var hide: Job? = null

    /** Counts the current step one tap in direction [delta], shows the result and reports what the tap did. */
    fun tap(delta: Int, done: (Tap) -> Unit) {
        viewModelScope.launch {
            done(counters.tapCurrent(delta))
            show()
        }
    }

    fun show() {
        _shown.value = true
        hide?.cancel()
        hide = viewModelScope.launch {
            delay(SHOW_MILLIS)
            _shown.value = false
        }
    }

    private companion object {
        const val SHOW_MILLIS = 2000L
    }
}

private val Dim = ComposeColor(0xFF8A8A8A)
private val Dimmer = ComposeColor(0xFF5C5C5C)

@Composable
private fun RingCounterScreen(counter: CurrentCounter?, shown: Boolean) {
    Box(Modifier.fillMaxSize().background(ComposeColor.Black)) {
        AnimatedVisibility(
            visible = shown,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(600)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(32.dp),
            ) {
                if (counter == null) {
                    Text(stringResource(R.string.ring_nothing_to_count), color = Dim, fontSize = 20.sp)
                } else {
                    Readout(counter)
                }
            }
        }
    }
}

/** The step and its count as the watch shows them: rows (or rounds) as the big number where the step counts them. */
@Composable
private fun Readout(counter: CurrentCounter) {
    val tracked = counter.step
    val step = tracked.step
    val target = step.progressTarget() ?: 0
    val title = listOfNotNull(counter.project.name, counter.partLabel).joinToString(" · ")
    Text(title, color = Dimmer, fontSize = 16.sp, textAlign = TextAlign.Center)
    Text(step.name, color = Dim, fontSize = 22.sp, textAlign = TextAlign.Center)

    val byRows = step.type == StepType.Pattern && !step.trackInCm && step.patternRows != null
    val byRounds = step.usesShapingRounds() && step.shapingInterval != null
    val progressText = when {
        step.unitRes() == null -> stringResource(if (tracked.isDone()) R.string.step_done else R.string.ring_not_done)
        else -> stringResource(
            R.string.step_progress,
            if (step.trackInCm) formatCm(tracked.progress) else tracked.progress.toString(),
            step.amountText(target),
        )
    }
    val big = when {
        byRows -> tracked.patternRow.toString()
        // Rounds are numbered from 1, like "Round 2 of 4" on the card.
        byRounds -> (tracked.patternRow + 1).toString()
        step.unitRes() == null -> null
        step.trackInCm -> formatCm(tracked.progress)
        else -> tracked.progress.toString()
    }
    if (big != null) Text(big, color = Dim, fontSize = 96.sp)
    when {
        byRows -> {
            val rows = step.patternRows ?: 0
            Text(pluralStringResource(R.plurals.pattern_row_progress, rows, tracked.patternRow, rows), color = Dim, fontSize = 20.sp)
            Text(progressText, color = Dimmer, fontSize = 18.sp)
        }
        byRounds -> {
            Text(stringResource(R.string.shaping_round_progress, tracked.patternRow + 1, step.shapingInterval ?: 0), color = Dim, fontSize = 20.sp)
            Text(progressText, color = Dimmer, fontSize = 18.sp)
        }
        else -> {
            tracked.nextShaping()?.let {
                Text(it.instruction(step.type), color = Dim, fontSize = 20.sp, textAlign = TextAlign.Center)
            }
            Text(progressText, color = Dim, fontSize = 20.sp)
        }
    }
}
