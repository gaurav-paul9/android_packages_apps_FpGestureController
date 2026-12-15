package com.rmx1971.fpgesture.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rmx1971.fpgesture.data.DeviceContext
import com.rmx1971.fpgesture.data.FpGestureSettings
import com.rmx1971.fpgesture.data.GestureAction
import com.rmx1971.fpgesture.data.GestureType
import com.rmx1971.fpgesture.service.ServiceRuntimeStatus
import com.rmx1971.fpgesture.ui.InstalledAppInfo
import com.rmx1971.fpgesture.ui.components.ActionPickerDialog

@Composable
fun GesturesScreen(
    settings: FpGestureSettings,
    status: ServiceRuntimeStatus,
    installedApps: List<InstalledAppInfo>,
    onToggleMaster: (Boolean) -> Unit,
    onToggleSingleTap: (Boolean) -> Unit,
    onBindAction: (DeviceContext, GestureType, GestureAction) -> Unit,
) {
    val context = LocalContext.current
    var selectedContext by remember { mutableStateOf(DeviceContext.UNLOCKED) }
    var editingGesture by remember { mutableStateOf<GestureType?>(null) }

    val supportedGestures = remember { GestureType.entries.filter { it.supportedOnFpc1511 } }
    val unsupportedGestures = remember { GestureType.entries.filterNot { it.supportedOnFpc1511 } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (status.accessibilityConnected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    }
                ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = if (status.accessibilityConnected) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                                contentDescription = null,
                            )
                            Column {
                                Text(
                                    text = if (status.accessibilityConnected) "Accessibility Service Active" else "Accessibility Service Disabled",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = if (status.accessibilityConnected) {
                                        "Context: ${status.currentContext.displayName}${if (status.biometricUiPaused) " (Biometric paused)" else ""}"
                                    } else {
                                        "Enable service to intercept uinput-fpc touch events"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        Switch(
                            checked = settings.masterEnabled,
                            onCheckedChange = onToggleMaster,
                        )
                    }

                    if (!status.accessibilityConnected) {
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                context.startActivity(
                                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        ) {
                            Text("Open Accessibility Settings")
                        }
                    }

                    if (status.lastGesture != null || status.lastRawKeyEventInfo != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = buildString {
                                status.lastGesture?.let { append("Last: ${it.displayName} → ${status.lastActionLabel.orEmpty()}") }
                                status.lastRawKeyEventInfo?.let {
                                    if (isNotEmpty()) append(" | ")
                                    append(it)
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Context Profile",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DeviceContext.entries.forEach { ctx ->
                    FilterChip(
                        selected = selectedContext == ctx,
                        onClick = { selectedContext = ctx },
                        label = { Text(ctx.displayName) },
                    )
                }
            }
            if (selectedContext == DeviceContext.SCREEN_OFF && !settings.inputSource.enableRootEvdevScreenOff) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Tip: Enable Root/Privileged Evdev Monitor in Settings for Screen-Off gestures.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        items(supportedGestures, key = { it.name }) { gesture ->
            val currentAction = settings.contextBindings[selectedContext]?.get(gesture) ?: GestureAction()
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { editingGesture = gesture },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(gesture.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                            Text(
                                text = currentAction.summary(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (gesture == GestureType.SINGLE_TAP) {
                        Switch(
                            checked = settings.singleTapEnabled,
                            onCheckedChange = onToggleSingleTap,
                        )
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(Icons.Outlined.Info, contentDescription = null)
                    Column {
                        Text(
                            text = "RMX1971 Hardware Note (FPC1511)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "The Realme 5 Pro FPC1511 vendor HAL (uinput-fpc) reports touch down/up only and does not emit directional swipe events (${unsupportedGestures.joinToString { it.displayName }}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    editingGesture?.let { gesture ->
        val existing = settings.contextBindings[selectedContext]?.get(gesture) ?: GestureAction()
        ActionPickerDialog(
            title = "${selectedContext.displayName} • ${gesture.displayName}",
            initialAction = existing,
            installedApps = installedApps,
            onDismiss = { editingGesture = null },
            onConfirm = { newAction ->
                onBindAction(selectedContext, gesture, newAction)
                editingGesture = null
            },
        )
    }
}
