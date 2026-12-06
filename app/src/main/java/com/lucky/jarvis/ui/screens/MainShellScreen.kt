package com.lucky.jarvis.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisObsidian
import com.lucky.jarvis.ui.navigation.JarvisRoute
import com.lucky.jarvis.ui.overlay.AssistantPopupActivity
import com.lucky.jarvis.ui.viewmodel.JarvisViewModel

@Composable
fun MainShellScreen(
    viewModel: JarvisViewModel,
    onNavigate: (JarvisRoute) -> Unit,
) {
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(1) } // Default to Phone tab (Image 2), easy switch to Chat/Memory/Settings
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val isWakeRunning by viewModel.isWakeLoopRunning.collectAsStateWithLifecycle()
    val briefingText by viewModel.briefingText.collectAsStateWithLifecycle()

    var pendingActionAfterMicPerm by remember { mutableStateOf<String?>(null) }

    val micAndNotifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        viewModel.refreshPermissions()
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true || viewModel.permissionManager.hasRecordAudio()
        if (micGranted) {
            when (pendingActionAfterMicPerm) {
                "wake" -> viewModel.toggleWakeListeningService(true)
                "speak" -> viewModel.triggerManualMic()
                "popup" -> context.startActivity(AssistantPopupActivity.createIntent(context, autoListen = true))
            }
        }
        pendingActionAfterMicPerm = null
    }

    fun requestMicAndRun(action: String) {
        if (viewModel.permissionManager.hasRecordAudio()) {
            when (action) {
                "wake" -> viewModel.toggleWakeListeningService(!isWakeRunning)
                "speak" -> viewModel.triggerManualMic()
                "popup" -> context.startActivity(AssistantPopupActivity.createIntent(context, autoListen = true))
            }
        } else {
            pendingActionAfterMicPerm = action
            val perms = buildList {
                add(Manifest.permission.RECORD_AUDIO)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }.toTypedArray()
            micAndNotifLauncher.launch(perms)
        }
    }

    if (selectedTab != 1) {
        BackHandler { selectedTab = 1 }
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.2f

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            NavigationBar(
                containerColor = if (isDark) Color(0xFF0B1120) else Color(0xFFFFFFFF),
                tonalElevation = 4.dp,
                windowInsets = WindowInsets.navigationBars,
            ) {
                val itemColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onBackground,
                    selectedTextColor = MaterialTheme.colorScheme.onBackground,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    indicatorColor = if (isDark) JarvisCyan.copy(alpha = 0.16f) else Color(0xFFEFF1F5),
                )
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = {
                        Icon(
                            if (selectedTab == 0) Icons.Default.ChatBubble else Icons.Default.ChatBubbleOutline,
                            contentDescription = "Chat",
                        )
                    },
                    label = { Text("Chat") },
                    colors = itemColors,
                    modifier = Modifier.testTag("tab_chat"),
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = {
                        Icon(
                            if (selectedTab == 1) Icons.Default.PhoneAndroid else Icons.Outlined.PhoneAndroid,
                            contentDescription = "Phone",
                        )
                    },
                    label = { Text("Phone") },
                    colors = itemColors,
                    modifier = Modifier.testTag("tab_phone"),
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = {
                        Icon(
                            if (selectedTab == 2) Icons.Default.Memory else Icons.Outlined.Memory,
                            contentDescription = "Memory",
                        )
                    },
                    label = { Text("Memory") },
                    colors = itemColors,
                    modifier = Modifier.testTag("tab_memory"),
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = {
                        Icon(
                            if (selectedTab == 3) Icons.Default.Settings else Icons.Outlined.Settings,
                            contentDescription = "Settings",
                        )
                    },
                    label = { Text("Settings") },
                    colors = itemColors,
                    modifier = Modifier.testTag("tab_settings"),
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (selectedTab) {
                0 -> ChatTabScreen(
                    viewModel = viewModel,
                    onOpenSettings = { selectedTab = 3 },
                    onMicClick = { requestMicAndRun("speak") },
                )
                1 -> PhoneTabScreen(
                    viewModel = viewModel,
                    onWakeClick = { requestMicAndRun("wake") },
                    onSpeakNowClick = { requestMicAndRun("speak") },
                    onTestPopupClick = { requestMicAndRun("popup") },
                    onOpenChat = { selectedTab = 0 },
                    onOpenMemory = { selectedTab = 2 },
                    onOpenBriefing = { viewModel.generateAndSpeakBriefing(speakAloud = true) },
                    onNavigate = onNavigate,
                )
                2 -> MemoryTabScreen(
                    viewModel = viewModel,
                    onOpenChat = { selectedTab = 0 },
                    onOpenBriefing = { viewModel.generateAndSpeakBriefing(speakAloud = true) },
                    onOpenWakeSettings = { onNavigate(JarvisRoute.WakeWordSettings) },
                )
                3 -> SettingsTabScreen(
                    viewModel = viewModel,
                    onOpenChat = { selectedTab = 0 },
                    onOpenMemory = { selectedTab = 2 },
                    onTestPopupClick = { requestMicAndRun("popup") },
                    onNavigate = onNavigate,
                )
            }
        }
    }

    // Morning / Instant Briefing Modal (triggered by "Try Briefing" pill)
    briefingText?.let { summary ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissBriefingDialog() },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.lucky_eagle_logo),
                        contentDescription = null,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("${prefs.assistantName} Briefing")
                }
            },
            text = {
                Text(summary, style = MaterialTheme.typography.bodyLarge)
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.dismissBriefingDialog() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Text("Got it")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.generateAndSpeakBriefing(speakAloud = true) }) {
                    Text("Read Aloud")
                }
            },
        )
    }
}

/**
 * Shared top bar matching Images 2 & 3:
 * [JARVIS Emblem]   [● Jarvis Wake Pill]   [Chat] [Try Briefing]
 */
@Composable
fun JarvisPillTopBar(
    assistantName: String,
    isWakeRunning: Boolean,
    onWakePillClick: () -> Unit,
    onChatClick: () -> Unit,
    onBriefingClick: () -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.2f
    val pillBg = if (isDark) Color(0xFF141C2F) else JarvisObsidian
    val chipBg = if (isDark) Color(0xFF182238) else Color(0xFFF3F4F6)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(id = R.drawable.lucky_eagle_logo),
            contentDescription = "Lucky Eagle Emblem",
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape),
        )

        // Center Wake Status Pill ("Jarvis ●")
        Surface(
            shape = RoundedCornerShape(50),
            color = pillBg,
            border = if (isWakeRunning) BorderStroke(1.dp, JarvisGreen.copy(alpha = 0.7f)) else null,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onWakePillClick)
                .testTag("topbar_wake_pill"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.Hearing,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = assistantName.lowercase().replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isWakeRunning) JarvisGreen else Color(0xFF6B7280)),
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onChatClick) {
                Icon(
                    imageVector = Icons.Default.ChatBubbleOutline,
                    contentDescription = "Open Chat",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = chipBg,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onBriefingClick)
                    .testTag("try_briefing_button"),
            ) {
                Text(
                    text = "Try Briefing",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}
