package com.lucky.jarvis.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisGreen
import com.lucky.jarvis.domain.model.AssistantOrbState
import com.lucky.jarvis.ui.animations.AudioWaveformView
import com.lucky.jarvis.ui.components.ConfirmationBanner
import com.lucky.jarvis.ui.viewmodel.JarvisViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ChatTabScreen(
    viewModel: JarvisViewModel,
    onOpenSettings: () -> Unit,
    onMicClick: () -> Unit,
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val messages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val orbState by viewModel.orbState.collectAsStateWithLifecycle()
    val liveTranscript by viewModel.liveTranscript.collectAsStateWithLifecycle()
    val waveformBars by viewModel.waveformBars.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()

    var composerText by remember { mutableStateOf("") }
    var showQuickActionsSheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.2f
    val bubbleBg = if (isDark) Color(0xFF151E33) else Color(0xFFF1F2F4)
    val userBubbleBg = if (isDark) JarvisCyan.copy(alpha = 0.20f) else Color(0xFF0D0F14)
    val userBubbleText = if (isDark) Color.White else Color.White

    val suggestionChips = remember {
        listOf(
            "play lo-fi music",
            "catch me up on today",
            "open instagram",
            "what can you do",
            "remember my desk key is in drawer",
            "15 percent of 2400",
        )
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Header matching Image 1: [Settings Circle]   [Emblem + "JARVIS" Pill]   [Clear]
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = if (isDark) Color(0xFF151E33) else Color(0xFFF3F4F6),
                modifier = Modifier
                    .size(44.dp)
                    .align(Alignment.CenterStart),
            ) {
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.Center),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.lucky_eagle_logo),
                    contentDescription = "Lucky Avatar",
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape),
                )
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isDark) Color(0xFF151E33) else Color(0xFFF3F4F6),
                ) {
                    Text(
                        text = prefs.assistantName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }

            IconButton(
                onClick = { viewModel.clearChatMessages() },
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                Icon(
                    Icons.Default.DeleteSweep,
                    contentDescription = "Clear Chat",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Chat Stream
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                val nowStr = remember {
                    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
                }
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Today $nowStr",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            items(messages, key = { it.id }) { msg ->
                if (msg.isFromUser) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp),
                            color = userBubbleBg,
                            modifier = Modifier.widthIn(max = 290.dp),
                        ) {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = userBubbleText,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp),
                            color = bubbleBg,
                            modifier = Modifier.widthIn(max = 310.dp),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                if (!msg.actionSummary.isNullOrBlank()) {
                                    Text(
                                        text = msg.actionSummary,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isDark) JarvisCyan else MaterialTheme.colorScheme.secondary,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                }
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        }
                    }
                }
            }

            // Suggestion Pills directly below intro message (Image 1)
            if (prefs.replySuggestionsEnabled) {
                item {
                    Spacer(Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        suggestionChips.forEach { suggestion ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.background,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { viewModel.submitCommand(suggestion) },
                            ) {
                                Text(
                                    text = suggestion,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Live Confirmation Banner if Green Lights triggered
            pendingConfirmation?.let { pending ->
                item {
                    ConfirmationBanner(
                        confirmation = pending,
                        onConfirm = { viewModel.respondToConfirmation(true) },
                        onCancel = { viewModel.respondToConfirmation(false) },
                    )
                }
            }
        }

        // Live Listening Indicator above composer
        if (orbState == AssistantOrbState.LISTENING || liveTranscript.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                if (liveTranscript.isNotBlank()) {
                    Text(
                        text = liveTranscript,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isDark) JarvisCyan else MaterialTheme.colorScheme.secondary,
                    )
                }
                AudioWaveformView(
                    bars = waveformBars,
                    isActive = orbState == AssistantOrbState.LISTENING,
                    accentColor = if (isDark) JarvisCyan else JarvisGreen,
                )
            }
        }

        // Bottom Pill Composer: [+] [Message...] [Mic / Send]
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = if (isDark) Color(0xFF151E33) else Color(0xFFF3F4F6),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { showQuickActionsSheet = true }) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "Quick Actions",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (composerText.isEmpty()) {
                        Text(
                            text = "Message",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BasicTextField(
                        value = composerText,
                        onValueChange = { composerText = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onBackground,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_message_input"),
                    )
                }

                if (composerText.isNotBlank()) {
                    IconButton(
                        onClick = {
                            viewModel.submitCommand(composerText)
                            composerText = ""
                        },
                        modifier = Modifier.testTag("chat_send_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send Message",
                            tint = if (isDark) JarvisCyan else MaterialTheme.colorScheme.primary,
                        )
                    }
                } else {
                    IconButton(
                        onClick = {
                            if (orbState == AssistantOrbState.LISTENING) viewModel.emergencyStop()
                            else onMicClick()
                        },
                        modifier = Modifier.testTag("chat_mic_button"),
                    ) {
                        Icon(
                            if (orbState == AssistantOrbState.LISTENING) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = "Voice Message",
                            tint = if (orbState == AssistantOrbState.LISTENING) JarvisGreen else MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
        }
    }

    if (showQuickActionsSheet) {
        ModalBottomSheet(onDismissRequest = { showQuickActionsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Quick ${prefs.assistantName} Tasks", style = MaterialTheme.typography.titleLarge)
                listOf(
                    "Show numbers",
                    "Read screen",
                    "Flashlight on",
                    "Volume badhao",
                    "Show battery percentage",
                    "Study mode",
                ).forEach { cmd ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showQuickActionsSheet = false
                                viewModel.submitCommand(cmd)
                            },
                    ) {
                        Text(
                            text = cmd,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }
        }
    }
}
