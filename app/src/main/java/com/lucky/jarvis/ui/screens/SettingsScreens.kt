package com.lucky.jarvis.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisBackground
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisRed
import com.example.ui.theme.JarvisTextSecondary
import com.lucky.jarvis.domain.model.RecognitionLanguageMode
import com.lucky.jarvis.ui.components.JarvisHudBackground
import com.lucky.jarvis.ui.components.JarvisHudCard
import com.lucky.jarvis.ui.components.JarvisTopBar
import com.lucky.jarvis.ui.components.StatusPill
import com.lucky.jarvis.ui.viewmodel.JarvisViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceSettingsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val offlineVoices by viewModel.availableOfflineVoices.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.refreshOfflineVoices() }

    var assistantName by remember(prefs.assistantName) { mutableStateOf(prefs.assistantName) }
    var userName by remember(prefs.userName) { mutableStateOf(prefs.userName) }
    var speed by remember(prefs.speechSpeed) { mutableFloatStateOf(prefs.speechSpeed) }
    var pitch by remember(prefs.voicePitch) { mutableFloatStateOf(prefs.voicePitch) }
    var selectedVoice by remember(prefs.selectedVoiceName) { mutableStateOf(prefs.selectedVoiceName) }
    var responseLang by remember(prefs.responseLanguage) { mutableStateOf(prefs.responseLanguage) }
    var recognitionMode by remember(prefs.recognitionLanguageMode) { mutableStateOf(prefs.recognitionLanguageMode) }
    var soundEffects by remember(prefs.soundEffectsEnabled) { mutableStateOf(prefs.soundEffectsEnabled) }
    var silentMode by remember(prefs.silentMode) { mutableStateOf(prefs.silentMode) }

    fun saveNow() {
        viewModel.updateVoiceSettings(
            assistantName, userName, speed, pitch, selectedVoice,
            responseLang, recognitionMode, soundEffects, silentMode,
        )
    }

    JarvisHudBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                JarvisTopBar(
                    title = "Voice Settings",
                    subtitle = "OFFLINE TTS & MULTILINGUAL ASR",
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
                JarvisHudCard {
                    OutlinedTextField(
                        value = assistantName,
                        onValueChange = { assistantName = it; saveNow() },
                        label = { Text("Assistant Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = userName,
                        onValueChange = { userName = it; saveNow() },
                        label = { Text("Your Name (for greetings)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                JarvisHudCard {
                    Text("RECOGNITION LANGUAGE MODE", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RecognitionLanguageMode.entries.forEach { mode ->
                            FilterChip(
                                selected = recognitionMode == mode,
                                onClick = { recognitionMode = mode; saveNow() },
                                label = { Text(mode.displayName) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("SPOKEN RESPONSE LANGUAGE", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("en-IN" to "English (India)", "en-US" to "English (US)", "hi-IN" to "Hindi")
                            .forEach { (tag, label) ->
                                FilterChip(
                                    selected = responseLang == tag,
                                    onClick = { responseLang = tag; saveNow() },
                                    label = { Text(label) },
                                )
                            }
                    }
                }

                JarvisHudCard {
                    Text("Speech Speed: ${String.format("%.2fx", speed)}", style = MaterialTheme.typography.titleMedium)
                    Slider(
                        value = speed,
                        onValueChange = { speed = it },
                        onValueChangeFinished = { saveNow() },
                        valueRange = 0.6f..1.8f,
                    )
                    Text("Voice Pitch: ${String.format("%.2fx", pitch)}", style = MaterialTheme.typography.titleMedium)
                    Slider(
                        value = pitch,
                        onValueChange = { pitch = it },
                        onValueChangeFinished = { saveNow() },
                        valueRange = 0.6f..1.5f,
                    )
                    if (offlineVoices.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text("AVAILABLE OFFLINE VOICES (${offlineVoices.size})", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            offlineVoices.take(8).forEach { v ->
                                FilterChip(
                                    selected = selectedVoice == v.name,
                                    onClick = { selectedVoice = v.name; saveNow() },
                                    label = { Text("${v.locale.language}-${v.locale.country} (${v.name.takeLast(8)})") },
                                )
                            }
                        }
                    }
                }

                JarvisHudCard {
                    SettingSwitchRow(
                        title = "Futuristic Sound Effects",
                        subtitle = "Play sci-fi chimes on wake word & completion",
                        checked = soundEffects,
                        onCheckedChange = { soundEffects = it; saveNow() },
                    )
                    Spacer(Modifier.height(8.dp))
                    SettingSwitchRow(
                        title = "Silent Response Mode",
                        subtitle = "Show visual text feedback without speaking aloud",
                        checked = silentMode,
                        onCheckedChange = { silentMode = it; saveNow() },
                    )
                }

                Button(
                    onClick = { viewModel.testVoiceOutput() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("test_voice_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan, contentColor = JarvisBackground),
                ) {
                    Icon(Icons.Default.RecordVoiceOver, null)
                    Spacer(Modifier.width(8.dp))
                    Text("TEST LUCKY VOICE")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WakeWordSettingsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val activeEngine by viewModel.activeWakeEngine.collectAsStateWithLifecycle()
    val engineMsg by viewModel.wakeEngineMessage.collectAsStateWithLifecycle()
    val noiseFloor by viewModel.noiseFloor.collectAsStateWithLifecycle()

    val availablePhrases = listOf("hey lucky", "lucky", "hello lucky", "okay lucky")

    JarvisHudBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                JarvisTopBar(
                    title = "Wake Word Settings",
                    subtitle = activeEngine.displayName.uppercase(),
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
                JarvisHudCard(borderColor = JarvisCyan.copy(alpha = 0.4f)) {
                    Text("ENGINE STATUS", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                    Spacer(Modifier.height(4.dp))
                    Text(engineMsg, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Adaptive ambient noise floor: ${(noiseFloor * 100).roundToInt()}% • Echo self-trigger prevention active",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JarvisTextSecondary,
                    )
                }

                JarvisHudCard {
                    Text("ENABLED WAKE PHRASES", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        availablePhrases.forEach { phrase ->
                            FilterChip(
                                selected = prefs.activeWakeWords.contains(phrase),
                                onClick = { viewModel.toggleWakeWordPhrase(phrase) },
                                label = { Text(phrase.replaceFirstChar { it.uppercase() }) },
                            )
                        }
                    }
                }

                JarvisHudCard {
                    Text(
                        "Wake Word Sensitivity: ${(prefs.wakeWordSensitivity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Slider(
                        value = prefs.wakeWordSensitivity,
                        onValueChange = { viewModel.setWakeWordSensitivity(it) },
                        valueRange = 0.25f..0.95f,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Command Listening Timeout: ${prefs.listeningTimeoutSec} seconds",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Slider(
                        value = prefs.listeningTimeoutSec.toFloat(),
                        onValueChange = { viewModel.setListeningTimeout(it.roundToInt()) },
                        valueRange = 4f..20f,
                    )
                    SettingSwitchRow(
                        title = "Continuous Conversation Mode",
                        subtitle = "Keep listening for follow-up commands without repeating 'Hey Lucky'",
                        checked = prefs.continuousConversationMode,
                        onCheckedChange = { viewModel.setContinuousMode(it) },
                    )
                }

                JarvisHudCard {
                    Text("DEFAULT DIGITAL ASSISTANT", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "You can optionally set Lucky as Android's default Assist app (power/corner swipe trigger). Note: Android restricts third-party lock-screen wake word bypasses for device security.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JarvisTextSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        },
                        border = BorderStroke(1.dp, JarvisCyan),
                    ) {
                        Icon(Icons.Default.Settings, null, tint = JarvisCyan)
                        Spacer(Modifier.width(6.dp))
                        Text("Open Default Assistant Settings", color = JarvisCyan)
                    }
                }
            }
        }
    }
}

@Composable
fun AccessibilitySettingsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val connected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()
    val currentPkg by viewModel.currentActivePackage.collectAsStateWithLifecycle()
    val numbersVisible by viewModel.numbersOverlayVisible.collectAsStateWithLifecycle()
    val gridVisible by viewModel.gridOverlayVisible.collectAsStateWithLifecycle()
    val floatingHudVisible by viewModel.floatingHudVisible.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    JarvisHudBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                JarvisTopBar(
                    title = "Accessibility & Overlays",
                    subtitle = "LUCKY ACCESSIBILITY ENGINE",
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
                JarvisHudCard(
                    borderColor = if (connected) JarvisGreen.copy(alpha = 0.6f) else JarvisAmber.copy(alpha = 0.6f),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Service Connection", style = MaterialTheme.typography.titleMedium)
                        StatusPill(
                            label = if (connected) "CONNECTED" else "INACTIVE",
                            color = if (connected) JarvisGreen else JarvisAmber,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Current Foreground Package: ${currentPkg.ifBlank { "Unavailable until connected" }}",
                        style = MaterialTheme.typography.labelMedium,
                        color = JarvisTextSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { context.startActivity(viewModel.permissionManager.buildAccessibilitySettingsIntent()) },
                        colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan, contentColor = JarvisBackground),
                    ) {
                        Text(if (connected) "Manage in Android Settings" else "Enable Lucky Accessibility Service")
                    }
                }

                JarvisHudCard {
                    SettingSwitchRow(
                        title = "Floating Cross-App HUD Pill",
                        subtitle = "Show draggable Lucky mic & number overlay pill over any app",
                        checked = floatingHudVisible,
                        enabled = connected,
                        onCheckedChange = { viewModel.toggleFloatingHud(it) },
                    )
                    Spacer(Modifier.height(10.dp))
                    SettingSwitchRow(
                        title = "Numbered Touch Overlay",
                        subtitle = "Show Voice Access-style #1, #2... badges over clickable items",
                        checked = numbersVisible,
                        enabled = connected,
                        onCheckedChange = { viewModel.toggleNumberOverlay(it) },
                    )
                    Spacer(Modifier.height(10.dp))
                    SettingSwitchRow(
                        title = "3x4 Coordinate Grid Overlay",
                        subtitle = "Overlay numbered zones (1-12) for custom canvas controls",
                        checked = gridVisible,
                        enabled = connected,
                        onCheckedChange = { viewModel.toggleGridOverlay(it) },
                    )
                    Spacer(Modifier.height(10.dp))
                    SettingSwitchRow(
                        title = "Reduced HUD Motion",
                        subtitle = "Simplifies rotating energy rings & orbital particles for accessibility and battery",
                        checked = prefs.reducedMotion,
                        onCheckedChange = { viewModel.setReducedMotion(it) },
                    )
                }
            }
        }
    }
}

@Composable
fun PrivacySecurityScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()

    JarvisHudBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                JarvisTopBar(
                    title = "Privacy & Security",
                    subtitle = "ZERO-CLOUD LOCAL GUARDRAILS",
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
                    JarvisHudCard(borderColor = JarvisGreen.copy(alpha = 0.5f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Shield, null, tint = JarvisGreen)
                            Spacer(Modifier.width(10.dp))
                            Text("Zero Audio Recording Guarantee", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Microphone PCM frames are processed strictly in RAM and discarded immediately. Password fields and OTP inputs are automatically skipped by JarvisAccessibilityService.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = JarvisTextSecondary,
                        )
                    }
                }

                item {
                    JarvisHudCard {
                        SettingSwitchRow(
                            title = "Save Local Command History",
                            subtitle = "Store executed command text locally in encrypted-sandbox Room DB",
                            checked = prefs.saveCommandHistory,
                            onCheckedChange = { viewModel.setSaveHistory(it) },
                        )
                        Spacer(Modifier.height(10.dp))
                        SettingSwitchRow(
                            title = "Confirm Messaging & Follow Actions",
                            subtitle = "Always pause and ask before sending WhatsApp messages or following profiles",
                            checked = prefs.requireConfirmationForSocialAndMessaging,
                            onCheckedChange = { viewModel.setRequireConfirmation(it) },
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { viewModel.emergencyStop() },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = JarvisRed, contentColor = Color.White),
                        ) {
                            Icon(Icons.Default.Stop, null)
                            Spacer(Modifier.width(8.dp))
                            Text("TRIGGER EMERGENCY STOP")
                        }
                    }
                }

                item {
                    Text("EXCLUDED SENSITIVE APPLICATIONS", style = MaterialTheme.typography.labelLarge, color = JarvisCyan)
                    Text(
                        "Lucky disables screen reading and tapping inside excluded packages.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JarvisTextSecondary,
                    )
                }

                items(installedApps.take(25), key = { it.packageName }) { app ->
                    val excluded = prefs.excludedPackages.contains(app.packageName)
                    JarvisHudCard {
                        SettingSwitchRow(
                            title = app.label,
                            subtitle = app.packageName,
                            checked = excluded,
                            onCheckedChange = { viewModel.toggleExcludedPackage(app.packageName) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AboutScreen(
    onBack: () -> Unit,
) {
    JarvisHudBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                JarvisTopBar(
                    title = "About Lucky",
                    subtitle = "BUILD 1.0 • OFFLINE VOICE ENGINE",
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
                JarvisHudCard(borderColor = JarvisCyan.copy(alpha = 0.5f)) {
                    Text("Lucky Hands-Free Voice Assistant", style = MaterialTheme.typography.headlineMedium, color = JarvisCyan)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Designed for privacy-first, zero-subscription hands-free Android control across English, Hindi, and Hinglish.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                JarvisHudCard {
                    Text("CORE ARCHITECTURE & LICENSES", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                    Spacer(Modifier.height(6.dp))
                    Text("• Vosk Offline Speech & Grammar KWS (Apache-2.0)", style = MaterialTheme.typography.bodyMedium)
                    Text("• Sherpa-ONNX Zipformer KWS Adapter (Apache-2.0)", style = MaterialTheme.typography.bodyMedium)
                    Text("• Android AccessibilityService + TYPE_ACCESSIBILITY_OVERLAY", style = MaterialTheme.typography.bodyMedium)
                    Text("• Room Database + Jetpack DataStore + Hilt DI", style = MaterialTheme.typography.bodyMedium)
                    Text("• Jetpack Compose Material 3 Theme", style = MaterialTheme.typography.bodyMedium)
                }
                JarvisHudCard {
                    Text("ANDROID PLATFORM NOTES", style = MaterialTheme.typography.labelSmall, color = JarvisAmber)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "• Mixed-language Hinglish recognition works best with Vosk English-India (en-IN) paired with our Hinglish normalizer.\n" +
                            "• Third-party apps like Instagram and WhatsApp update UI labels occasionally; Lucky verifies selectors dynamically and never hardcodes credentials or bypasses OS security prompts.\n" +
                            "• Lock-screen background wake-word bypass is restricted by Android OS security policies.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JarvisTextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = JarvisTextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}
