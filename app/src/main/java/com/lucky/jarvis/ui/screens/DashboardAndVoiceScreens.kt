package com.lucky.jarvis.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisBackground
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisElectricBlue
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisPurple
import com.example.ui.theme.JarvisRed
import com.example.ui.theme.JarvisSurfaceBorder
import com.example.ui.theme.JarvisSurfaceElevated
import com.example.ui.theme.JarvisTextSecondary
import com.lucky.jarvis.domain.model.AssistantOrbState
import com.lucky.jarvis.ui.animations.AudioWaveformView
import com.lucky.jarvis.ui.animations.JarvisCoreOrb
import com.lucky.jarvis.ui.components.ConfirmationBanner
import com.lucky.jarvis.ui.components.JarvisHudBackground
import com.lucky.jarvis.ui.components.JarvisHudCard
import com.lucky.jarvis.ui.components.JarvisTopBar
import com.lucky.jarvis.ui.components.StatusPill
import com.lucky.jarvis.ui.navigation.JarvisRoute
import com.lucky.jarvis.ui.viewmodel.JarvisViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: JarvisViewModel,
    onNavigate: (JarvisRoute) -> Unit,
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val orbState by viewModel.orbState.collectAsStateWithLifecycle()
    val statusHeadline by viewModel.statusHeadline.collectAsStateWithLifecycle()
    val liveTranscript by viewModel.liveTranscript.collectAsStateWithLifecycle()
    val lastCommand by viewModel.lastCommandText.collectAsStateWithLifecycle()
    val assistantResponse by viewModel.assistantResponse.collectAsStateWithLifecycle()
    val isWakeRunning by viewModel.isWakeLoopRunning.collectAsStateWithLifecycle()
    val isPaused by viewModel.isPaused.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val waveformBars by viewModel.waveformBars.collectAsStateWithLifecycle()
    val accessibilityConnected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()
    val activeWakeEngine by viewModel.activeWakeEngine.collectAsStateWithLifecycle()

    var showHubSheet by remember { mutableStateOf(false) }

    val orbColor = when (orbState) {
        AssistantOrbState.IDLE -> JarvisCyan
        AssistantOrbState.LISTENING -> JarvisElectricBlue
        AssistantOrbState.PROCESSING -> JarvisPurple
        AssistantOrbState.EXECUTING -> JarvisCyan
        AssistantOrbState.SUCCESS -> JarvisGreen
        AssistantOrbState.ERROR -> JarvisRed
        AssistantOrbState.PAUSED -> JarvisTextSecondary
    }

    JarvisHudBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                JarvisTopBar(
                    title = prefs.assistantName,
                    subtitle = activeWakeEngine.displayName.uppercase(),
                    actions = {
                        IconButton(
                            onClick = { onNavigate(JarvisRoute.CommandHistory) },
                            modifier = Modifier.testTag("dashboard_history_button"),
                        ) {
                            Icon(Icons.Default.History, contentDescription = "Command History", tint = JarvisCyan)
                        }
                        IconButton(
                            onClick = { showHubSheet = true },
                            modifier = Modifier.testTag("dashboard_settings_button"),
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "Control Hub & Settings", tint = JarvisCyan)
                        }
                    },
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Status Telemetry Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(
                        label = if (isWakeRunning) "HEY JARVIS: ON" else "WAKE WORD: OFF",
                        color = if (isWakeRunning) JarvisGreen else JarvisTextSecondary,
                    )
                    StatusPill(
                        label = if (accessibilityConnected) "ACCESSIBILITY: ACTIVE" else "ACCESSIBILITY: OFF",
                        color = if (accessibilityConnected) JarvisCyan else JarvisAmber,
                    )
                }

                // Animated Futuristic Core Orb
                JarvisCoreOrb(
                    orbState = orbState,
                    audioLevel = audioLevel,
                    reducedMotion = prefs.reducedMotion,
                    onClick = { viewModel.triggerManualMic() },
                    orbSize = 210.dp,
                )

                Text(
                    text = statusHeadline,
                    style = MaterialTheme.typography.labelLarge,
                    color = orbColor,
                    textAlign = TextAlign.Center,
                )

                // Real-time Microphone Waveform
                AudioWaveformView(
                    bars = waveformBars,
                    isActive = orbState == AssistantOrbState.LISTENING || (isWakeRunning && !isPaused),
                    accentColor = orbColor,
                )

                // Pending Confirmation Banner (WhatsApp Send / Instagram Follow)
                pendingConfirmation?.let { pending ->
                    ConfirmationBanner(
                        confirmation = pending,
                        onConfirm = { viewModel.respondToConfirmation(true) },
                        onCancel = { viewModel.respondToConfirmation(false) },
                    )
                }

                // Live Transcription & Assistant Response Card
                JarvisHudCard(borderColor = orbColor.copy(alpha = 0.45f)) {
                    if (liveTranscript.isNotBlank() || lastCommand.isNotBlank()) {
                        Text(
                            text = "COMMAND INPUT",
                            style = MaterialTheme.typography.labelSmall,
                            color = JarvisCyan,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "\"${liveTranscript.ifBlank { lastCommand }}\"",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    Text(
                        text = "${prefs.assistantName} RESPONSE",
                        style = MaterialTheme.typography.labelSmall,
                        color = JarvisTextSecondary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = assistantResponse,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                // Primary Controls: Listening Toggle + Manual Mic + Pause/Resume + Emergency Stop
                JarvisHudCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Hands-Free 'Hey Jarvis'", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (isWakeRunning) "Foreground microphone service running" else "Tap switch to arm wake word",
                                style = MaterialTheme.typography.bodyMedium,
                                color = JarvisTextSecondary,
                            )
                        }
                        Switch(
                            checked = isWakeRunning,
                            onCheckedChange = { viewModel.toggleWakeListeningService(it) },
                            modifier = Modifier.testTag("wake_listening_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = JarvisBackground,
                                checkedTrackColor = JarvisCyan,
                            ),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { viewModel.triggerManualMic() },
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
                                .testTag("manual_mic_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = JarvisCyan,
                                contentColor = JarvisBackground,
                            ),
                        ) {
                            Icon(Icons.Default.Mic, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Speak")
                        }
                        if (isWakeRunning) {
                            FilledTonalButton(
                                onClick = { viewModel.togglePauseResume() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("pause_resume_button"),
                            ) {
                                Icon(if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause, null)
                                Spacer(Modifier.width(4.dp))
                                Text(if (isPaused) "Resume" else "Pause")
                            }
                        }
                        OutlinedButton(
                            onClick = { viewModel.emergencyStop() },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("emergency_stop_button"),
                            border = BorderStroke(1.dp, JarvisRed),
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = "Emergency Stop", tint = JarvisRed)
                        }
                    }
                }

                // Quick Action Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickActionChip("Command Console", Icons.Default.Keyboard) {
                        onNavigate(JarvisRoute.VoiceCommand)
                    }
                    QuickActionChip("Supported Commands", Icons.Default.ListAlt) {
                        onNavigate(JarvisRoute.SupportedCommands)
                    }
                    QuickActionChip("Custom Routines", Icons.Default.AutoAwesome) {
                        onNavigate(JarvisRoute.CustomCommands)
                    }
                    QuickActionChip("App Shortcuts", Icons.Default.Apps) {
                        onNavigate(JarvisRoute.AppShortcuts)
                    }
                    QuickActionChip("Offline Models", Icons.Default.CloudDownload) {
                        onNavigate(JarvisRoute.OfflineModelSetup)
                    }
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showHubSheet) {
        ModalBottomSheet(
            onDismissRequest = { showHubSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = JarvisSurfaceElevated,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "JARVIS CONTROL HUB",
                    style = MaterialTheme.typography.labelLarge,
                    color = JarvisCyan,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                HubMenuRow("Permissions Dashboard", Icons.Default.Security) {
                    showHubSheet = false; onNavigate(JarvisRoute.PermissionSetup)
                }
                HubMenuRow("Offline Speech & KWS Models", Icons.Default.CloudDownload) {
                    showHubSheet = false; onNavigate(JarvisRoute.OfflineModelSetup)
                }
                HubMenuRow("Voice & Language Settings", Icons.Default.RecordVoiceOver) {
                    showHubSheet = false; onNavigate(JarvisRoute.VoiceSettings)
                }
                HubMenuRow("Wake Word Settings", Icons.Default.Tune) {
                    showHubSheet = false; onNavigate(JarvisRoute.WakeWordSettings)
                }
                HubMenuRow("Accessibility & Overlays", Icons.Default.AccessibilityNew) {
                    showHubSheet = false; onNavigate(JarvisRoute.AccessibilitySettings)
                }
                HubMenuRow("Privacy & Security", Icons.Default.Security) {
                    showHubSheet = false; onNavigate(JarvisRoute.PrivacySecurity)
                }
                HubMenuRow("About JARVIS", Icons.Default.Info) {
                    showHubSheet = false; onNavigate(JarvisRoute.About)
                }
            }
        }
    }
}

