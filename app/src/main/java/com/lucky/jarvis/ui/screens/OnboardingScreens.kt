package com.lucky.jarvis.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OfflineBolt
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisBackground
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisPurple
import com.example.ui.theme.JarvisRed
import com.example.ui.theme.JarvisTextSecondary
import androidx.compose.ui.layout.ContentScale
import com.lucky.jarvis.domain.model.PermissionState
import com.lucky.jarvis.ui.components.JarvisHudBackground
import com.lucky.jarvis.ui.components.JarvisHudCard
import com.lucky.jarvis.ui.components.JarvisTopBar
import com.lucky.jarvis.ui.components.StatusPill
import com.lucky.jarvis.ui.viewmodel.JarvisViewModel
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onboardingCompleted: Boolean,
    onNavigateToWelcome: () -> Unit,
    onNavigateToDashboard: () -> Unit,
) {
    LaunchedEffect(onboardingCompleted) {
        delay(1200)
        if (onboardingCompleted) onNavigateToDashboard() else onNavigateToWelcome()
    }

    JarvisHudBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painter = painterResource(id = R.drawable.lucky_eagle_logo),
                    contentDescription = "Lucky Eagle Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(164.dp)
                        .clip(CircleShape),
                )
                Spacer(Modifier.height(22.dp))
                Text(
                    text = "LUCKY",
                    style = MaterialTheme.typography.displayLarge,
                    color = JarvisCyan,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "OFFLINE NEURAL VOICE INTERFACE",
                    style = MaterialTheme.typography.labelMedium,
                    color = JarvisTextSecondary,
                )
            }
        }
    }
}

@Composable
fun WelcomeScreen(
    onGetStarted: () -> Unit,
) {
    JarvisHudBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 24.dp, vertical = 20.dp)
                    .widthIn(max = 600.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Spacer(Modifier.height(12.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painter = painterResource(id = R.drawable.lucky_eagle_logo),
                        contentDescription = "Lucky Eagle Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(136.dp)
                            .clip(CircleShape),
                    )
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = "WELCOME TO LUCKY",
                        style = MaterialTheme.typography.headlineLarge,
                        color = JarvisCyan,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Operate your Android hands-free with offline wake-word detection, multilingual commands, and precision screen control.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = JarvisTextSecondary,
                        textAlign = TextAlign.Center,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FeatureHighlightCard(
                        icon = { Icon(Icons.Default.OfflineBolt, null, tint = JarvisCyan) },
                        title = "100% Free & Offline-Capable",
                        desc = "Zero paid APIs or subscriptions. Runs locally with Vosk & Sherpa-ONNX models.",
                    )
                    FeatureHighlightCard(
                        icon = { Icon(Icons.Default.Lock, null, tint = JarvisGreen) },
                        title = "Privacy-First Architecture",
                        desc = "Never records audio silently, skips passwords/OTPs, and asks confirmation before messaging or following.",
                    )
                    FeatureHighlightCard(
                        icon = { Icon(Icons.Default.Translate, null, tint = JarvisPurple) },
                        title = "English, Hindi & Hinglish",
                        desc = "Speak naturally: \"Open Instagram\", \"Neeche scroll karo\", or \"Volume badhao\".",
                    )
                }

                Button(
                    onClick = onGetStarted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("welcome_get_started_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JarvisCyan,
                        contentColor = JarvisBackground,
                    ),
                ) {
                    Text("INITIALIZE LUCKY", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                }
            }
        }
    }
}

@Composable
private fun FeatureHighlightCard(
    icon: @Composable () -> Unit,
    title: String,
    desc: String,
) {
    JarvisHudCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            icon()
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(desc, style = MaterialTheme.typography.bodyMedium, color = JarvisTextSecondary)
            }
        }
    }
}

