package com.lucky.jarvis.services

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.lucky.jarvis.core.notification.JarvisNotificationHelper
import com.lucky.jarvis.data.preferences.JarvisPreferencesRepository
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

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        JarvisNotificationHelper.createNotificationChannels(this)
        observeNotificationUpdates()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                voiceSessionManager.stopWakeWordLoop()
                serviceScope.launch { preferencesRepository.setWakeWordEnabled(false) }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> voiceSessionManager.pauseListening()
            ACTION_RESUME -> voiceSessionManager.resumeListening()
            ACTION_MANUAL_LISTEN -> {
                promoteToForeground("Listening for command...", false)
                voiceSessionManager.triggerManualListening()
            }
            else -> {
                promoteToForeground("Listening for 'Hey Jarvis'...", false)
                voiceSessionManager.startWakeWordLoop()
            }
        }
        return START_STICKY
    }

    private fun promoteToForeground(status: String, isPaused: Boolean) {
        val notification = JarvisNotificationHelper.buildVoiceServiceNotification(this, status, isPaused)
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
    }

    private fun observeNotificationUpdates() {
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
    }

    override fun onDestroy() {
        serviceScope.cancel()
        voiceSessionManager.stopWakeWordLoop()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