@Composable
private fun QuickActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    AssistChip(
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = JarvisCyan, modifier = Modifier.size(18.dp)) },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = JarvisSurfaceElevated,
            labelColor = MaterialTheme.colorScheme.onSurface,
        ),
        border = BorderStroke(1.dp, JarvisSurfaceBorder),
    )
}

@Composable
private fun HubMenuRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = JarvisCyan)
        Spacer(Modifier.width(14.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun VoiceCommandScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
) {
    var inputText by remember { mutableStateOf("") }
    val response by viewModel.assistantResponse.collectAsStateWithLifecycle()
    val pending by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val parsedPreview = remember(inputText) {
        if (inputText.isBlank()) null else viewModel.previewParsedCommand(inputText)
    }

    val sampleCommands = listOf(
        "Open Instagram, search lucky_jogi and follow him",
        "Send a message to Rahul on WhatsApp saying I will reach in 10 minutes",
        "YouTube par Arijit Singh search karo",
        "Volume badhao",
        "Show numbers",
        "Tell current time",
        "Study mode",
    )

    JarvisHudBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                JarvisTopBar(
                    title = "Voice & Text Console",
                    subtitle = "MULTI-STEP INTENT PARSER",
                    onBack = onBack,
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    label = { Text("Enter or dictate command (EN / HI / Hinglish)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("command_console_input"),
                    singleLine = false,
                    maxLines = 3,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { viewModel.triggerManualMic() },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("console_mic_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = JarvisElectricBlue,
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(Icons.Default.Mic, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Voice Input")
                    }
                    Button(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                viewModel.submitCommand(inputText)
                            }
                        },
                        enabled = inputText.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("console_execute_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = JarvisCyan,
                            contentColor = JarvisBackground,
                        ),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Execute")
                    }
                }

                pending?.let {
                    ConfirmationBanner(
                        confirmation = it,
                        onConfirm = { viewModel.respondToConfirmation(true) },
                        onCancel = { viewModel.respondToConfirmation(false) },
                    )
                }

                if (parsedPreview != null) {
                    JarvisHudCard(borderColor = JarvisPurple.copy(alpha = 0.5f)) {
                        Text("LIVE STRUCTURED PARSER PREVIEW", style = MaterialTheme.typography.labelSmall, color = JarvisPurple)
                        Spacer(Modifier.height(6.dp))
                        Text("Category: ${parsedPreview.category.name}", style = MaterialTheme.typography.labelMedium)
                        Text("Application: ${parsedPreview.application ?: "context / system"}", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(6.dp))
                        parsedPreview.steps.forEachIndexed { idx, step ->
                            Text(
                                "${idx + 1}. ${step.action.name} ${if (step.value.isNotBlank()) "→ ${step.value}" else ""} ${if (step.secondaryValue.isNotBlank()) "(${step.secondaryValue})" else ""}",
                                style = MaterialTheme.typography.labelMedium,
                                color = JarvisCyan,
                            )
                        }
                    }
                }

                JarvisHudCard {
                    Text("LAST EXECUTION RESPONSE", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                    Spacer(Modifier.height(4.dp))
                    Text(response, style = MaterialTheme.typography.bodyLarge)
                }

                Text("QUICK TEST PHRASES", style = MaterialTheme.typography.labelMedium, color = JarvisCyan)
                sampleCommands.forEach { sample ->
                    JarvisHudCard(
                        modifier = Modifier.clickable {
                            inputText = sample
                        },
                    ) {
                        Text(sample, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun SupportedCommandsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
    onRunAndReturn: () -> Unit,
) {
    var search by remember { mutableStateOf("") }

    val catalog = remember {
        listOf(
            "App Launching" to listOf(
                "Open Instagram" to "Opens Instagram",
                "Instagram kholo" to "Hinglish app launch",
                "WhatsApp open karo" to "Hinglish WhatsApp launch",
                "Open Spotify / Calculator / Gmail / Google Maps" to "Launches any installed app",
            ),
            "Instagram Automation" to listOf(
                "Open Instagram, search lucky_jogi and follow him" to "Multi-step search + confirmation-gated follow",
                "Open my Instagram profile" to "Navigates to your Profile tab",
                "Open Reels / Next reel / Previous reel" to "Hands-free Reels navigation",
                "Open comments" to "Opens comments on current post/reel",
            ),
            "WhatsApp Automation" to listOf(
                "Send a message to Rahul on WhatsApp saying I will reach in 10 minutes" to "Composes & asks confirmation before sending",
                "Open Rahul's chat" to "Searches and opens contact chat",
                "Send this message" to "Confirms sending typed draft",
            ),
            "YouTube & Browser" to listOf(
                "YouTube par Arijit Singh search karo" to "Searches YouTube in Hinglish",
                "Play first result" to "Plays top search result",
                "Pause video / Resume video / Next video / Skip forward 10 seconds" to "Media transport control",
                "Search on Google for offline AI" to "Opens Google search in Chrome",
                "Open website wikipedia.org" to "Opens URL directly",
            ),
            "Universal Screen Control" to listOf(
                "Show numbers / Tap number 5 / Hide numbers" to "Voice Access-style numbered overlays",
                "Show grid / Tap 4 / Hide grid" to "3x4 coordinate grid overlay",
                "Scroll down / Neeche scroll karo / Scroll up" to "Vertical scrolling",
                "Swipe left / Swipe right / Click Search" to "Gestures and label clicking",
                "Go back / Home screen pe jao / Recent apps" to "Global Android navigation",
                "Start typing / Select all / Delete last word / Clear text / Stop typing" to "Hands-free dictation & editing",
            ),
            "System Controls & Safety" to listOf(
                "Volume badhao / Volume kam karo / Set volume to 50 percent / Mute" to "Media volume control",
                "Flashlight on / Flashlight off" to "Device torch control",
                "Open Wi-Fi settings / Bluetooth settings / Battery settings" to "Quick settings panels",
                "Show battery percentage / Tell current time / Tell current date" to "Instant spoken status",
                "Set an alarm for 7:30 am / Start a timer for 5 minutes" to "Clock integration",
                "Jarvis stop everything" to "Instant emergency stop",
            ),
        )
    }

    val filtered = remember(search) {
        if (search.isBlank()) catalog
        else catalog.mapNotNull { (cat, items) ->
            val matched = items.filter {
                it.first.contains(search, ignoreCase = true) ||
                    it.second.contains(search, ignoreCase = true) ||
                    cat.contains(search, ignoreCase = true)
            }
            if (matched.isEmpty()) null else cat to matched
        }
    }

    JarvisHudBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                JarvisTopBar(
                    title = "Supported Commands",
                    subtitle = "ENGLISH • HINDI • HINGLISH",
                    onBack = onBack,
                )
            },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        label = { Text("Search commands...") },
                        leadingIcon = { Icon(Icons.Default.Search, null, tint = JarvisCyan) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }

                filtered.forEach { (category, items) ->
                    item {
                        Text(
                            category.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            color = JarvisCyan,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    items(items) { (phrase, desc) ->
                        JarvisHudCard(
                            modifier = Modifier.clickable {
                                viewModel.submitCommand(phrase)
                                onRunAndReturn()
                            },
                        ) {
                            Text("\"$phrase\"", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(2.dp))
                            Text(desc, style = MaterialTheme.typography.bodyMedium, color = JarvisTextSecondary)
                        }
                    }
                }
            }
        }
    }
}
