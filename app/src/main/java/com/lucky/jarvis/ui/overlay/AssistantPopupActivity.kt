package com.lucky.jarvis.ui.overlay

import android.Manifest
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.JarvisTheme
import com.lucky.jarvis.accessibility.JarvisAccessibilityService
import com.lucky.jarvis.core.permissions.JarvisPermissionManager
import com.lucky.jarvis.domain.model.AssistantOrbState
import com.lucky.jarvis.voice.JarvisAudioRecorder
import com.lucky.jarvis.voice.VoiceSessionManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Translucent bottom-sheet Assistant Popup Activity for:
 * - Android Default Assistant trigger (ACTION_ASSIST / ACTION_VOICE_COMMAND)
 * - Lock Screen invocation (setShowWhenLocked + setTurnScreenOn)
 * - Home Screen Widget, Quick Settings Tile, and Notification "Listen" button
 */
@AndroidEntryPoint
class AssistantPopupActivity : ComponentActivity() {

    companion object {
        const val EXTRA_AUTO_LISTEN = "extra_auto_listen"

        fun createIntent(context: Context, autoListen: Boolean = true): Intent =
            Intent(context, AssistantPopupActivity::class.java).apply {
                putExtra(EXTRA_AUTO_LISTEN, autoListen)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
    }

    @Inject lateinit var voiceSessionManager: VoiceSessionManager
    @Inject lateinit var audioRecorder: JarvisAudioRecorder
    @Inject lateinit var permissionManager: JarvisPermissionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenBehavior()
        enableEdgeToEdge()

        val autoListen = intent?.getBooleanExtra(EXTRA_AUTO_LISTEN, true) ?: true

        setContent {
            val orbState by voiceSessionManager.orbState.collectAsStateWithLifecycle()
            val audioLevel by audioRecorder.audioLevel.collectAsStateWithLifecycle()
            val liveTranscript by voiceSessionManager.liveTranscript.collectAsStateWithLifecycle()
            val assistantResponse by voiceSessionManager.assistantResponse.collectAsStateWithLifecycle()
            val pendingConfirmation by voiceSessionManager.pendingConfirmation.collectAsStateWithLifecycle()
            val accessibilityConnected by JarvisAccessibilityService.isConnected.collectAsStateWithLifecycle()

            var hasMic by remember { mutableStateOf(permissionManager.hasRecordAudio()) }
            val km = remember { getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager }
            val isLocked = remember { km.isKeyguardLocked }

            val micLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { granted ->
                hasMic = granted || permissionManager.hasRecordAudio()
                if (hasMic) {
                    voiceSessionManager.triggerManualListening()
                }
            }

            LaunchedEffect(Unit) {
                if (autoListen && hasMic) {
                    voiceSessionManager.triggerManualListening()
                }
            }

            JarvisTheme(darkTheme = true) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.28f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            finish()
                        }
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    JarvisAssistantPopupCard(
                        orbState = orbState,
                        audioLevel = audioLevel,
                        liveTranscript = liveTranscript,
                        assistantResponse = assistantResponse,
                        accessibilityMissing = !accessibilityConnected,
                        micMissing = !hasMic,
                        isLockScreen = isLocked,
                        pendingConfirmation = pendingConfirmation,
                        onFixSetup = {
                            if (!hasMic) {
                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else if (!accessibilityConnected) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && km.isKeyguardLocked) {
                                    km.requestDismissKeyguard(this@AssistantPopupActivity, null)
                                }
                                startActivity(permissionManager.buildAccessibilitySettingsIntent())
                            }
                        },
                        onMicClick = {
                            if (!hasMic) {
                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else if (orbState == AssistantOrbState.LISTENING) {
                                voiceSessionManager.emergencyStop()
                            } else {
                                voiceSessionManager.triggerManualListening()
                            }
                        },
                        onSubmitText = { cmd ->
                            voiceSessionManager.submitTypedOrVoiceCommand(cmd)
                        },
                        onConfirmPending = { ok ->
                            voiceSessionManager.respondToPendingConfirmation(ok)
                        },
                        onDismiss = {
                            finish()
                        },
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {},
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (permissionManager.hasRecordAudio()) {
            voiceSessionManager.triggerManualListening()
        }
    }

    private fun configureLockScreenBehavior() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
    }
}
