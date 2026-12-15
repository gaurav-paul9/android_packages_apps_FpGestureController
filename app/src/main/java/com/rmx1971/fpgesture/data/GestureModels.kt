package com.rmx1971.fpgesture.data

import kotlinx.serialization.Serializable

@Serializable
enum class GestureType(val displayName: String, val supportedOnFpc1511: Boolean) {
    SINGLE_TAP("Single Tap", true),
    DOUBLE_TAP("Double Tap", true),
    TRIPLE_TAP("Triple Tap", true),
    LONG_PRESS("Long Press", true),
    // FPC1511 uinput-fpc nav_loop only emits touch down/up (scancode 212); swipes stay disabled unless driver updated.
    SWIPE_UP("Swipe Up", false),
    SWIPE_DOWN("Swipe Down", false),
    SWIPE_LEFT("Swipe Left", false),
    SWIPE_RIGHT("Swipe Right", false),
}

@Serializable
enum class DeviceContext(val displayName: String) {
    UNLOCKED("Screen Unlocked"),
    LOCK_SCREEN("Lock Screen"),
    SCREEN_OFF("Screen Off"),
}

@Serializable
enum class ActionType(val displayName: String, val category: ActionCategory) {
    NONE("None (Disabled)", ActionCategory.GENERAL),
    TOGGLE_NOTIFICATIONS("Expand / Collapse Notifications", ActionCategory.PANEL),
    EXPAND_QUICK_SETTINGS("Expand Quick Settings", ActionCategory.PANEL),
    NAV_BACK("Back", ActionCategory.NAVIGATION),
    NAV_HOME("Home", ActionCategory.NAVIGATION),
    NAV_RECENTS("Recents", ActionCategory.NAVIGATION),
    LOCK_SCREEN("Lock Screen", ActionCategory.NAVIGATION),
    TAKE_SCREENSHOT("Screenshot", ActionCategory.NAVIGATION),
    TOGGLE_FLASHLIGHT("Toggle Flashlight", ActionCategory.HARDWARE),
    MEDIA_PLAY_PAUSE("Media Play / Pause", ActionCategory.HARDWARE),
    MEDIA_NEXT("Next Track", ActionCategory.HARDWARE),
    MEDIA_PREVIOUS("Previous Track", ActionCategory.HARDWARE),
    VOLUME_UP("Volume Up", ActionCategory.HARDWARE),
    VOLUME_DOWN("Volume Down", ActionCategory.HARDWARE),
    CYCLE_RINGER_MODE("Cycle Ringer (Sound / Vibrate / Silent)", ActionCategory.HARDWARE),
    LAUNCH_APP("Launch App", ActionCategory.SHORTCUT),
    CUSTOM_BROADCAST("Send Custom Broadcast", ActionCategory.POWER_USER),
    ROOT_SHELL_COMMAND("Run Root Shell Command", ActionCategory.POWER_USER),
}

@Serializable
enum class ActionCategory(val label: String) {
    GENERAL("General"),
    PANEL("Panels"),
    NAVIGATION("System Navigation"),
    HARDWARE("Hardware & Media"),
    SHORTCUT("App Shortcut"),
    POWER_USER("Power User"),
}

@Serializable
data class GestureAction(
    val type: ActionType = ActionType.NONE,
    val packageName: String = "",
    val broadcastAction: String = "",
    val broadcastPackage: String = "",
    val broadcastExtras: String = "",
    val shellCommand: String = "",
) {
    fun summary(): String = when (type) {
        ActionType.LAUNCH_APP -> if (packageName.isNotBlank()) "Launch $packageName" else type.displayName
        ActionType.CUSTOM_BROADCAST -> if (broadcastAction.isNotBlank()) "Broadcast: $broadcastAction" else type.displayName
        ActionType.ROOT_SHELL_COMMAND -> if (shellCommand.isNotBlank()) "Shell: $shellCommand" else type.displayName
        else -> type.displayName
    }
}

@Serializable
data class AppOverrideRule(
    val packageName: String,
    val appLabel: String,
    val enabled: Boolean = true,
    val bindings: Map<GestureType, GestureAction> = emptyMap(),
)

@Serializable
data class TimingConfig(
    val debounceMs: Long = 45L,
    val tapWindowMs: Long = 280L,
    val longPressMs: Long = 480L,
    val unlockGraceMs: Long = 650L,
)

@Serializable
data class InputSourceConfig(
    val inputDeviceNameFilter: String = "uinput-fpc",
    val targetKeyCode: Int = 326, // KeyEvent.KEYCODE_F13
    val acceptFallbackCameraKey: Boolean = true, // KeyEvent.KEYCODE_CAMERA if uinput-fpc.kl isn't installed
    val evdevNodePath: String = "/dev/input/event6",
    val enableRootEvdevScreenOff: Boolean = false,
)

@Serializable
data class FpGestureSettings(
    val masterEnabled: Boolean = true,
    val singleTapEnabled: Boolean = false,
    val vibrateOnTrigger: Boolean = true,
    val vibrationDurationMs: Long = 25L,
    val pauseDuringBiometricUi: Boolean = true,
    val keepAliveNotification: Boolean = false,
    val timing: TimingConfig = TimingConfig(),
    val inputSource: InputSourceConfig = InputSourceConfig(),
    val contextBindings: Map<DeviceContext, Map<GestureType, GestureAction>> = defaultContextBindings(),
    val appOverrides: List<AppOverrideRule> = emptyList(),
) {
    companion object {
        fun defaultContextBindings(): Map<DeviceContext, Map<GestureType, GestureAction>> = mapOf(
            DeviceContext.UNLOCKED to mapOf(
                GestureType.DOUBLE_TAP to GestureAction(ActionType.TOGGLE_NOTIFICATIONS),
                GestureType.TRIPLE_TAP to GestureAction(ActionType.TAKE_SCREENSHOT),
                GestureType.LONG_PRESS to GestureAction(ActionType.TOGGLE_FLASHLIGHT),
            ),
            DeviceContext.LOCK_SCREEN to mapOf(
                GestureType.DOUBLE_TAP to GestureAction(ActionType.MEDIA_PLAY_PAUSE),
                GestureType.LONG_PRESS to GestureAction(ActionType.TOGGLE_FLASHLIGHT),
            ),
            DeviceContext.SCREEN_OFF to mapOf(
                GestureType.DOUBLE_TAP to GestureAction(ActionType.TOGGLE_FLASHLIGHT),
                GestureType.LONG_PRESS to GestureAction(ActionType.MEDIA_PLAY_PAUSE),
            ),
        )
    }
}
