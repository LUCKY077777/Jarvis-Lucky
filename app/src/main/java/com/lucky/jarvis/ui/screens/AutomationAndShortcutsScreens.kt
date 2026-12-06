package com.lucky.jarvis.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisBackground
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisRed
import com.example.ui.theme.JarvisSurfaceElevated
import com.example.ui.theme.JarvisTextSecondary
import com.lucky.jarvis.data.database.CustomCommandEntity
import com.lucky.jarvis.domain.model.CustomActionType
import com.lucky.jarvis.domain.model.CustomCommandAction
import com.lucky.jarvis.domain.model.InstalledAppInfo
import com.lucky.jarvis.ui.components.JarvisHudBackground
import com.lucky.jarvis.ui.components.JarvisHudCard
import com.lucky.jarvis.ui.components.JarvisTopBar
import com.lucky.jarvis.ui.components.StatusPill
import com.lucky.jarvis.ui.viewmodel.JarvisViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun CustomCommandsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
) {
    val commands by viewModel.customCommands.collectAsStateWithLifecycle()
    var editingEntity by remember { mutableStateOf<CustomCommandEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    JarvisHudBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                JarvisTopBar(
                    title = "Custom Voice Commands",
                    subtitle = "LOCAL ROOM AUTOMATION ROUTINES",
                    onBack = onBack,
                )
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        editingEntity = null
                        showEditor = true
                    },
                    containerColor = JarvisCyan,
                    contentColor = JarvisBackground,
                    modifier = Modifier.testTag("add_custom_command_fab"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Create Custom Command")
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
                if (commands.isEmpty()) {
                    item {
                        JarvisHudCard {
                            Text("No custom commands yet", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Tap + to combine safe actions like opening an app and setting media volume under one voice phrase.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = JarvisTextSecondary,
                            )
                        }
                    }
                }

                items(commands, key = { it.id }) { item ->
                    val actions = remember(item.actionsJson) { viewModel.decodeCustomActions(item.actionsJson) }
                    JarvisHudCard(
                        borderColor = if (item.isEnabled) JarvisCyan.copy(alpha = 0.4f) else JarvisTextSecondary.copy(alpha = 0.25f),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("\"${item.triggerPhrase}\"", style = MaterialTheme.typography.titleLarge, color = JarvisCyan)
                                if (item.description.isNotBlank()) {
                                    Text(item.description, style = MaterialTheme.typography.bodyMedium, color = JarvisTextSecondary)
                                }
                            }
                            Switch(
                                checked = item.isEnabled,
                                onCheckedChange = { viewModel.toggleCustomCommand(item) },
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        actions.forEachIndexed { idx, act ->
                            Text(
                                "${idx + 1}. ${act.type.label}: ${act.parameter.ifBlank { "default" }}",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.submitCommand(item.triggerPhrase) },
                                border = BorderStroke(1.dp, JarvisGreen),
                            ) {
                                Icon(Icons.Default.PlayArrow, null, tint = JarvisGreen)
                                Spacer(Modifier.width(4.dp))
                                Text("Test", color = JarvisGreen)
                            }
                            OutlinedButton(
                                onClick = {
                                    editingEntity = item
                                    showEditor = true
                                },
                                border = BorderStroke(1.dp, JarvisCyan),
                            ) {
                                Icon(Icons.Default.Edit, null, tint = JarvisCyan)
                                Spacer(Modifier.width(4.dp))
                                Text("Edit", color = JarvisCyan)
                            }
                            IconButton(onClick = { viewModel.deleteCustomCommand(item.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete routine", tint = JarvisRed)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        CustomCommandEditorDialog(
            existing = editingEntity,
            initialActions = editingEntity?.let { viewModel.decodeCustomActions(it.actionsJson) } ?: emptyList(),
            onDismiss = { showEditor = false },
            onSave = { phrase, desc, actions ->
                viewModel.saveCustomCommand(
                    id = editingEntity?.id ?: 0L,
                    triggerPhrase = phrase,
                    description = desc,
                    actions = actions,
                )
                showEditor = false
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomCommandEditorDialog(
    existing: CustomCommandEntity?,
    initialActions: List<CustomCommandAction>,
    onDismiss: () -> Unit,
    onSave: (String, String, List<CustomCommandAction>) -> Unit,
) {
    var phrase by remember { mutableStateOf(existing?.triggerPhrase ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    val actions = remember {
        mutableStateListOf<CustomCommandAction>().apply {
            if (initialActions.isNotEmpty()) addAll(initialActions)
            else add(CustomCommandAction(UUID.randomUUID().toString(), CustomActionType.OPEN_APP, "calculator"))
        }
    }

    var selectedType by remember { mutableStateOf(CustomActionType.OPEN_APP) }
    var actionParam by remember { mutableStateOf("") }
    var typeMenuExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = JarvisSurfaceElevated,
        title = { Text(if (existing == null) "New Custom Command" else "Edit Custom Command") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = phrase,
                    onValueChange = { phrase = it },
                    label = { Text("Voice Trigger (e.g. Study mode)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("ACTIONS (${actions.size})", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                actions.forEachIndexed { idx, act ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${idx + 1}. ${act.type.label} (${act.parameter})",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                if (idx > 0) {
                                    val moved = actions.removeAt(idx)
                                    actions.add(idx - 1, moved)
                                }
                            },
                            enabled = idx > 0,
                        ) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move up")
                        }
                        IconButton(
                            onClick = {
                                if (idx < actions.lastIndex) {
                                    val moved = actions.removeAt(idx)
                                    actions.add(idx + 1, moved)
                                }
                            },
                            enabled = idx < actions.lastIndex,
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move down")
                        }
                        IconButton(onClick = { actions.removeAt(idx) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove action", tint = JarvisRed)
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = typeMenuExpanded,
                    onExpandedChange = { typeMenuExpanded = !typeMenuExpanded },
                ) {
                    OutlinedTextField(
                        value = selectedType.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Add Predefined Action") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeMenuExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = typeMenuExpanded,
                        onDismissRequest = { typeMenuExpanded = false },
                    ) {
                        CustomActionType.entries.forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t.label) },
                                onClick = {
                                    selectedType = t
                                    typeMenuExpanded = false
                                },
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = actionParam,
                        onValueChange = { actionParam = it },
                        label = { Text("Param (app / % / on / url)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            actions.add(
                                CustomCommandAction(
                                    id = UUID.randomUUID().toString(),
                                    type = selectedType,
                                    parameter = actionParam.trim(),
                                )
                            )
                            actionParam = ""
                        },
                    ) {
                        Text("Add")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(phrase, description, actions.toList()) },
                enabled = phrase.isNotBlank() && actions.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan, contentColor = JarvisBackground),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun AppShortcutsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
) {
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val aliases by viewModel.appAliases.collectAsStateWithLifecycle()
    var search by remember { mutableStateOf("") }
    var aliasDialogApp by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var newAlias by remember { mutableStateOf("") }

    val filteredApps = remember(installedApps, search) {
        if (search.isBlank()) installedApps
        else installedApps.filter {
            it.label.contains(search, ignoreCase = true) ||
                it.packageName.contains(search, ignoreCase = true)
        }
    }

    JarvisHudBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                JarvisTopBar(
                    title = "Application Shortcuts",
                    subtitle = "${installedApps.size} LAUNCHABLE APPS DISCOVERED",
                    onBack = onBack,
                )
            },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        label = { Text("Filter installed apps...") },
                        leadingIcon = { Icon(Icons.Default.Search, null, tint = JarvisCyan) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }

                if (aliases.isNotEmpty()) {
                    item {
                        Text("CUSTOM VOICE ALIASES", style = MaterialTheme.typography.labelLarge, color = JarvisCyan)
                    }
                    items(aliases, key = { it.id }) { alias ->
                        JarvisHudCard(borderColor = JarvisCyan.copy(alpha = 0.45f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("\"${alias.alias}\" → ${alias.appLabel}", style = MaterialTheme.typography.titleMedium)
                                    Text(alias.packageName, style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                                }
                                IconButton(onClick = { viewModel.deleteAppAlias(alias.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete alias", tint = JarvisRed)
                                }
                            }
                        }
                    }
                }

                item {
                    Text("INSTALLED APPLICATIONS", style = MaterialTheme.typography.labelLarge, color = JarvisCyan)
                }

                items(filteredApps, key = { it.packageName }) { app ->
                    JarvisHudCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.label, style = MaterialTheme.typography.titleMedium)
                                Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                            }
                            Row {
                                IconButton(onClick = {
                                    aliasDialogApp = app
                                    newAlias = ""
                                }) {
                                    Icon(Icons.Default.Add, contentDescription = "Add voice alias for ${app.label}", tint = JarvisCyan)
                                }
                                IconButton(onClick = { viewModel.launchInstalledApp(app) }) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Launch ${app.label}", tint = JarvisGreen)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    aliasDialogApp?.let { targetApp ->
        AlertDialog(
            onDismissRequest = { aliasDialogApp = null },
            containerColor = JarvisSurfaceElevated,
            title = { Text("Add Voice Alias for ${targetApp.label}") },
            text = {
                OutlinedTextField(
                    value = newAlias,
                    onValueChange = { newAlias = it },
                    label = { Text("Say e.g. 'work mail' or 'my music'") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newAlias.isNotBlank()) {
                            viewModel.addAppAlias(newAlias, targetApp)
                        }
                        aliasDialogApp = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan, contentColor = JarvisBackground),
                ) {
                    Text("Save Alias")
                }
            },
            dismissButton = {
                TextButton(onClick = { aliasDialogApp = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun CommandHistoryScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
    onRerunAndReturn: () -> Unit,
) {
    val history by viewModel.commandHistory.collectAsStateWithLifecycle()
    val dateFormatter = remember { SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault()) }

    JarvisHudBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                JarvisTopBar(
                    title = "Command History",
                    subtitle = "LOCAL EXECUTION LOG",
                    onBack = onBack,
                    actions = {
                        if (history.isNotEmpty()) {
                            TextButton(onClick = { viewModel.clearHistory() }) {
                                Text("Clear All", color = JarvisRed)
                            }
                        }
                    },
                )
            },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (history.isEmpty()) {
                    item {
                        JarvisHudCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.History, null, tint = JarvisCyan)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("No command logs yet", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Commands you run by voice or text appear here locally unless history logging is turned off in Privacy Settings.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = JarvisTextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }

                items(history, key = { it.id }) { entry ->
                    val statusColor = when (entry.status) {
                        "SUCCESS" -> JarvisGreen
                        "PENDING_CONFIRMATION" -> JarvisAmber
                        else -> JarvisRed
                    }
                    JarvisHudCard(
                        modifier = Modifier.clickable {
                            viewModel.submitCommand(entry.rawTranscript)
                            onRerunAndReturn()
                        },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StatusPill(label = entry.status, color = statusColor)
                            Text(
                                "${dateFormatter.format(Date(entry.timestamp))} • ${entry.executionTimeMs}ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = JarvisTextSecondary,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("\"${entry.rawTranscript}\"", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(entry.responseText, style = MaterialTheme.typography.bodyMedium, color = JarvisTextSecondary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            IconButton(onClick = { viewModel.deleteHistoryItem(entry.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete log entry", tint = JarvisRed)
                            }
                        }
                    }
                }
            }
        }
    }
}
