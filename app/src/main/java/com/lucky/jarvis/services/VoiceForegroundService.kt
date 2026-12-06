package com.lucky.jarvis.services

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import androidx.core.app.ServiceCompat
import com.lucky.jarvis.accessibility.AssistantOverlayPopupManager
import com.lucky.jarvis.accessibility.JarvisAccessibilityService
import com.lucky.jarvis.core.notification.JarvisNotificationHelper
import com.lucky.jarvis.core.permissions.JarvisPermissionManager
import com.lucky.jarvis.data.preferences.JarvisPreferencesRepository
import com.lucky.jarvis.domain.model.AssistantOrbState
import com.lucky.jarvis.voice.JarvisAudioRecorder
import com.lucky.jarvis.voice.VoiceSessionManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class VoiceForegroundService : Service() {

    companion object {
        const val ACTION_START = "com.lucky.jarvis.action.START_LISTENING"
        const val ACTION_STOP = "com.lucky.jarvis.action.STOP_LISTENING"
        const val ACTION_PAUSE = "com.lucky.jarvis.action.PAUSE_LISTENING"
        const val ACTION_RESUME = "com.lucky.jarvis.action.RESUME_LISTENING"
        const val ACTION_MANUAL_LISTEN = "com.lucky.jarvis.action.MANUAL_LISTEN"

        fun start(context: Context) {
            val intent = Intent(context, VoiceForegroundService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, VoiceForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    @Inject lateinit var voiceSessionManager: VoiceSessionManager
    @Inject lateinit var preferencesRepository: JarvisPreferencesRepository
    @Inject lateinit var audioRecorder: JarvisAudioRecorder
    @Inject lateinit var permissionManager: JarvisPermissionManager

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var systemPopupManager: AssistantOverlayPopupManager

    private val systemStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> voiceSessionManager.onDeviceLocked()
                Intent.ACTION_USER_PRESENT -> voiceSessionManager.onDeviceUnlocked()
                Intent.ACTION_HEADSET_PLUG,
                AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED -> voiceSessionManager.onAudioRouteChanged()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        JarvisNotificationHelper.createNotificationChannels(this)
        systemPopupManager = AssistantOverlayPopupManager(this)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_HEADSET_PLUG)
            addAction(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED)
        }
        registerReceiver(systemStateReceiver, filter)
        observeNotificationAndPopupUpdates()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                voiceSessionManager.stopWakeWordLoop()
                serviceScope.launch { preferencesRepository.setWakeWordEnabled(false) }
                systemPopupManager.hide()
                JarvisAccessibilityService.instance?.hideAssistantPopup()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> voiceSessionManager.pauseListening()
            ACTION_RESUME -> voiceSessionManager.resumeListening()
            ACTION_MANUAL_LISTEN -> {
                if (promoteToForeground("Listening for command...", false)) {
                    voiceSessionManager.triggerManualListening()
                }
            }
            ACTION_START -> {
                if (promoteToForeground("Listening for 'Hey Lucky'...", false)) {
                    voiceSessionManager.startWakeWordLoop()
                }
            }
            null -> {
                if (voiceSessionManager.wasStoppedDeliberately()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                if (promoteToForeground("Listening for 'Hey Lucky'...", false)) {
                    voiceSessionManager.startWakeWordLoop()
                }
            }
            else -> {
                if (promoteToForeground("Listening for 'Hey Lucky'...", false)) {
                    voiceSessionManager.startWakeWordLoop()
                }
            }
        }
        return START_STICKY
    }

    private fun promoteToForeground(status: String, isPaused: Boolean): Boolean {
        val hasMic = androidx.core.content.ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.RECORD_AUDIO,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        if (!hasMic) {
            serviceScope.launch { preferencesRepository.setWakeWordEnabled(false) }
            stopSelf()
            return false
        }

        val notification = JarvisNotificationHelper.buildVoiceServiceNotification(this, status, isPaused)
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceCompat.startForeground(
                    this,
                    JarvisNotificationHelper.VOICE_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
                )
            } else {
                startForeground(JarvisNotificationHelper.VOICE_NOTIFICATION_ID, notification)
            }
            true
        }.getOrElse {
            serviceScope.launch { preferencesRepository.setWakeWordEnabled(false) }
            stopSelf()
            false
        }
    }

    private fun observeNotificationAndPopupUpdates() {
        serviceScope.launch {
            combine(
                voiceSessionManager.statusHeadline,
                voiceSessionManager.isPaused,
            ) { headline, paused -> headline to paused }.collect { (headline, paused) ->
                if (voiceSessionManager.isWakeLoopRunning.value) {
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                    nm.notify(
                        JarvisNotificationHelper.VOICE_NOTIFICATION_ID,
                        JarvisNotificationHelper.buildVoiceServiceNotification(this@VoiceForegroundService, headline, paused),
                    )
                }
            }
        }

        serviceScope.launch {
            combine(
                voiceSessionManager.isOverlayPopupVisible,
                voiceSessionManager.orbState,
                audioRecorder.audioLevel,
                voiceSessionManager.liveTranscript,
                voiceSessionManager.assistantResponse,
            ) { show, orb, level, transcript, response ->
                PopupSnapshot(show, orb, level, transcript, response)
            }.collect { snap ->
                val a11y = JarvisAccessibilityService.instance
                if (!snap.show) {
                    a11y?.hideAssistantPopup()
                    systemPopupManager.hide()
                    return@collect
                }
                val micMissing = !permissionManager.hasRecordAudio()
                if (a11y != null) {
                    systemPopupManager.hide()
                    a11y.showOrUpdateAssistantPopup(
                        orbState = snap.orb,
                        audioLevel = snap.level,
                        liveTranscript = snap.transcript,
                        assistantResponse = snap.response,
                        micMissing = micMissing,
                        onDismiss = { voiceSessionManager.dismissOverlayPopup() },
                    )
                } else if (Settings.canDrawOverlays(this@VoiceForegroundService)) {
                    systemPopupManager.showOrUpdate(
                        useAccessibilityOverlay = false,
                        orbState = snap.orb,
                        audioLevel = snap.level,
                        liveTranscript = snap.transcript,
                        assistantResponse = snap.response,
                        accessibilityMissing = true,
                        micMissing = micMissing,
                        onDismiss = { voiceSessionManager.dismissOverlayPopup() },
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(systemStateReceiver) }
        serviceScope.cancel()
        systemPopupManager.hide()
        voiceSessionManager.stopWakeWordLoop()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private data class PopupSnapshot(
        val show: Boolean,
        val orb: AssistantOrbState,
        val level: Float,
        val transcript: String,
        val response: String,
    )
}
