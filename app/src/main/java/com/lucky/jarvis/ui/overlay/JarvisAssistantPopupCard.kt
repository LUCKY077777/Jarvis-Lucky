package com.lucky.jarvis.ui.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lucky.jarvis.domain.model.AssistantOrbState
import com.lucky.jarvis.domain.model.PendingConfirmation
import kotlin.math.sin

/**
 * Sleek dark glassmorphic bottom popup card modeled after io.jpeg,
 * enhanced with JARVIS telemetry, live 5-dot waveform, setup warning banner,
 * inline keyboard fallback, lock-screen badge, and confirmation controls.
 */
@Composable
fun JarvisAssistantPopupCard(
    orbState: AssistantOrbState,
    audioLevel: Float,
    liveTranscript: String,
    assistantResponse: String,
    accessibilityMissing: Boolean,
    micMissing: Boolean,
    isLockScreen: Boolean,
    pendingConfirmation: PendingConfirmation?,
    onFixSetup: () -> Unit,
    onMicClick: () -> Unit,
    onSubmitText: (String) -> Unit,
    onConfirmPending: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showKeyboardInput by remember { mutableStateOf(false) }
    var typedCommand by remember { mutableStateOf("") }

    val statusDotColor = when (orbState) {
        AssistantOrbState.LISTENING -> Color(0xFF7BE495)
        AssistantOrbState.PROCESSING, AssistantOrbState.EXECUTING -> Color(0xFF00E5FF)
        AssistantOrbState.SUCCESS -> Color(0xFF00E676)
        AssistantOrbState.ERROR -> Color(0xFFFF5252)
        AssistantOrbState.PAUSED -> Color(0xFF94A3B8)
        AssistantOrbState.IDLE -> Color(0xFF7BE495)
    }

    val statusTitle = when (orbState) {
        AssistantOrbState.LISTENING -> "Listening"
        AssistantOrbState.PROCESSING -> "Thinking"
        AssistantOrbState.EXECUTING -> "Executing"
        AssistantOrbState.SUCCESS -> "Done"
        AssistantOrbState.ERROR -> "Check input"
        AssistantOrbState.PAUSED -> "Paused"
        AssistantOrbState.IDLE -> "Ready"
    }

    val transition = rememberInfiniteTransition(label = "popup_dots")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_phase",
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = Color(0xFF14171D),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    statusDotColor.copy(alpha = 0.55f),
                    Color(0xFF2B313F),
                    Color(0xFF00E5FF).copy(alpha = 0.35f),
                )
            ),
        ),
        shadowElevation = 16.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top Status Row (matches io.jpeg header cleanly)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(statusDotColor),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = statusTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFF3F4F6),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "• Lucky",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF9CA3AF),
                    )
                    if (isLockScreen) {
                        Spacer(Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF232834))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Icon(
                                Icons.Default.LockOpen,
                                contentDescription = null,
                                tint = Color(0xFF00E5FF),
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Lock Screen",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF00E5FF),
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("popup_close_button"),
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Close popup",
                        tint = Color(0xFF9CA3AF),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Setup Needed Warning Banner (exact match to io.jpeg!)
            AnimatedVisibility(visible = accessibilityMissing || micMissing) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onFixSetup)
                        .testTag("popup_setup_banner"),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF1A1D24),
                    border = BorderStroke(1.dp, Color(0xFF9B7B4F)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = "Setup needed",
                            tint = Color(0xFFE0B46A),
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Setup needed · Tap to fix",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFE8C17C),
                            )
                            Spacer(Modifier.height(2.dp))
                            val issueText = when {
                                micMissing && accessibilityMissing -> "• Mic & Accessibility permissions are off"
                                micMissing -> "• Microphone permission is off"
                                else -> "• Accessibility permission is off"
                            }
                            Text(
                                text = issueText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFD1D5DB),
                            )
                        }
                    }
                }
            }

            // Live response or Green Lights confirmation
            if (pendingConfirmation != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF1D222D),
                    border = BorderStroke(1.dp, Color(0xFFE0B46A)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = pendingConfirmation.prompt,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFF3F4F6),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onConfirmPending(false) },
                                modifier = Modifier.weight(1f),
                                border = BorderStroke(1.dp, Color(0xFFFF5252)),
                            ) {
                                Text("Cancel", color = Color(0xFFFF5252))
                            }
                            Button(
                                onClick = { onConfirmPending(true) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF8BE2A4),
                                    contentColor = Color(0xFF0E1318),
                                ),
                            ) {
                                Text("Confirm")
                            }
                        }
                    }
                }
            } else if (assistantResponse.isNotBlank() && orbState != AssistantOrbState.LISTENING) {
                Text(
                    text = assistantResponse,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFD1D5DB),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Optional inline typing bar
            AnimatedVisibility(visible = showKeyboardInput) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = typedCommand,
                        onValueChange = { typedCommand = it },
                        placeholder = { Text("Type command...", color = Color(0xFF9CA3AF)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF7BE495),
                            unfocusedBorderColor = Color(0xFF374151),
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            if (typedCommand.isNotBlank()) {
                                onSubmitText(typedCommand)
                                typedCommand = ""
                                showKeyboardInput = false
                            }
                        },
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF7BE495)),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send command",
                            tint = Color(0xFF0E1318),
                        )
                    }
                }
            }

            // Bottom Waveform + Listening Pill + Glowing Circular Mic Button (matches io.jpeg!)
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = Color(0xFF1F232B),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 5 Animated Dots
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(5) { idx ->
                            val isActive = orbState == AssistantOrbState.LISTENING ||
                                orbState == AssistantOrbState.PROCESSING
                            val wave = if (isActive) {
                                ((sin(phase + idx * 0.85f) + 1f) * 0.5f) * (0.4f + audioLevel * 0.6f)
                            } else 0.15f
                            val dotSize = (5f + wave * 3.5f).dp
                            Box(
                                modifier = Modifier
                                    .size(dotSize)
                                    .clip(CircleShape)
                                    .background(statusDotColor.copy(alpha = 0.6f + wave * 0.4f)),
                            )
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    Text(
                        text = when {
                            liveTranscript.isNotBlank() -> liveTranscript
                            orbState == AssistantOrbState.LISTENING -> "Listening..."
                            orbState == AssistantOrbState.PROCESSING -> "Understanding..."
                            orbState == AssistantOrbState.EXECUTING -> "Working on it..."
                            else -> "Tap mic to speak..."
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFE5E7EB),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )

                    IconButton(
                        onClick = { showKeyboardInput = !showKeyboardInput },
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            Icons.Default.Keyboard,
                            contentDescription = "Type command",
                            tint = Color(0xFF9CA3AF),
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    Spacer(Modifier.width(4.dp))

                    // Mint-Green / Cyan Circular Mic Button (matches io.jpeg!)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (orbState == AssistantOrbState.LISTENING) Color(0xFF8BE2A4)
                                else Color(0xFF00E5FF)
                            )
                            .clickable(onClick = onMicClick)
                            .testTag("popup_mic_button"),
                    ) {
                        Icon(
                            imageVector = if (orbState == AssistantOrbState.LISTENING) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = "Microphone toggle",
                            tint = Color(0xFF0E1318),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}
