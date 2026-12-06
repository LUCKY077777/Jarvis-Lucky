package com.lucky.jarvis.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.JarvisObsidian
import com.lucky.jarvis.ui.viewmodel.JarvisViewModel

@Composable
fun MemoryTabScreen(
    viewModel: JarvisViewModel,
    onOpenChat: () -> Unit,
    onOpenBriefing: () -> Unit,
    onOpenWakeSettings: () -> Unit,
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val isWakeRunning by viewModel.isWakeLoopRunning.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val recentNotifications by viewModel.recentNotifications.collectAsStateWithLifecycle()

    var showAddDialog by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newContent by remember { mutableStateOf("") }
    var isPlan by remember { mutableStateOf(false) }

    val calendarPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.refreshPermissions()
        viewModel.setMemorySourceEnabled("CALENDAR", granted)
    }

    val hasCalendar = viewModel.permissionManager.hasReadCalendar()
    val hasNotifAccess = viewModel.permissionManager.isNotificationListenerEnabled()

    val plans = remember(memories) { memories.filter { it.category == "PLAN" } }
    val notes = remember(memories) { memories.filter { it.category != "PLAN" } }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.2f
    val cardColor = if (isDark) Color(0xFF111A2E) else Color(0xFFF4F5F7)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            JarvisPillTopBar(
                assistantName = prefs.assistantName,
                isWakeRunning = isWakeRunning,
                onWakePillClick = onOpenWakeSettings,
                onChatClick = onOpenChat,
                onBriefingClick = onOpenBriefing,
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Memory",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.Center),
                        )
                        Surface(
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = cardColor,
                            modifier = Modifier
                                .size(40.dp)
                                .align(Alignment.CenterEnd),
                        ) {
                            IconButton(onClick = { viewModel.refreshMemorySources() }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh Memory")
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "What ${prefs.assistantName} remembers to help you. Tap anything to pin it, or delete it.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Today's plan section (Image 3)
                item {
                    Text("Today's plan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    if (plans.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cardColor,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Nothing planned for today.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                }

                items(plans, key = { it.id }) { item ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cardColor,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    listOfNotNull(
                                        item.dueTimeLabel.takeIf { it.isNotBlank() },
                                        item.source,
                                        item.content.takeIf { it.isNotBlank() },
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { viewModel.deleteMemory(item.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete plan", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                // Remembered section (Image 3)
                item {
                    Text("Remembered", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    if (notes.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cardColor,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "${prefs.assistantName} hasn't remembered anything yet. In Chat, say \"remember\" and what to keep. Or turn on a source below.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                }

                items(notes, key = { it.id }) { item ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cardColor,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${item.source} • ${item.content}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { viewModel.toggleMemoryPinned(item) }) {
                                Icon(
                                    if (item.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = "Pin memory",
                                )
                            }
                            IconButton(onClick = { viewModel.deleteMemory(item.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete memory", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                // Where JARVIS learns from (Image 3 exact sources & copy!)
                item {
                    Text(
                        text = "Where ${prefs.assistantName} learns from",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = cardColor,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            MemorySourceRow(
                                title = "WhatsApp",
                                description = "${prefs.assistantName} can remember plans you make in WhatsApp and remind you later.",
                                checked = prefs.memoryWhatsAppEnabled,
                                needsPermission = false,
                                onPermissionTap = {},
                                onCheckedChange = { viewModel.setMemorySourceEnabled("WHATSAPP", it) },
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            MemorySourceRow(
                                title = "Reminders",
                                description = "When you accept or skip a reminder, ${prefs.assistantName} learns which plans matter to you.",
                                checked = prefs.memoryRemindersEnabled,
                                needsPermission = false,
                                onPermissionTap = {},
                                onCheckedChange = { viewModel.setMemorySourceEnabled("REMINDER", it) },
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            MemorySourceRow(
                                title = "Calendar",
                                description = "Upcoming events help ${prefs.assistantName} plan your day and tell you what is coming.",
                                checked = prefs.memoryCalendarEnabled && hasCalendar,
                                needsPermission = !hasCalendar,
                                onPermissionTap = { calendarPermLauncher.launch(Manifest.permission.READ_CALENDAR) },
                                onCheckedChange = { enabled ->
                                    if (enabled && !hasCalendar) {
                                        calendarPermLauncher.launch(Manifest.permission.READ_CALENDAR)
                                    } else {
                                        viewModel.setMemorySourceEnabled("CALENDAR", enabled)
                                    }
                                },
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            MemorySourceRow(
                                title = "Notifications",
                                description = "${prefs.assistantName} reads your notifications so you can ask about them and get reminders. One-time codes are never kept.",
                                checked = prefs.memoryNotificationsEnabled && hasNotifAccess,
                                needsPermission = !hasNotifAccess,
                                onPermissionTap = {
                                    context.startActivity(viewModel.permissionManager.buildNotificationListenerSettingsIntent())
                                },
                                onCheckedChange = { enabled ->
                                    if (enabled && !hasNotifAccess) {
                                        context.startActivity(viewModel.permissionManager.buildNotificationListenerSettingsIntent())
                                    } else {
                                        viewModel.setMemorySourceEnabled("NOTIFICATIONS", enabled)
                                    }
                                },
                            )
                        }
                    }
                }

                if (recentNotifications.isNotEmpty() && prefs.memoryNotificationsEnabled) {
                    item {
                        Text("Recent non-OTP notifications (${recentNotifications.size})", style = MaterialTheme.typography.labelLarge)
                    }
                    items(recentNotifications.take(5)) { notif ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = cardColor,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("${notif.appName} • ${notif.title}", style = MaterialTheme.typography.titleSmall)
                                if (notif.body.isNotBlank()) {
                                    Text(notif.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(72.dp)) }
            }
        }

        // Bottom-right + FAB (exact match to Image 3!)
        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = if (isDark) Color(0xFF00E5FF) else JarvisObsidian,
            contentColor = if (isDark) Color(0xFF050810) else Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("add_memory_fab"),
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add Memory or Plan")
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add to Memory") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("What should ${prefs.assistantName} remember?") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = newContent,
                        onValueChange = { newContent = it },
                        label = { Text("Details (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isPlan, onCheckedChange = { isPlan = it })
                        Text("Add to Today's plan", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addMemoryItem(newTitle, newContent, isPlan)
                        newTitle = ""
                        newContent = ""
                        isPlan = false
                        showAddDialog = false
                    },
                    enabled = newTitle.isNotBlank(),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun MemorySourceRow(
    title: String,
    description: String,
    checked: Boolean,
    needsPermission: Boolean,
    onPermissionTap: () -> Unit,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (needsPermission) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Needs permission",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFD93025),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(onClick = onPermissionTap),
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
