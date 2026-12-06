package com.lucky.jarvis.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lucky.jarvis.ui.navigation.JarvisRoute
import com.lucky.jarvis.ui.viewmodel.JarvisViewModel

@Composable
fun SettingsTabScreen(
    viewModel: JarvisViewModel,
    onOpenChat: () -> Unit,
    onOpenMemory: () -> Unit,
    onTestPopupClick: () -> Unit,
    onNavigate: (JarvisRoute) -> Unit,
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val history by viewModel.commandHistory.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()

    var showProfileDialog by remember { mutableStateOf(false) }
    var editUserName by remember(prefs.userName) { mutableStateOf(prefs.userName) }
    var editAssistantName by remember(prefs.assistantName) { mutableStateOf(prefs.assistantName) }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.2f
    val cardColor = if (isDark) Color(0xFF111A2E) else Color(0xFFF4F5F7)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
        )

        // Card 1: Profile, Offline Models, Home & Lock Screen Assistant Setup
        SettingsCardGroup(cardColor) {
            SettingsNavRow(
                icon = Icons.Default.Person,
                title = "Profile",
                subtitle = prefs.userName,
                onClick = { showProfileDialog = true },
            )
            SettingsDivider()
            SettingsNavRow(
                icon = Icons.Default.CloudDownload,
                title = "Offline Speech & KWS Models",
                subtitle = "100% Free Vosk & Sherpa-ONNX Engine",
                onClick = { onNavigate(JarvisRoute.OfflineModelSetup(fromSetup = false)) },
            )
            SettingsDivider()
            SettingsNavRow(
                icon = Icons.Default.LockOpen,
                title = "Home & Lock Screen Popup",
                subtitle = "Default Digital Assistant, Widget & Voice Popup",
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                },
            )
            SettingsDivider()
            SettingsNavRow(
                icon = Icons.Default.GraphicEq,
                title = "Preview Home Screen Voice Popup",
                subtitle = "Test the bottom floating assistant popup now",
                onClick = onTestPopupClick,
            )
        }

        // Features Section (Matches Images 4 & 5!)
        Text(
            text = "Features",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        SettingsCardGroup(cardColor) {
            SettingsNavRow(
                icon = Icons.Default.Link,
                title = "Connectors",
                subtitle = "Connect apps & voice aliases",
                onClick = { onNavigate(JarvisRoute.AppShortcuts) },
            )
            SettingsDivider()
            SettingsNavRow(
                icon = Icons.Default.Security,
                title = "Privacy Dashboard",
                subtitle = "See what ${prefs.assistantName} did, when, and why",
                onClick = { onNavigate(JarvisRoute.PrivacySecurity) },
            )
            SettingsDivider()
            SettingsNavRow(
                icon = Icons.Default.ChatBubbleOutline,
                title = "Chats",
                subtitle = "What you said, and what ${prefs.assistantName} did",
                onClick = onOpenChat,
            )
            SettingsDivider()
            SettingsNavRow(
                icon = Icons.Default.Lightbulb,
                title = "What ${prefs.assistantName} knows",
                subtitle = "${memories.size} memories you taught ${prefs.assistantName}",
                onClick = onOpenMemory,
            )
            SettingsDivider()
            SettingsNavRow(
                icon = Icons.Default.History,
                title = "Past actions",
                subtitle = "${history.size} tasks ${prefs.assistantName} already finished",
                onClick = { onNavigate(JarvisRoute.CommandHistory) },
            )
            SettingsDivider()
            SettingsNavRow(
                icon = Icons.Default.Security,
                title = "Permissions",
                subtitle = "Manage app permissions",
                onClick = { onNavigate(JarvisRoute.PermissionSetup(fromSetup = false)) },
            )
            SettingsDivider()
            SettingsToggleRow(
                icon = Icons.Default.Traffic,
                title = "Green Lights",
                subtitle = "${prefs.assistantName} asks before every send or follow",
                checked = prefs.requireConfirmationForSocialAndMessaging,
                onCheckedChange = { viewModel.setRequireConfirmation(it) },
            )
            SettingsDivider()
            SettingsNavRow(
                icon = Icons.Default.RecordVoiceOver,
                title = "Voice",
                subtitle = "Select your preferred voice (${prefs.responseLanguage})",
                onClick = { onNavigate(JarvisRoute.VoiceSettings) },
            )
            SettingsDivider()
            SettingsNavRow(
                icon = Icons.Default.Mic,
                title = "Wake Word",
                subtitle = "\"Hey ${prefs.assistantName}\" — on-device trigger",
                onClick = { onNavigate(JarvisRoute.WakeWordSettings) },
            )
        }

        // Preferences Section (Matches Images 4 & 6!)
        Text(
            text = "Preferences",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        SettingsCardGroup(cardColor) {
            SettingsToggleRow(
                icon = Icons.Default.DarkMode,
                title = "Dark Theme",
                subtitle = "Black background with light HUD text",
                checked = prefs.darkThemeEnabled,
                onCheckedChange = { viewModel.setDarkThemeEnabled(it) },
                testTag = "settings_dark_theme_switch",
            )
            SettingsDivider()
            SettingsToggleRow(
                icon = Icons.Default.TouchApp,
                title = "UI Automation",
                subtitle = "Let ${prefs.assistantName} tap, scroll, and interact with apps",
                checked = prefs.uiAutomationEnabled,
                onCheckedChange = { viewModel.setUiAutomationEnabled(it) },
            )
            SettingsDivider()
            SettingsToggleRow(
                icon = Icons.Default.Public,
                title = "Web Search",
                subtitle = "Allow ${prefs.assistantName} to search the web for information",
                checked = prefs.webSearchEnabled,
                onCheckedChange = { viewModel.setWebSearchEnabled(it) },
            )
            SettingsDivider()
            SettingsToggleRow(
                icon = Icons.Default.AutoAwesome,
                title = "Auto Memories",
                subtitle = "Automatically save useful context from conversations",
                checked = prefs.autoMemoriesEnabled,
                onCheckedChange = { viewModel.setAutoMemoriesEnabled(it) },
            )
            SettingsDivider()
            SettingsToggleRow(
                icon = Icons.Default.ChatBubbleOutline,
                title = "Reply suggestions when keyboard opens",
                subtitle = "Suggest quick commands in Chat",
                checked = prefs.replySuggestionsEnabled,
                onCheckedChange = { viewModel.setReplySuggestionsEnabled(it) },
            )
            SettingsDivider()
            SettingsToggleRow(
                icon = Icons.Default.Vibration,
                title = "Haptic Feedback",
                subtitle = "Heartbeat pulse during tasks",
                checked = prefs.hapticFeedbackEnabled,
                onCheckedChange = { viewModel.setHapticFeedbackEnabled(it) },
            )
            SettingsDivider()
            SettingsToggleRow(
                icon = Icons.Default.Notifications,
                title = "Morning weather",
                subtitle = "Local forecast summary around 8:00",
                checked = prefs.morningWeatherEnabled,
                onCheckedChange = { viewModel.setMorningWeatherEnabled(it) },
            )
            SettingsDivider()
            SettingsToggleRow(
                icon = Icons.Default.WbSunny,
                title = "Morning drop: what ${prefs.assistantName} prepared overnight",
                subtitle = "Around 9:30 • Calendar, reminders & notifications",
                checked = prefs.morningDropEnabled,
                onCheckedChange = { viewModel.setMorningDropEnabled(it) },
            )
            SettingsDivider()
            SettingsNavRow(
                icon = Icons.Default.Build,
                title = "Advanced",
                subtitle = "Floating HUD pill, numbered overlays, accessibility engine",
                onClick = { onNavigate(JarvisRoute.AccessibilitySettings) },
            )
            SettingsDivider()
            SettingsNavRow(
                icon = Icons.Default.HelpOutline,
                title = "Supported Commands & Help",
                subtitle = "Browse English, Hindi & Hinglish phrases",
                onClick = { onNavigate(JarvisRoute.SupportedCommands) },
            )
            SettingsDivider()
            SettingsNavRow(
                icon = Icons.Default.AccessibilityNew,
                title = "About ${prefs.assistantName}",
                subtitle = "Architecture, Apache-2.0 models & platform notes",
                onClick = { onNavigate(JarvisRoute.About) },
            )
        }

        // Bottom Reset / Stop Pill (clean offline equivalent to bottom button in Image 6)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = cardColor,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .clickable {
                    viewModel.clearChatMessages()
                    viewModel.emergencyStop()
                },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Default.DeleteSweep,
                    contentDescription = null,
                    tint = Color(0xFFD93025),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Reset Chat & Stop Active Tasks",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFD93025),
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        Spacer(Modifier.height(14.dp))
    }

    if (showProfileDialog) {
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            title = { Text("Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editUserName,
                        onValueChange = { editUserName = it },
                        label = { Text("Your Name") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = editAssistantName,
                        onValueChange = { editAssistantName = it },
                        label = { Text("Assistant Name") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateUserProfile(editUserName, editAssistantName)
                    showProfileDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showProfileDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SettingsCardGroup(
    cardColor: Color,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cardColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            content()
        }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
    )
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
        )
    }
}
