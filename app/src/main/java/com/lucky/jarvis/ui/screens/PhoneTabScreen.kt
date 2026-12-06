package com.lucky.jarvis.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisPurple
import com.example.ui.theme.JarvisRed
import com.example.ui.theme.RainbowAmber
import com.example.ui.theme.RainbowCyan
import com.example.ui.theme.RainbowEmerald
import com.example.ui.theme.RainbowPink
import com.example.ui.theme.RainbowPurple
import com.lucky.jarvis.domain.model.AssistantOrbState
import com.lucky.jarvis.domain.model.StepExecutionStatus
import com.lucky.jarvis.ui.animations.AudioWaveformView
import com.lucky.jarvis.ui.components.ConfirmationBanner
import com.lucky.jarvis.ui.navigation.JarvisRoute
import com.lucky.jarvis.ui.viewmodel.JarvisViewModel

@Composable
fun PhoneTabScreen(
    viewModel: JarvisViewModel,
    onWakeClick: () -> Unit,
    onSpeakNowClick: () -> Unit,
    onTestPopupClick: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenMemory: () -> Unit,
    onOpenBriefing: () -> Unit,
    onNavigate: (JarvisRoute) -> Unit,
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val isWakeRunning by viewModel.isWakeLoopRunning.collectAsStateWithLifecycle()
    val isPaused by viewModel.isPaused.collectAsStateWithLifecycle()
    val orbState by viewModel.orbState.collectAsStateWithLifecycle()
    val waveformBars by viewModel.waveformBars.collectAsStateWithLifecycle()
    val assistantResponse by viewModel.assistantResponse.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val stepProgress by viewModel.stepProgress.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val accessibilityConnected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()
    val floatingHudVisible by viewModel.floatingHudVisible.collectAsStateWithLifecycle()
    val numbersVisible by viewModel.numbersOverlayVisible.collectAsStateWithLifecycle()

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.2f
    val cardColor = if (isDark) Color(0xFF111A2E) else Color(0xFFF4F5F7)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        JarvisPillTopBar(
            assistantName = prefs.assistantName,
            isWakeRunning = isWakeRunning,
            onWakePillClick = { onNavigate(JarvisRoute.WakeWordSettings) },
            onChatClick = onOpenChat,
            onBriefingClick = onOpenBriefing,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Optional Setup Pill if Accessibility is not yet enabled (matches io.jpeg setup prompt)
            if (!accessibilityConnected) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (isDark) Color(0xFF1E2028) else Color(0xFFFFF8EB),
                    border = BorderStroke(1.dp, JarvisAmber.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            context.startActivity(viewModel.permissionManager.buildAccessibilitySettingsIntent())
                        }
                        .testTag("phone_setup_accessibility_card"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Setup needed · Tap to enable Accessibility",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDark) Color(0xFFE8C17C) else Color(0xFF92400E),
                            )
                            Text(
                                text = "Required for home/app voice popup, scrolling & numbered taps.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = JarvisAmber,
                        )
                    }
                }
            }

            // Big Obsidian Hero Pill: "Wake up JARVIS" (exact Image 2 centerpiece!)
            Button(
                onClick = onWakeClick,
                shape = RoundedCornerShape(30.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isWakeRunning) JarvisGreen else if (isDark) JarvisCyan else JarvisObsidian,
                    contentColor = if (isWakeRunning || isDark) Color(0xFF050810) else Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .testTag("wake_up_jarvis_button"),
            ) {
                Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (isWakeRunning) "Listening for 'Hey ${prefs.assistantName}' • Tap to Stop" else "Wake up ${prefs.assistantName}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            // Secondary Quick Action Strip: Speak Now, Home/Lock Popup, Pause/Resume
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onSpeakNowClick,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("manual_mic_button"),
                ) {
                    Icon(Icons.Default.Mic, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Speak Now")
                }
                OutlinedButton(
                    onClick = onTestPopupClick,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("launch_popup_button"),
                ) {
                    Icon(Icons.Default.OpenInNew, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Voice Popup")
                }
                if (isWakeRunning) {
                    OutlinedButton(
                        onClick = { viewModel.togglePauseResume() },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause, contentDescription = "Pause/Resume")
                    }
                    OutlinedButton(
                        onClick = { viewModel.emergencyStop() },
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, JarvisRed),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = "Stop", tint = JarvisRed)
                    }
                }
            }

            // Live Waveform & Response when active
            if (isWakeRunning || orbState == AssistantOrbState.LISTENING || stepProgress.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cardColor,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AudioWaveformView(
                            bars = waveformBars,
                            isActive = orbState == AssistantOrbState.LISTENING || (isWakeRunning && !isPaused),
                            accentColor = if (isDark) JarvisCyan else JarvisGreen,
                        )
                        Text(assistantResponse, style = MaterialTheme.typography.bodyMedium)
                        stepProgress.forEach { step ->
                            val (icon, tint) = when (step.status) {
                                StepExecutionStatus.DONE -> Icons.Default.CheckCircle to JarvisGreen
                                StepExecutionStatus.FAILED -> Icons.Default.Error to JarvisRed
                                else -> Icons.Default.HourglassTop to JarvisAmber
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(icon, null, tint = tint, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(step.label, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            pendingConfirmation?.let { pending ->
                ConfirmationBanner(
                    confirmation = pending,
                    onConfirm = { viewModel.respondToConfirmation(true) },
                    onCancel = { viewModel.respondToConfirmation(false) },
                )
            }

            // "Not sure what to do? Try this" + Rainbow-bordered Featured Card (Image 2)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Not sure what to do? Try this",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                )
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(
                        width = 1.6.dp,
                        brush = Brush.linearGradient(
                            listOf(RainbowCyan, RainbowPurple, RainbowPink, RainbowAmber, RainbowEmerald)
                        ),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { viewModel.submitCommand("play lo-fi music") }
                        .testTag("featured_lofi_card"),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Play lo-fi music",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Open YouTube and start a lo-fi mix",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // "Explore" 2-column Grid: Briefing | Try a task (Image 2)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Explore",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ExploreTile(
                        title = "Briefing",
                        subtitle = "Set up your morning summary",
                        icon = Icons.Default.WbSunny,
                        cardColor = cardColor,
                        onClick = onOpenBriefing,
                        modifier = Modifier.weight(1f),
                    )
                    ExploreTile(
                        title = "Try a task",
                        subtitle = "Learn how to use ${prefs.assistantName}",
                        icon = Icons.Default.AutoAwesome,
                        cardColor = cardColor,
                        onClick = { onNavigate(JarvisRoute.VoiceCommand) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // "What JARVIS knows" Card (Image 2)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cardColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenMemory),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Memory, contentDescription = null)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "What ${prefs.assistantName} knows",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${memories.size} ${if (memories.size == 1) "thing" else "things"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // "Connectors" Card (Image 2)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Connectors",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                )
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onNavigate(JarvisRoute.AppShortcuts) },
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Connect apps so ${prefs.assistantName} can act on them",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ConnectorBadge("W", Color(0xFF25D366)) { viewModel.submitCommand("open whatsapp") }
                            ConnectorBadge("Y", Color(0xFFFF0000)) { viewModel.submitCommand("open youtube") }
                            ConnectorBadge("I", Color(0xFFE1306C)) { viewModel.submitCommand("open instagram") }
                            ConnectorBadge("G", Color(0xFF4285F4)) { viewModel.submitCommand("open chrome") }
                            Spacer(Modifier.weight(1f))
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.background.copy(alpha = 0.7f),
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "All Apps")
                                }
                            }
                        }
                    }
                }
            }

            // Quick Overlays & Shortcuts Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (accessibilityConnected) {
                    OutlinedButton(
                        onClick = { viewModel.toggleFloatingHud(!floatingHudVisible) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Layers, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (floatingHudVisible) "Hide Pill" else "Floating Pill")
                    }
                    OutlinedButton(
                        onClick = { viewModel.toggleNumberOverlay(!numbersVisible) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.GridOn, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (numbersVisible) "Hide #" else "Numbers")
                    }
                } else {
                    OutlinedButton(
                        onClick = { onNavigate(JarvisRoute.SupportedCommands) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Supported Commands")
                    }
                    OutlinedButton(
                        onClick = { onNavigate(JarvisRoute.CustomCommands) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Custom Routines")
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun ExploreTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    cardColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardColor,
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ConnectorBadge(
    letter: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = letter,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}
