package com.rmx1971.fpgesture.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import com.rmx1971.fpgesture.data.ActionCategory
import com.rmx1971.fpgesture.data.ActionType
import com.rmx1971.fpgesture.data.GestureAction
import com.rmx1971.fpgesture.ui.InstalledAppInfo

@Composable
fun ActionPickerDialog(
    title: String,
    initialAction: GestureAction,
    installedApps: List<InstalledAppInfo>,
    onDismiss: () -> Unit,
    onConfirm: (GestureAction) -> Unit,
) {
    var selectedType by remember { mutableStateOf(initialAction.type) }
    var packageName by remember { mutableStateOf(initialAction.packageName) }
    var broadcastAction by remember { mutableStateOf(initialAction.broadcastAction) }
    var broadcastPackage by remember { mutableStateOf(initialAction.broadcastPackage) }
    var broadcastExtras by remember { mutableStateOf(initialAction.broadcastExtras) }
    var shellCommand by remember { mutableStateOf(initialAction.shellCommand) }
    var appSearch by remember { mutableStateOf("") }

    val groupedActions = remember {
        ActionType.entries.groupBy { it.category }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    ActionCategory.entries.forEach { category ->
                        val itemsInCategory = groupedActions[category].orEmpty()
                        if (itemsInCategory.isNotEmpty()) {
                            item(key = "header_${category.name}") {
                                Text(
                                    text = category.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                                )
                            }
                            items(itemsInCategory, key = { it.name }) { actionType ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedType = actionType }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = selectedType == actionType,
                                        onClick = { selectedType = actionType },
                                    )
                                    Text(
                                        text = actionType.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                    }
                }

                when (selectedType) {
                    ActionType.LAUNCH_APP -> {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        OutlinedTextField(
                            value = appSearch,
                            onValueChange = { appSearch = it },
                            label = { Text("Filter installed apps") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(6.dp))
                        val filtered = remember(appSearch, installedApps) {
                            val q = appSearch.trim().lowercase()
                            if (q.isEmpty()) installedApps.take(40)
                            else installedApps.filter {
                                it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
                            }.take(40)
                        }
                        LazyColumn(modifier = Modifier.heightIn(max = 140.dp)) {
                            items(filtered, key = { it.packageName }) { app ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { packageName = app.packageName }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = packageName == app.packageName,
                                        onClick = { packageName = app.packageName },
                                    )
                                    Column {
                                        Text(app.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                        Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }

                    ActionType.CUSTOM_BROADCAST -> {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        OutlinedTextField(
                            value = broadcastAction,
                            onValueChange = { broadcastAction = it },
                            label = { Text("Intent Action") },
                            placeholder = { Text("com.example.ACTION_CUSTOM") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = broadcastPackage,
                            onValueChange = { broadcastPackage = it },
                            label = { Text("Target Package (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = broadcastExtras,
                            onValueChange = { broadcastExtras = it },
                            label = { Text("String Extras (key=val,key2=val2)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    ActionType.ROOT_SHELL_COMMAND -> {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        OutlinedTextField(
                            value = shellCommand,
                            onValueChange = { shellCommand = it },
                            label = { Text("Shell command (runs via su -c)") },
                            placeholder = { Text("input keyevent 26") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    else -> Unit
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        GestureAction(
                            type = selectedType,
                            packageName = packageName,
                            broadcastAction = broadcastAction,
                            broadcastPackage = broadcastPackage,
                            broadcastExtras = broadcastExtras,
                            shellCommand = shellCommand,
                        )
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
