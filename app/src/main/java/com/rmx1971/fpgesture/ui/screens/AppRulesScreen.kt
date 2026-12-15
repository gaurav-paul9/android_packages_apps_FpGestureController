package com.rmx1971.fpgesture.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rmx1971.fpgesture.data.AppOverrideRule
import com.rmx1971.fpgesture.data.FpGestureSettings
import com.rmx1971.fpgesture.data.GestureAction
import com.rmx1971.fpgesture.data.GestureType
import com.rmx1971.fpgesture.ui.InstalledAppInfo
import com.rmx1971.fpgesture.ui.components.ActionPickerDialog

@Composable
fun AppRulesScreen(
    settings: FpGestureSettings,
    installedApps: List<InstalledAppInfo>,
    onSaveRule: (AppOverrideRule) -> Unit,
    onDeleteRule: (String) -> Unit,
) {
    var showAddAppDialog by remember { mutableStateOf(false) }
    var editingTarget by remember { mutableStateOf<Pair<AppOverrideRule, GestureType>?>(null) }
    val supportedGestures = remember { GestureType.entries.filter { it.supportedOnFpc1511 } }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddAppDialog = true }) {
                Icon(Icons.Outlined.Add, contentDescription = "Add App Override")
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (settings.appOverrides.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("No Per-App Overrides", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Tap + to customize fingerprint gestures when a specific app is in the foreground (e.g., Next/Previous track in Spotify or Volume in YouTube).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            items(settings.appOverrides, key = { it.packageName }) { rule ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rule.appLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(rule.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(
                                    checked = rule.enabled,
                                    onCheckedChange = { onSaveRule(rule.copy(enabled = it)) },
                                )
                                IconButton(onClick = { onDeleteRule(rule.packageName) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete")
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        supportedGestures.forEach { gesture ->
                            val action = rule.bindings[gesture] ?: GestureAction()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingTarget = rule to gesture }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(gesture.displayName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                Text(action.summary(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddAppDialog) {
        var search by remember { mutableStateOf("") }
        val existingPkgs = remember(settings.appOverrides) { settings.appOverrides.map { it.packageName }.toSet() }
        val filtered = remember(search, installedApps, existingPkgs) {
            val q = search.trim().lowercase()
            installedApps.filter {
                it.packageName !in existingPkgs &&
                    (q.isEmpty() || it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q))
            }.take(50)
        }
        AlertDialog(
            onDismissRequest = { showAddAppDialog = false },
            title = { Text("Choose App") },
            text = {
                Column {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        label = { Text("Search apps") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(filtered, key = { it.packageName }) { app ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSaveRule(AppOverrideRule(packageName = app.packageName, appLabel = app.label))
                                        showAddAppDialog = false
                                    }
                                    .padding(vertical = 8.dp),
                            ) {
                                Text(app.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddAppDialog = false }) { Text("Close") }
            },
        )
    }

    editingTarget?.let { (rule, gesture) ->
        ActionPickerDialog(
            title = "${rule.appLabel} • ${gesture.displayName}",
            initialAction = rule.bindings[gesture] ?: GestureAction(),
            installedApps = installedApps,
            onDismiss = { editingTarget = null },
            onConfirm = { newAction ->
                val updatedBindings = rule.bindings.toMutableMap()
                updatedBindings[gesture] = newAction
                onSaveRule(rule.copy(bindings = updatedBindings))
                editingTarget = null
            },
        )
    }
}
