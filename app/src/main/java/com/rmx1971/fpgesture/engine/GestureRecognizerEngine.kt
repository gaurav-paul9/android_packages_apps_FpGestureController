package com.rmx1971.fpgesture.engine

import com.rmx1971.fpgesture.data.GestureType
import com.rmx1971.fpgesture.data.TimingConfig

/**
 * Pure state machine that turns raw capacitive touch DOWN/UP events into
 * single tap, double tap, triple tap, and long press gestures with configurable
 * debounce, tap-window timeout, and hold-duration thresholds.
 */
class GestureRecognizerEngine(
    private val scheduler: TimerScheduler,
    private val onGesture: (GestureType) -> Unit,
) {
    interface TimerHandle {
        fun cancel()
    }

    interface TimerScheduler {
        fun schedule(delayMs: Long, task: () -> Unit): TimerHandle
    }

    private var timing = TimingConfig()
    private var singleTapEnabled = false
    private var tripleTapEnabled = true
    private var pausedUntilMs = 0L
    private var explicitlyPaused = false

    private var isFingerDown = false
    private var downTimeMs = 0L
    private var lastUpTimeMs = Long.MIN_VALUE / 2
    private var tapCount = 0
    private var longPressFiredForCurrentTouch = false

    private var longPressTimer: TimerHandle? = null
    private var tapWindowTimer: TimerHandle? = null

    fun configure(
        timing: TimingConfig,
        singleTapEnabled: Boolean,
        tripleTapEnabled: Boolean,
    ) {
        this.timing = timing
        this.singleTapEnabled = singleTapEnabled
        this.tripleTapEnabled = tripleTapEnabled
    }

    fun setExplicitPaused(paused: Boolean) {
        if (explicitlyPaused != paused) {
            explicitlyPaused = paused
            if (paused) reset()
        }
    }

    fun pauseForDuration(nowMs: Long, durationMs: Long) {
        val target = nowMs + durationMs.coerceAtLeast(0L)
        if (target > pausedUntilMs) {
            pausedUntilMs = target
        }
        reset()
    }

    fun onTouchDown(timestampMs: Long) {
        if (isPaused(timestampMs) || isFingerDown) return
        if (timestampMs - lastUpTimeMs < timing.debounceMs) return

        isFingerDown = true
        downTimeMs = timestampMs
        longPressFiredForCurrentTouch = false

        tapWindowTimer?.cancel()
        tapWindowTimer = null

        longPressTimer?.cancel()
        longPressTimer = scheduler.schedule(timing.longPressMs) {
            if (!isFingerDown || longPressFiredForCurrentTouch || isPaused(timestampMs + timing.longPressMs)) {
                return@schedule
            }
            longPressFiredForCurrentTouch = true
            tapCount = 0
            tapWindowTimer?.cancel()
            tapWindowTimer = null
            onGesture(GestureType.LONG_PRESS)
        }
    }

    fun onTouchUp(timestampMs: Long) {
        if (!isFingerDown) return
        isFingerDown = false
        lastUpTimeMs = timestampMs

        longPressTimer?.cancel()
        longPressTimer = null

        if (isPaused(timestampMs) || longPressFiredForCurrentTouch) {
            longPressFiredForCurrentTouch = false
            return
        }

        val heldMs = (timestampMs - downTimeMs).coerceAtLeast(0L)
        if (heldMs >= timing.longPressMs) {
            tapCount = 0
            onGesture(GestureType.LONG_PRESS)
            return
        }

        tapCount += 1
        when {
            tapCount >= 3 && tripleTapEnabled -> {
                tapCount = 0
                tapWindowTimer?.cancel()
                tapWindowTimer = null
                onGesture(GestureType.TRIPLE_TAP)
            }
            tapCount == 2 && !tripleTapEnabled -> {
                tapCount = 0
                tapWindowTimer?.cancel()
                tapWindowTimer = null
                onGesture(GestureType.DOUBLE_TAP)
            }
            else -> {
                tapWindowTimer?.cancel()
                tapWindowTimer = scheduler.schedule(timing.tapWindowMs) {
                    val pending = tapCount
                    tapCount = 0
                    tapWindowTimer = null
                    when (pending) {
                        1 -> if (singleTapEnabled) onGesture(GestureType.SINGLE_TAP)
                        2 -> onGesture(GestureType.DOUBLE_TAP)
                        3 -> onGesture(GestureType.TRIPLE_TAP)
                    }
                }
            }
        }
    }

    fun onDirectGesture(gesture: GestureType, timestampMs: Long) {
        if (isPaused(timestampMs)) return
        reset()
        onGesture(gesture)
    }

    fun reset() {
        isFingerDown = false
        longPressFiredForCurrentTouch = false
        tapCount = 0
        longPressTimer?.cancel()
        longPressTimer = null
        tapWindowTimer?.cancel()
        tapWindowTimer = null
    }

    private fun isPaused(nowMs: Long): Boolean = explicitlyPaused || nowMs < pausedUntilMs
}
