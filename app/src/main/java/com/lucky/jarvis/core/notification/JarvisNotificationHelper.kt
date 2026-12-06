package com.lucky.jarvis.core.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.lucky.jarvis.services.VoiceForegroundService
import com.lucky.jarvis.ui.overlay.AssistantPopupActivity

object JarvisNotificationHelper {
    const val VOICE_CHANNEL_ID = "jarvis_voice_channel"
    const val VOICE_NOTIFICATION_ID = 1001

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                VOICE_CHANNEL_ID,
                context.getString(R.string.voice_service_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = context.getString(R.string.voice_service_channel_desc)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun buildVoiceServiceNotification(
        context: Context,
        statusText: String,
        isPaused: Boolean,
    ): Notification {
        val openAppIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = PendingIntent.getService(
            context,
            1,
            Intent(context, VoiceForegroundService::class.java).apply {
                action = VoiceForegroundService.ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val pauseResumeActionIntent = PendingIntent.getService(
            context,
            2,
            Intent(context, VoiceForegroundService::class.java).apply {
                action = if (isPaused) VoiceForegroundService.ACTION_RESUME else VoiceForegroundService.ACTION_PAUSE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        // Opens sleek popup over Lock Screen or Home Screen immediately
        val listenNowIntent = PendingIntent.getActivity(
            context,
            3,
            AssistantPopupActivity.createIntent(context, autoListen = true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(context, VOICE_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("Lucky Voice Core")
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAppIntent)
            .addAction(0, "Listen", listenNowIntent)
            .addAction(0, if (isPaused) "Resume" else "Pause", pauseResumeActionIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }
}
