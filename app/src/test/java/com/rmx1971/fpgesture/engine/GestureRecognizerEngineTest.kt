package com.rmx1971.fpgesture.engine

import com.rmx1971.fpgesture.data.GestureType
import com.rmx1971.fpgesture.data.TimingConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class GestureRecognizerEngineTest {

    private class FakeScheduler : GestureRecognizerEngine.TimerScheduler {
        data class Entry(val runAt: Long, val task: () -> Unit, var cancelled: Boolean = false)

        var nowMs = 0L
        private val queue = mutableListOf<Entry>()

        override fun schedule(delayMs: Long, task: () -> Unit): GestureRecognizerEngine.TimerHandle {
            val entry = Entry(nowMs + delayMs, task)
            queue.add(entry)
            return object : GestureRecognizerEngine.TimerHandle {
                override fun cancel() {
                    entry.cancelled = true
                }
            }
        }

        fun advanceTo(targetMs: Long) {
            while (true) {
                val next = queue.filter { !it.cancelled && it.runAt <= targetMs }.minByOrNull { it.runAt } ?: break
                nowMs = next.runAt
                next.cancelled = true
                next.task()
            }
            nowMs = targetMs
        }
    }

    private fun tap(engine: GestureRecognizerEngine, scheduler: FakeScheduler, holdMs: Long = 60L) {
        engine.onTouchDown(scheduler.nowMs)
        scheduler.advanceTo(scheduler.nowMs + holdMs)
        engine.onTouchUp(scheduler.nowMs)
    }

    @Test
    fun singleTapIgnoredWhenDisabled_firesWhenEnabled() {
        val scheduler = FakeScheduler()
        val fired = mutableListOf<GestureType>()
        val engine = GestureRecognizerEngine(scheduler) { fired.add(it) }
        engine.configure(TimingConfig(debounceMs = 40, tapWindowMs = 250, longPressMs = 450), singleTapEnabled = false, tripleTapEnabled = true)

        scheduler.advanceTo(1000)
        tap(engine, scheduler)
        scheduler.advanceTo(1400)
        assertEquals(emptyList<GestureType>(), fired)

        engine.configure(TimingConfig(debounceMs = 40, tapWindowMs = 250, longPressMs = 450), singleTapEnabled = true, tripleTapEnabled = true)
        tap(engine, scheduler)
        scheduler.advanceTo(2000)
        assertEquals(listOf(GestureType.SINGLE_TAP), fired)
    }

    @Test
    fun doubleTapAndTripleTapRecognized() {
        val scheduler = FakeScheduler()
        val fired = mutableListOf<GestureType>()
        val engine = GestureRecognizerEngine(scheduler) { fired.add(it) }
        engine.configure(TimingConfig(debounceMs = 40, tapWindowMs = 250, longPressMs = 450), singleTapEnabled = false, tripleTapEnabled = true)

        scheduler.advanceTo(1000)
        tap(engine, scheduler)
        scheduler.advanceTo(scheduler.nowMs + 80)
        tap(engine, scheduler)
        scheduler.advanceTo(scheduler.nowMs + 300)
        assertEquals(listOf(GestureType.DOUBLE_TAP), fired)

        fired.clear()
        tap(engine, scheduler)
        scheduler.advanceTo(scheduler.nowMs + 70)
        tap(engine, scheduler)
        scheduler.advanceTo(scheduler.nowMs + 70)
        tap(engine, scheduler)
        // Triple tap fires immediately without waiting for tapWindowMs
        assertEquals(listOf(GestureType.TRIPLE_TAP), fired)
    }

    @Test
    fun longPressFiresAtThresholdAndDoesNotCountAsTapOnRelease() {
        val scheduler = FakeScheduler()
        val fired = mutableListOf<GestureType>()
        val engine = GestureRecognizerEngine(scheduler) { fired.add(it) }
        engine.configure(TimingConfig(debounceMs = 40, tapWindowMs = 250, longPressMs = 450), singleTapEnabled = true, tripleTapEnabled = true)

        scheduler.advanceTo(1000)
        engine.onTouchDown(1000)
        scheduler.advanceTo(1460)
        assertEquals(listOf(GestureType.LONG_PRESS), fired)

        engine.onTouchUp(1600)
        scheduler.advanceTo(2200)
        assertEquals(listOf(GestureType.LONG_PRESS), fired)
    }

    @Test
    fun debounceRejectsCapacitiveBounce() {
        val scheduler = FakeScheduler()
        val fired = mutableListOf<GestureType>()
        val engine = GestureRecognizerEngine(scheduler) { fired.add(it) }
        engine.configure(TimingConfig(debounceMs = 50, tapWindowMs = 250, longPressMs = 450), singleTapEnabled = false, tripleTapEnabled = true)

        scheduler.advanceTo(1000)
        tap(engine, scheduler)
        // Bounce within 20ms of touch up should be ignored
        scheduler.advanceTo(scheduler.nowMs + 20)
        tap(engine, scheduler)
        scheduler.advanceTo(scheduler.nowMs + 400)
        assertEquals(emptyList<GestureType>(), fired)
    }

    @Test
    fun unlockCooldownSuppressesTouchRightAfterUnlock() {
        val scheduler = FakeScheduler()
        val fired = mutableListOf<GestureType>()
        val engine = GestureRecognizerEngine(scheduler) { fired.add(it) }
        engine.configure(TimingConfig(debounceMs = 40, tapWindowMs = 250, longPressMs = 450, unlockGraceMs = 600), singleTapEnabled = true, tripleTapEnabled = true)

        scheduler.advanceTo(1000)
        engine.pauseForDuration(nowMs = 1000, durationMs = 600)
        scheduler.advanceTo(1200)
        tap(engine, scheduler)
        scheduler.advanceTo(1550)
        assertEquals(emptyList<GestureType>(), fired)

        scheduler.advanceTo(1700)
        tap(engine, scheduler)
        scheduler.advanceTo(2100)
        assertEquals(listOf(GestureType.SINGLE_TAP), fired)
    }
}
