package com.rmx1971.fpgesture.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rmx1971.fpgesture.data.FpGestureSettings
import com.rmx1971.fpgesture.data.InputSourceConfig
import com.rmx1971.fpgesture.data.TimingConfig
import kotlin.math.roundToLong

@Composable
fun SettingsScreen(
    settings: FpGestureSettings,
    onToggleVibrate: (Boolean) -> Unit,
    onTogglePauseBio: (Boolean) -> Unit,
    onToggleKeepAlive: (Boolean) -> Unit,
    onUpdateTiming: ((TimingConfig) -> TimingConfig) -> Unit,
    onUpdateInputSource: ((InputSourceConfig) -> InputSourceConfig) -> Unit,
    onResetDefaults: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Gesture Timing Thresholds", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))

                    TimingSlider(
                        label = "Capacitive Debounce",
                        valueMs = settings.timing.debounceMs,
                        range = 10f..150f,
                        onChange = { v -> onUpdateTiming { it.copy(debounceMs = v) } },
                    )
                    TimingSlider(
                        label = "Multi-Tap Window",
                        valueMs = settings.timing.tapWindowMs,
                        range = 150f..600f,
                        onChange = { v -> onUpdateTiming { it.copy(tapWindowMs = v) } },
                    )
                    TimingSlider(
                        label = "Long Press Hold Duration",
                        valueMs = settings.timing.longPressMs,
                        range = 250f..1200f,
                        onChange = { v -> onUpdateTiming { it.copy(longPressMs = v) } },
                    )
                    TimingSlider(
                        label = "Post-Unlock Cooldown",
                        valueMs = settings.timing.unlockGraceMs,
                        range = 0f..1500f,
                        onChange = { v -> onUpdateTiming { it.copy(unlockGraceMs = v) } },
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Behavior & Reliability", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)

                    ToggleRow(
                        title = "Haptic feedback on trigger",
                        subtitle = "Short vibration when a gesture fires",
                        checked = settings.vibrateOnTrigger,
                        onCheckedChange = onToggleVibrate,
                    )
                    ToggleRow(
                        title = "Pause during Biometric prompts",
                        subtitle = "Suppresses gestures when BiometricPrompt or fingerprint enrollment UI is open",
                        checked = settings.pauseDuringBiometricUi,
                        onCheckedChange = onTogglePauseBio,
                    )
                    ToggleRow(
                        title = "Foreground Keep-Alive notification",
                        subtitle = "Optional persistent notification to avoid LMK eviction",
                        checked = settings.keepAliveNotification,
                        onCheckedChange = onToggleKeepAlive,
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("RMX1971 Input Source & Screen-Off Bridge", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)

                    OutlinedTextField(
                        value = settings.inputSource.inputDeviceNameFilter,
                        onValueChange = { v -> onUpdateInputSource { it.copy(inputDeviceNameFilter = v) } },
                        label = { Text("Input device name filter") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = settings.inputSource.targetKeyCode.toString(),
                        onValueChange = { v ->
                            v.toIntOrNull()?.let { code ->
                                onUpdateInputSource { it.copy(targetKeyCode = code) }
                            }
                        },
                        label = { Text("Primary Android KeyCode (F13 = 326)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    ToggleRow(
                        title = "Also accept KEYCODE_CAMERA (27)",
                        subtitle = "Fallback if uinput-fpc.kl isn't installed yet",
                        checked = settings.inputSource.acceptFallbackCameraKey,
                        onCheckedChange = { v -> onUpdateInputSource { it.copy(acceptFallbackCameraKey = v) } },
                    )

                    ToggleRow(
                        title = "Root / Privileged Evdev Screen-Off Monitor",
                        subtitle = "Reads ${settings.inputSource.evdevNodePath} via su/input-group when display is off",
                        checked = settings.inputSource.enableRootEvdevScreenOff,
                        onCheckedChange = { v -> onUpdateInputSource { it.copy(enableRootEvdevScreenOff = v) } },
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onResetDefaults,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Reset All Settings & Bindings to Defaults")
            }
        }
    }
}

@Composable
private fun TimingSlider(
    label: String,
    valueMs: Long,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Long) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text("${valueMs} ms", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = valueMs.toFloat().coerceIn(range.start, range.endInclusive),
            onValueChange = { onChange((it / 5f).roundToLong() * 5L) },
            valueRange = range,
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
