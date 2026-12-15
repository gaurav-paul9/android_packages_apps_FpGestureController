package com.rmx1971.fpgesture.engine

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.view.KeyEvent
import com.rmx1971.fpgesture.data.ActionType
import com.rmx1971.fpgesture.data.GestureAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ActionExecutor(
    private val context: Context,
    private val globalActionPerformer: (Int) -> Boolean,
) {
    private val tag = "ActionExecutor"
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val cameraManager = context.getSystemService(CameraManager::class.java)
    private val notificationManager = context.getSystemService(NotificationManager::class.java)

    @Volatile
    private var torchEnabled = false
    private var notificationsExpanded = false

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            torchEnabled = enabled
        }
    }

    init {
        runCatching {
            cameraManager?.registerTorchCallback(torchCallback, mainHandler)
        }
    }

    fun release() {
        runCatching {
            cameraManager?.unregisterTorchCallback(torchCallback)
        }
    }

    fun vibrate(durationMs: Long) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }
        vibrator?.vibrate(
            VibrationEffect.createOneShot(durationMs.coerceIn(5L, 150L), VibrationEffect.DEFAULT_AMPLITUDE)
        )
    }

    fun execute(action: GestureAction): Boolean = when (action.type) {
        ActionType.NONE -> false
        ActionType.TOGGLE_NOTIFICATIONS -> toggleNotifications()
        ActionType.EXPAND_QUICK_SETTINGS -> globalActionPerformer(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
        ActionType.NAV_BACK -> globalActionPerformer(AccessibilityService.GLOBAL_ACTION_BACK)
        ActionType.NAV_HOME -> globalActionPerformer(AccessibilityService.GLOBAL_ACTION_HOME)
        ActionType.NAV_RECENTS -> globalActionPerformer(AccessibilityService.GLOBAL_ACTION_RECENTS)
        ActionType.LOCK_SCREEN -> globalActionPerformer(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
        ActionType.TAKE_SCREENSHOT -> globalActionPerformer(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
        ActionType.TOGGLE_FLASHLIGHT -> toggleFlashlight()
        ActionType.MEDIA_PLAY_PAUSE -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        ActionType.MEDIA_NEXT -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        ActionType.MEDIA_PREVIOUS -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        ActionType.VOLUME_UP -> adjustVolume(AudioManager.ADJUST_RAISE)
        ActionType.VOLUME_DOWN -> adjustVolume(AudioManager.ADJUST_LOWER)
        ActionType.CYCLE_RINGER_MODE -> cycleRingerMode()
        ActionType.LAUNCH_APP -> launchApp(action.packageName)
        ActionType.CUSTOM_BROADCAST -> sendCustomBroadcast(action)
        ActionType.ROOT_SHELL_COMMAND -> runRootCommand(action.shellCommand)
    }

    private fun toggleNotifications(): Boolean {
        val ok = if (notificationsExpanded) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                globalActionPerformer(AccessibilityService.GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
            } else {
                collapseStatusBarReflectively()
            }
        } else {
            globalActionPerformer(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
        }
        if (ok) notificationsExpanded = !notificationsExpanded
        return ok
    }

    @SuppressLint("WrongConstant")
    private fun collapseStatusBarReflectively(): Boolean = runCatching {
        val sbService = context.getSystemService("statusbar") ?: return false
        val sbClass = Class.forName("android.app.StatusBarManager")
        sbClass.getMethod("collapsePanels").invoke(sbService)
        true
    }.getOrElse { false }

    private fun toggleFlashlight(): Boolean {
        val cm = cameraManager ?: return false
        return runCatching {
            val backCameraId = cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false

            cm.setTorchMode(backCameraId, !torchEnabled)
            true
        }.onFailure {
            Log.w(tag, "Failed to toggle flashlight", it)
        }.getOrDefault(false)
    }

    private fun sendMediaKey(keyCode: Int): Boolean {
        val am = audioManager ?: return false
        val now = SystemClock.uptimeMillis()
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        return true
    }

    private fun adjustVolume(direction: Int): Boolean {
        val am = audioManager ?: return false
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
        return true
    }

    private fun cycleRingerMode(): Boolean {
        val am = audioManager ?: return false
        val next = when (am.ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
            AudioManager.RINGER_MODE_VIBRATE -> {
                if (notificationManager?.isNotificationPolicyAccessGranted == true) {
                    AudioManager.RINGER_MODE_SILENT
                } else {
                    AudioManager.RINGER_MODE_NORMAL
                }
            }
            else -> AudioManager.RINGER_MODE_NORMAL
        }
        return runCatching {
            am.ringerMode = next
            true
        }.onFailure {
            Log.w(tag, "Failed to change ringer mode (DND access needed for silent)", it)
        }.getOrDefault(false)
    }

    private fun launchApp(packageName: String): Boolean {
        if (packageName.isBlank()) return false
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun sendCustomBroadcast(action: GestureAction): Boolean {
        if (action.broadcastAction.isBlank()) return false
        val intent = Intent(action.broadcastAction.trim()).apply {
            if (action.broadcastPackage.isNotBlank()) {
                setPackage(action.broadcastPackage.trim())
            }
            // Parse comma-separated key=value pairs if supplied
            action.broadcastExtras.split(",").mapNotNull { entry ->
                val idx = entry.indexOf('=')
                if (idx <= 0) null else entry.substring(0, idx).trim() to entry.substring(idx + 1).trim()
            }.forEach { (k, v) -> putExtra(k, v) }
        }
        return runCatching {
            context.sendBroadcast(intent)
            true
        }.getOrDefault(false)
    }

    private fun runRootCommand(command: String): Boolean {
        if (command.isBlank()) return false
        ioScope.launch {
            runCatching {
                val process = ProcessBuilder("su", "-c", command)
                    .redirectErrorStream(true)
                    .start()
                process.waitFor()
            }.onFailure {
                Log.w(tag, "Root command failed: $command", it)
            }
        }
        return true
    }
}
