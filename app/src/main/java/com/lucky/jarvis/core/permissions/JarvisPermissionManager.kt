package com.lucky.jarvis.core.permissions

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat
import com.lucky.jarvis.accessibility.JarvisAccessibilityService
import com.lucky.jarvis.domain.model.PermissionState
import com.lucky.jarvis.domain.model.PermissionStatusItem
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JarvisPermissionManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun hasRecordAudio(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun hasNotifications(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun hasCamera(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    fun canWriteSystemSettings(): Boolean = Settings.System.canWrite(context)

    fun isAccessibilityServiceEnabled(): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return false
        val enabledServices = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        val expectedComponent = "${context.packageName}/${JarvisAccessibilityService::class.java.name}"
        if (enabledServices.any { it.resolveInfo?.serviceInfo?.let { si -> "${si.packageName}/${si.name}" } == expectedComponent }) {
            return true
        }
        val flatSetting = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        return flatSetting.split(':').any {
            it.equals(expectedComponent, ignoreCase = true) ||
                it.endsWith(JarvisAccessibilityService::class.java.simpleName)
        }
    }

    fun getPermissionDashboardItems(): List<PermissionStatusItem> = listOf(
        PermissionStatusItem(
            id = "record_audio",
            title = "Microphone Access",
            description = if (hasRecordAudio()) "Granted" else "Not granted",
            purpose = "Required to detect 'Hey Jarvis' offline and transcribe your voice commands locally without saving audio.",
            state = if (hasRecordAudio()) PermissionState.GRANTED else PermissionState.NOT_GRANTED,
            isMandatory = true,
        ),
        PermissionStatusItem(
            id = "accessibility",
            title = "JARVIS Accessibility Engine",
            description = if (isAccessibilityServiceEnabled()) "Active" else "Required in Android Settings",
            purpose = "Enables hands-free tapping, scrolling, typing, numbered screen overlays, and app navigation.",
            state = if (isAccessibilityServiceEnabled()) PermissionState.GRANTED else PermissionState.REQUIRED_IN_SETTINGS,
            isMandatory = true,
        ),
        PermissionStatusItem(
            id = "notifications",
            title = "Foreground Notification",
            description = if (hasNotifications()) "Granted" else "Recommended on Android 13+",
            purpose = "Displays the persistent microphone status notification with quick Pause and Stop controls.",
            state = if (hasNotifications()) PermissionState.GRANTED else PermissionState.NOT_GRANTED,
            isMandatory = false,
        ),
        PermissionStatusItem(
            id = "camera",
            title = "Camera / Flashlight Hardware",
            description = if (hasCamera()) "Granted" else "Optional",
            purpose = "Used only when controlling flashlight or launching quick camera commands.",
            state = if (hasCamera()) PermissionState.GRANTED else PermissionState.NOT_GRANTED,
            isMandatory = false,
        ),
        PermissionStatusItem(
            id = "write_settings",
            title = "Modify System Brightness",
            description = if (canWriteSystemSettings()) "Granted" else "Optional in Settings",
            purpose = "Allows JARVIS to adjust screen brightness by voice when explicitly authorized.",
            state = if (canWriteSystemSettings()) PermissionState.GRANTED else PermissionState.REQUIRED_IN_SETTINGS,
            isMandatory = false,
        ),
    )

    fun buildAccessibilitySettingsIntent(): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun buildWriteSettingsIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun buildAppDetailsIntent(): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
}