@Composable
fun OnboardingScreen(
    onFinishOnboarding: () -> Unit,
    onSkip: () -> Unit,
) {
    var page by remember { mutableIntStateOf(0) }
    val pages = listOf(
        Triple(
            "HEY LUCKY WAKE WORD",
            "Say \"Hey Lucky\" anytime listening is active. Lucky plays an activation chime, responds verbally, and never triggers on its own voice.",
            Icons.Default.RecordVoiceOver,
        ),
        Triple(
            "UNIVERSAL SCREEN & APP CONTROL",
            "Say \"Show numbers\" to label every button on any screen, \"Tap 4\" to press it, or automate Instagram, WhatsApp, YouTube, and Chrome.",
            Icons.Default.AccessibilityNew,
        ),
        Triple(
            "EXPLICIT SAFETY CONFIRMATION",
            "Sensitive actions like sending a WhatsApp message or following an Instagram profile always pause and ask for your confirmation first.",
            Icons.Default.Lock,
        ),
    )
    val current = pages[page]

    JarvisHudBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = onSkip,
                        modifier = Modifier.testTag("onboarding_skip_button"),
                    ) {
                        Text("Skip", color = JarvisTextSecondary)
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Spacer(Modifier.height(16.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = current.third,
                        contentDescription = null,
                        tint = JarvisCyan,
                        modifier = Modifier.size(84.dp),
                    )
                    Spacer(Modifier.height(28.dp))
                    Text(
                        text = current.first,
                        style = MaterialTheme.typography.headlineMedium,
                        color = JarvisCyan,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = current.second,
                        style = MaterialTheme.typography.bodyLarge,
                        color = JarvisTextSecondary,
                        textAlign = TextAlign.Center,
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pages.indices.forEach { idx ->
                            StatusPill(
                                label = "${idx + 1}",
                                color = if (idx == page) JarvisCyan else JarvisTextSecondary,
                            )
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = {
                            if (page < pages.lastIndex) page++ else onFinishOnboarding()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("onboarding_next_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = JarvisCyan,
                            contentColor = JarvisBackground,
                        ),
                    ) {
                        Text(if (page < pages.lastIndex) "NEXT" else "CONFIGURE PERMISSIONS")
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionSetupScreen(
    viewModel: JarvisViewModel,
    onBack: (() -> Unit)?,
    onContinueToModels: (() -> Unit)?,
) {
    val context = LocalContext.current
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refreshPermissions()
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refreshPermissions()
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refreshPermissions()
    }
    val calendarLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refreshPermissions()
    }

    JarvisHudBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                JarvisTopBar(
                    title = "Permission Setup",
                    subtitle = "TRANSPARENT HARDWARE & ACCESSIBILITY ACCESS",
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
                    JarvisHudCard(borderColor = JarvisCyan.copy(alpha = 0.4f)) {
                        Text(
                            "Why Lucky asks for these permissions",
                            style = MaterialTheme.typography.titleMedium,
                            color = JarvisCyan,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Every permission is strictly optional or scoped to voice control. Audio is processed on-device and never saved.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = JarvisTextSecondary,
                        )
                    }
                }

                items(permissions, key = { it.id }) { item ->
                    val statusColor = when (item.state) {
                        PermissionState.GRANTED -> JarvisGreen
                        PermissionState.NOT_GRANTED -> if (item.isMandatory) JarvisRed else JarvisAmber
                        PermissionState.REQUIRED_IN_SETTINGS -> JarvisAmber
                    }
                    val statusLabel = when (item.state) {
                        PermissionState.GRANTED -> "GRANTED"
                        PermissionState.NOT_GRANTED -> "NOT GRANTED"
                        PermissionState.REQUIRED_IN_SETTINGS -> "SETTINGS REQUIRED"
                    }

                    JarvisHudCard(borderColor = statusColor.copy(alpha = 0.45f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(item.title, style = MaterialTheme.typography.titleMedium)
                            StatusPill(label = statusLabel, color = statusColor)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(item.purpose, style = MaterialTheme.typography.bodyMedium, color = JarvisTextSecondary)
                        if (item.state != PermissionState.GRANTED) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    when (item.id) {
                                        "record_audio" -> micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        "notifications" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                        "calendar" -> calendarLauncher.launch(Manifest.permission.READ_CALENDAR)
                                        "camera" -> cameraLauncher.launch(Manifest.permission.CAMERA)
                                        "accessibility" -> context.startActivity(viewModel.permissionManager.buildAccessibilitySettingsIntent())
                                        "draw_overlays" -> context.startActivity(viewModel.permissionManager.buildOverlaySettingsIntent())
                                        "notification_listener" -> context.startActivity(viewModel.permissionManager.buildNotificationListenerSettingsIntent())
                                        "write_settings" -> context.startActivity(viewModel.permissionManager.buildWriteSettingsIntent())
                                    }
                                },
                                modifier = Modifier.testTag("permission_action_${item.id}"),
                                border = BorderStroke(1.dp, JarvisCyan),
                            ) {
                                Icon(
                                    imageVector = if (item.state == PermissionState.REQUIRED_IN_SETTINGS) Icons.Default.Settings else Icons.Default.Mic,
                                    contentDescription = null,
                                    tint = JarvisCyan,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (item.state == PermissionState.REQUIRED_IN_SETTINGS) "Open Settings" else "Grant Permission",
                                    color = JarvisCyan,
                                )
                            }
                        }
                    }
                }

                if (onContinueToModels != null) {
                    item {
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = onContinueToModels,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("permissions_continue_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = JarvisCyan,
                                contentColor = JarvisBackground,
                            ),
                        ) {
                            Text("CONTINUE TO OFFLINE MODELS")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OfflineModelSetupScreen(
    viewModel: JarvisViewModel,
    onBack: (() -> Unit)?,
    onFinishSetup: (() -> Unit)?,
) {
    val models by viewModel.offlineModels.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val actionMessage by viewModel.modelActionMessage.collectAsStateWithLifecycle()

    JarvisHudBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                JarvisTopBar(
                    title = "Offline Speech Models",
                    subtitle = "VOSK & SHERPA-ONNX LOCAL ENGINE",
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
                    JarvisHudCard(borderColor = JarvisCyan.copy(alpha = 0.4f)) {
                        Text(
                            "Offline Voice & Wake Word Packs",
                            style = MaterialTheme.typography.titleMedium,
                            color = JarvisCyan,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Download lightweight Apache-2.0 models once for 100% offline 'Hey Lucky' wake-word detection and English/Hindi speech recognition. If no pack is downloaded, Lucky automatically falls back to Android's on-device speech recognizer.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = JarvisTextSecondary,
                        )
                        if (!actionMessage.isNullOrBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(actionMessage!!, style = MaterialTheme.typography.labelMedium, color = JarvisGreen)
                        }
                    }
                }

                items(models, key = { it.modelId }) { model ->
                    val isInstalled = model.status == "INSTALLED"
                    val isDownloading = model.status == "DOWNLOADING"
                    val isActive = prefs.activeVoskModelId == model.modelId

                    JarvisHudCard(
                        borderColor = if (isActive && isInstalled) JarvisCyan else JarvisTextSecondary.copy(alpha = 0.25f),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(model.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${model.engineType} • ${model.languageCode} • ${model.sizeMb} MB • ${model.license}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = JarvisCyan,
                                )
                            }
                            StatusPill(
                                label = when {
                                    isActive && isInstalled -> "ACTIVE"
                                    isInstalled -> "INSTALLED"
                                    isDownloading -> "${model.progressPercent}%"
                                    model.status == "ERROR" -> "RETRY"
                                    else -> "AVAILABLE"
                                },
                                color = when {
                                    isInstalled -> JarvisGreen
                                    isDownloading -> JarvisAmber
                                    model.status == "ERROR" -> JarvisRed
                                    else -> JarvisTextSecondary
                                },
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(model.description, style = MaterialTheme.typography.bodyMedium, color = JarvisTextSecondary)

                        if (isDownloading) {
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { model.progressPercent / 100f },
                                modifier = Modifier.fillMaxWidth(),
                                color = JarvisCyan,
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (!isInstalled && !isDownloading) {
                                Button(
                                    onClick = { viewModel.downloadModel(model) },
                                    modifier = Modifier.testTag("download_model_${model.modelId}"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = JarvisCyan,
                                        contentColor = JarvisBackground,
                                    ),
                                ) {
                                    Icon(Icons.Default.CloudDownload, null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Download (${model.sizeMb} MB)")
                                }
                            }
                            if (isInstalled) {
                                if (!isActive && model.engineType == "VOSK") {
                                    OutlinedButton(
                                        onClick = { viewModel.setActiveModel(model.modelId) },
                                        border = BorderStroke(1.dp, JarvisCyan),
                                    ) {
                                        Icon(Icons.Default.CheckCircle, null, tint = JarvisCyan)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Activate", color = JarvisCyan)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { viewModel.deleteModel(model) },
                                    border = BorderStroke(1.dp, JarvisRed.copy(alpha = 0.6f)),
                                ) {
                                    Icon(Icons.Default.Delete, null, tint = JarvisRed)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Delete", color = JarvisRed)
                                }
                            }
                        }
                    }
                }

                if (onFinishSetup != null) {
                    item {
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = onFinishSetup,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("models_enter_dashboard_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = JarvisGreen,
                                contentColor = JarvisBackground,
                            ),
                        ) {
                            Text("ENTER LUCKY")
                        }
                    }
                }
            }
        }
    }
}
