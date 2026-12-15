package com.rmx1971.fpgesture.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.rmx1971.fpgesture.data.DeviceContext
import com.rmx1971.fpgesture.data.FpGestureSettings
import com.rmx1971.fpgesture.data.GestureType
import com.rmx1971.fpgesture.data.SettingsRepository
import com.rmx1971.fpgesture.engine.ActionExecutor
import com.rmx1971.fpgesture.engine.ContextRuleResolver
import com.rmx1971.fpgesture.engine.GestureRecognizerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class FpGestureAccessibilityService : AccessibilityService() {

    private val tag = "FpGestureA11y"
    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var repository: SettingsRepository
    private lateinit var executor: ActionExecutor
    private lateinit var powerManager: PowerManager
    private lateinit var keyguardManager: KeyguardManager

    @Volatile
    private var currentSettings = FpGestureSettings()
    @Volatile
    private var foregroundPackage: String? = null
    @Volatile
    private var biometricUiActive = false

    private val handlerScheduler = object : GestureRecognizerEngine.TimerScheduler {
        override fun schedule(delayMs: Long, task: () -> Unit): GestureRecognizerEngine.TimerHandle {
            val runnable = Runnable { task() }
            mainHandler.postDelayed(runnable, delayMs.coerceAtLeast(0L))
            return object : GestureRecognizerEngine.TimerHandle {
                override fun cancel() {
                    mainHandler.removeCallbacks(runnable)
                }
            }
        }
    }

    private val engine = GestureRecognizerEngine(handlerScheduler) { gesture ->
        onGestureRecognized(gesture)
    }

    private val evdevMonitor = EvdevInputMonitor(
        onTouchDown = { ts -> mainHandler.post { engine.onTouchDown(ts) } },
        onTouchUp = { ts -> mainHandler.post { engine.onTouchUp(ts) } },
        // Only handle raw evdev events when screen is off (InputDispatcher handles interactive screens)
        shouldProcessEvent = { !powerManager.isInteractive && currentSettings.masterEnabled },
    )

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_USER_PRESENT -> {
                    engine.pauseForDuration(
                        SystemClock.uptimeMillis(),
                        currentSettings.timing.unlockGraceMs,
                    )
                    updateContextStatus()
                }
                Intent.ACTION_SCREEN_OFF, Intent.ACTION_SCREEN_ON -> {
                    engine.reset()
                    updateContextStatus()
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        repository = SettingsRepository(applicationContext)
        executor = ActionExecutor(applicationContext) { action -> performGlobalAction(action) }
        powerManager = getSystemService(PowerManager::class.java)
        keyguardManager = getSystemService(KeyguardManager::class.java)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(screenReceiver, filter, RECEIVER_NOT_EXPORTED)

        ServiceStatusBus.update { it.copy(accessibilityConnected = true) }
        updateContextStatus()

        serviceScope.launch {
            repository.settingsFlow.collect { settings ->
                val prevInput = currentSettings.inputSource
                currentSettings = settings
                applyEngineConfig(settings)

                if (settings.keepAliveNotification) {
                    KeepAliveService.start(applicationContext)
                } else {
                    KeepAliveService.stop(applicationContext)
                }

                if (settings.inputSource.enableRootEvdevScreenOff &&
                    (!prevInput.enableRootEvdevScreenOff || prevInput.evdevNodePath != settings.inputSource.evdevNodePath)
                ) {
                    evdevMonitor.start(settings.inputSource.evdevNodePath)
                    ServiceStatusBus.update { it.copy(evdevActive = true) }
                } else if (!settings.inputSource.enableRootEvdevScreenOff) {
                    evdevMonitor.stop()
                    ServiceStatusBus.update { it.copy(evdevActive = false) }
                }
            }
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val settings = currentSettings
        if (!settings.masterEnabled) return false
        if (!matchesFingerprintInput(event, settings)) return false

        ServiceStatusBus.update {
            it.copy(
                lastRawKeyEventInfo = "key=${event.keyCode} action=${if (event.action == KeyEvent.ACTION_DOWN) "DOWN" else "UP"} dev=${InputDevice.getDevice(event.deviceId)?.name ?: "unknown"}",
                lastEventTimestampMs = System.currentTimeMillis(),
            )
        }

        if (event.repeatCount > 0) return true

        when (event.action) {
            KeyEvent.ACTION_DOWN -> engine.onTouchDown(event.eventTime)
            KeyEvent.ACTION_UP -> engine.onTouchUp(event.eventTime)
        }
        return true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString()
        val cls = event.className?.toString().orEmpty()

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && !pkg.isNullOrBlank()) {
            val isSystemOverlay = pkg == "com.android.systemui" &&
                (cls.contains("Biometric", ignoreCase = true) || cls.contains("AuthContainer", ignoreCase = true))
            val isEnroll = pkg == "com.android.settings" &&
                (cls.contains("Fingerprint", ignoreCase = true) || cls.contains("Biometric", ignoreCase = true))
            val bioActive = isSystemOverlay || isEnroll

            if (bioActive != biometricUiActive) {
                biometricUiActive = bioActive
                if (currentSettings.pauseDuringBiometricUi) {
                    engine.setExplicitPaused(bioActive)
                }
            }

            if (pkg != "com.android.systemui" && pkg != packageName) {
                foregroundPackage = pkg
            }
            updateContextStatus()
        }
    }

    override fun onInterrupt() {
        engine.reset()
    }

    override fun onDestroy() {
        super.onDestroy()
        runCatching { unregisterReceiver(screenReceiver) }
        evdevMonitor.stop()
        engine.reset()
        if (::executor.isInitialized) executor.release()
        serviceScope.cancel()
        ServiceStatusBus.update {
            it.copy(accessibilityConnected = false, evdevActive = false)
        }
    }

    private fun applyEngineConfig(settings: FpGestureSettings) {
        val hasTripleBinding = settings.contextBindings.values.any { map ->
            map[GestureType.TRIPLE_TAP]?.let { it.type.name != "NONE" } == true
        } || settings.appOverrides.any { rule ->
            rule.enabled && rule.bindings[GestureType.TRIPLE_TAP]?.let { it.type.name != "NONE" } == true
        }

        engine.configure(
            timing = settings.timing,
            singleTapEnabled = settings.singleTapEnabled,
            tripleTapEnabled = hasTripleBinding,
        )
        engine.setExplicitPaused(
            !settings.masterEnabled || (settings.pauseDuringBiometricUi && biometricUiActive)
        )
    }

    private fun matchesFingerprintInput(event: KeyEvent, settings: FpGestureSettings): Boolean {
        val cfg = settings.inputSource
        val codeMatches = event.keyCode == cfg.targetKeyCode ||
            (cfg.acceptFallbackCameraKey && event.keyCode == KeyEvent.KEYCODE_CAMERA)
        if (!codeMatches) return false

        val filter = cfg.inputDeviceNameFilter.trim()
        if (filter.isEmpty()) return true
        val devName = InputDevice.getDevice(event.deviceId)?.name.orEmpty()
        return devName.contains(filter, ignoreCase = true)
    }

    private fun onGestureRecognized(gesture: GestureType) {
        val settings = currentSettings
        val interactive = powerManager.isInteractive
        val keyguardLocked = keyguardManager.isKeyguardLocked

        val action = ContextRuleResolver.resolveAction(
            settings = settings,
            gesture = gesture,
            isInteractive = interactive,
            isKeyguardLocked = keyguardLocked,
            foregroundPackage = foregroundPackage,
        )

        Log.d(tag, "Gesture=$gesture pkg=$foregroundPackage interactive=$interactive locked=$keyguardLocked -> ${action?.summary()}")

        if (action != null) {
            if (settings.vibrateOnTrigger) {
                executor.vibrate(settings.vibrationDurationMs)
            }
            executor.execute(action)
        }

        ServiceStatusBus.update {
            it.copy(
                lastGesture = gesture,
                lastActionLabel = action?.summary() ?: "Unbound",
                lastEventTimestampMs = System.currentTimeMillis(),
            )
        }
    }

    private fun updateContextStatus() {
        val ctx = when {
            !powerManager.isInteractive -> DeviceContext.SCREEN_OFF
            keyguardManager.isKeyguardLocked -> DeviceContext.LOCK_SCREEN
            else -> DeviceContext.UNLOCKED
        }
        ServiceStatusBus.update {
            it.copy(
                currentContext = ctx,
                foregroundPackage = foregroundPackage,
                biometricUiPaused = currentSettings.pauseDuringBiometricUi && biometricUiActive,
            )
        }
    }
}
