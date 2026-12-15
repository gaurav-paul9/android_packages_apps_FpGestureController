package com.rmx1971.fpgesture.service

import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.DataInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Optional privileged/root evdev reader for /dev/input/event6 ("uinput-fpc").
 * Needed only for Screen-Off gestures because Android's InputDispatcher does not
 * deliver non-WAKE key events to AccessibilityService when the display is off.
 *
 * On 64-bit Linux (aarch64 Realme 5 Pro), struct input_event is 24 bytes:
 *   int64 tv_sec (8B) | int64 tv_usec (8B) | uint16 type (2B) | uint16 code (2B) | int32 value (4B)
 */
class EvdevInputMonitor(
    private val onTouchDown: (timestampMs: Long) -> Unit,
    private val onTouchUp: (timestampMs: Long) -> Unit,
    private val shouldProcessEvent: () -> Boolean,
) {
    private val tag = "EvdevInputMonitor"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var readerJob: Job? = null
    private var activeProcess: Process? = null

    fun start(nodePath: String, targetRawScanCodes: Set<Int> = setOf(212, 172)) {
        stop()
        readerJob = scope.launch {
            runCatching {
                // Use direct read if app runs with input-group/SELinux privs, otherwise su
                val stream = tryOpenDirect(nodePath) ?: openViaSu(nodePath) ?: return@launch
                val dis = DataInputStream(stream)
                val raw = ByteArray(24)
                val buf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)

                while (isActive) {
                    dis.readFully(raw)
                    buf.rewind()
                    buf.getLong() // tv_sec
                    buf.getLong() // tv_usec
                    val type = buf.getShort().toInt() and 0xFFFF
                    val code = buf.getShort().toInt() and 0xFFFF
                    val value = buf.getInt()

                    if (type == EV_KEY && code in targetRawScanCodes && shouldProcessEvent()) {
                        val now = SystemClock.uptimeMillis()
                        when (value) {
                            1 -> onTouchDown(now)
                            0 -> onTouchUp(now)
                        }
                    }
                }
            }.onFailure {
                if (isActive) Log.w(tag, "Evdev monitor stopped for $nodePath", it)
            }
        }
    }

    fun stop() {
        readerJob?.cancel()
        readerJob = null
        runCatching { activeProcess?.destroy() }
        activeProcess = null
    }

    private fun tryOpenDirect(nodePath: String) = runCatching {
        java.io.FileInputStream(nodePath)
    }.getOrNull()

    private fun openViaSu(nodePath: String) = runCatching {
        val process = ProcessBuilder("su", "-c", "cat $nodePath").start()
        activeProcess = process
        process.inputStream
    }.onFailure {
        Log.w(tag, "Unable to open $nodePath via su", it)
    }.getOrNull()

    companion object {
        private const val EV_KEY = 1
    }
}
