package com.lucky.jarvis.automation

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import com.lucky.jarvis.accessibility.JarvisAccessibilityService
import com.lucky.jarvis.domain.model.ExecutionResult
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class SystemController @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    fun increaseVolume(): ExecutionResult {
        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
        val pct = getVolumePercent()
        return ExecutionResult(true, "Volume increased to $pct percent.")
    }

    fun decreaseVolume(): ExecutionResult {
        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
        val pct = getVolumePercent()
        return ExecutionResult(true, "Volume decreased to $pct percent.")
    }

    fun setVolumePercent(percent: Int): ExecutionResult {
        val clamped = percent.coerceIn(0, 100)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val target = ((clamped / 100f) * max).roundToInt().coerceIn(0, max)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
        return ExecutionResult(true, "Media volume set to $clamped percent.")
    }

    fun muteVolume(): ExecutionResult {
        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
        return ExecutionResult(true, "Media volume muted.")
    }

    fun getVolumePercent(): Int {
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return ((current * 100f) / max).roundToInt()
    }

    fun setFlashlight(enabled: Boolean): ExecutionResult {
        return runCatching {
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val lens = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && lens == CameraCharacteristics.LENS_FACING_BACK
            } ?: cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }

            if (cameraId == null) {
                return ExecutionResult(false, "No flashlight hardware found on this device.")
            }
            cameraManager.setTorchMode(cameraId, enabled)
            ExecutionResult(true, if (enabled) "Flashlight turned on." else "Flashlight turned off.")
        }.getOrElse {
            ExecutionResult(false, "Unable to toggle flashlight: ${it.message ?: "hardware busy"}")
        }
    }

    fun adjustBrightness(percentOrDelta: String): ExecutionResult {
        if (!Settings.System.canWrite(context)) {
            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                data = android.net.Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
            return ExecutionResult(
                false,
                "Opening system settings so you can authorize JARVIS to adjust screen brightness.",
            )
        }

        val current = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        val target = when {
            percentOrDelta.equals("up", true) -> (current + 50).coerceAtMost(255)
            percentOrDelta.equals("down", true) -> (current - 50).coerceAtLeast(15)
            else -> {
                val pct = percentOrDelta.toIntOrNull()?.coerceIn(5, 100) ?: 60
                ((pct / 100f) * 255f).roundToInt().coerceIn(10, 255)
            }
        }
        Settings.System.putInt(
            context.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
        )
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, target)
        val pctOut = ((target / 255f) * 100f).roundToInt()
        return ExecutionResult(true, "Screen brightness set to $pctOut percent.")
    }

    fun openWifiSettings(): ExecutionResult {
        val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Settings.Panel.ACTION_WIFI
        } else {
            Settings.ACTION_WIFI_SETTINGS
        }
        return startSettingsAction(action, "Opening Wi-Fi settings.")
    }

    fun openBluetoothSettings(): ExecutionResult =
        startSettingsAction(Settings.ACTION_BLUETOOTH_SETTINGS, "Opening Bluetooth settings.")

    fun openMobileDataSettings(): ExecutionResult =
        startSettingsAction(Settings.ACTION_DATA_ROAMING_SETTINGS, "Opening mobile data settings.")

    fun openBatterySettings(): ExecutionResult =
        startSettingsAction(Intent.ACTION_POWER_USAGE_SUMMARY, "Opening battery settings.")

    fun getBatteryStatus(): ExecutionResult {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val charging = bm.isCharging
        val suffix = if (charging) " and currently charging" else ""
        return ExecutionResult(true, "Battery level is $pct percent$suffix.")
    }

    fun tellCurrentTime(): ExecutionResult {
        val formatted = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
        return ExecutionResult(true, "The current time is $formatted.")
    }

    fun tellCurrentDate(): ExecutionResult {
        val formatted = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(Date())
        return ExecutionResult(true, "Today is $formatted.")
    }

    fun openCamera(): ExecutionResult {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ExecutionResult(true, "Opening Camera.")
        }.getOrElse {
            ExecutionResult(false, "Unable to launch Camera.")
        }
    }

    fun setAlarm(hour: Int, minute: Int, label: String = "JARVIS Alarm"): ExecutionResult {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ExecutionResult(true, "Opening clock to set alarm for ${String.format(Locale.getDefault(), "%02d:%02d", hour, minute)}.")
        }.getOrElse {
            ExecutionResult(false, "No clock app available to set an alarm.")
        }
    }

    fun startTimer(seconds: Int, label: String = "JARVIS Timer"): ExecutionResult {
        val safeSec = seconds.coerceAtLeast(1)
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, safeSec)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ExecutionResult(true, "Starting a timer for $safeSec seconds.")
        }.getOrElse {
            ExecutionResult(false, "No clock app available to start a timer.")
        }
    }

    fun openNotifications(): ExecutionResult {
        val svc = JarvisAccessibilityService.instance
            ?: return ExecutionResult(false, "Enable JARVIS Accessibility Service to open notifications by voice.")
        return if (svc.openNotifications()) {
            ExecutionResult(true, "Notification panel opened.")
        } else {
            ExecutionResult(false, "Could not open notification panel.")
        }
    }

    fun openRecents(): ExecutionResult {
        val svc = JarvisAccessibilityService.instance
            ?: return ExecutionResult(false, "Enable JARVIS Accessibility Service to show recent apps.")
        return if (svc.openRecents()) {
            ExecutionResult(true, "Recent applications opened.")
        } else {
            ExecutionResult(false, "Could not open recent applications.")
        }
    }

    fun setRingerMode(mode: String): ExecutionResult {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        if (mode.equals("silent", true) && !nm.isNotificationPolicyAccessGranted) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
            return ExecutionResult(false, "Opening Do Not Disturb settings so you can allow silent mode control.")
        }
        return runCatching {
            val targetMode = when (mode.lowercase()) {
                "silent" -> AudioManager.RINGER_MODE_SILENT
                "vibrate" -> AudioManager.RINGER_MODE_VIBRATE
                else -> AudioManager.RINGER_MODE_NORMAL
            }
            audioManager.ringerMode = targetMode
            ExecutionResult(true, "Ringer mode set to ${mode.lowercase()}.")
        }.getOrElse {
            ExecutionResult(false, "Unable to change ringer mode: ${it.message}")
        }
    }

    fun openDialer(numberOrQuery: String): ExecutionResult {
        val cleaned = numberOrQuery.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (cleaned.isBlank()) {
            val intent = Intent(Intent.ACTION_DIAL).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            return runCatching {
                context.startActivity(intent)
                ExecutionResult(true, "Opening phone dialer.")
            }.getOrElse { ExecutionResult(false, "Unable to open phone dialer.") }
        }
        val intent = Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:$cleaned")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ExecutionResult(true, "Dialer opened with $cleaned ready to call.")
        }.getOrElse { ExecutionResult(false, "No dialer app available.") }
    }

    fun openSmsComposer(recipient: String, message: String): ExecutionResult {
        val intent = Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("smsto:${android.net.Uri.encode(recipient)}")).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ExecutionResult(true, "Opened SMS draft to $recipient. Review and tap Send.")
        }.getOrElse { ExecutionResult(false, "No messaging app found.") }
    }

    fun readClipboard(): ExecutionResult {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val clip = cm.primaryClip
        val text = if (clip != null && clip.itemCount > 0) {
            clip.getItemAt(0).coerceToText(context)?.toString()?.trim().orEmpty()
        } else ""
        return if (text.isBlank()) {
            ExecutionResult(true, "Your clipboard is currently empty.")
        } else {
            ExecutionResult(true, "Clipboard contains: ${text.take(160)}")
        }
    }

    fun calculateMathExpression(rawQuery: String): ExecutionResult {
        val q = rawQuery.lowercase()
            .replace("times", "*")
            .replace("multiplied by", "*")
            .replace("into", "*")
            .replace("x", "*")
            .replace("divided by", "/")
            .replace("by", "/")
            .replace("plus", "+")
            .replace("add", "+")
            .replace("minus", "-")
            .replace("subtract", "-")

        // Percentage: "15 percent of 2400"
        Regex("(\\d+(?:\\.\\d+)?)\\s*(?:percent|%)\\s*of\\s*(\\d+(?:\\.\\d+)?)").find(q)?.let { m ->
            val pct = m.groupValues[1].toDoubleOrNull() ?: 0.0
            val base = m.groupValues[2].toDoubleOrNull() ?: 0.0
            val ans = (pct / 100.0) * base
            return ExecutionResult(true, "$pct percent of $base is ${formatNumber(ans)}.")
        }

        // Unit conversions
        Regex("(\\d+(?:\\.\\d+)?)\\s*(km|kilometers|miles|mi|kg|pounds|lbs|celsius|c|fahrenheit|f)\\s*(?:to|in)\\s*(km|kilometers|miles|mi|kg|pounds|lbs|celsius|c|fahrenheit|f)")
            .find(q)?.let { m ->
                val v = m.groupValues[1].toDoubleOrNull() ?: 0.0
                val from = m.groupValues[2]
                val to = m.groupValues[3]
                val converted: Pair<Double, String>? = when {
                    (from.startsWith("km") || from.startsWith("kilo")) && to.startsWith("mi") -> (v * 0.621371) to "miles"
                    from.startsWith("mi") && (to.startsWith("km") || to.startsWith("kilo")) -> (v * 1.60934) to "kilometers"
                    from == "kg" && (to.startsWith("pound") || to == "lbs") -> (v * 2.20462) to "pounds"
                    (from.startsWith("pound") || from == "lbs") && to == "kg" -> (v * 0.453592) to "kilograms"
                    (from == "c" || from == "celsius") && (to == "f" || to == "fahrenheit") -> ((v * 9.0 / 5.0) + 32.0) to "Fahrenheit"
                    (from == "f" || from == "fahrenheit") && (to == "c" || to == "celsius") -> ((v - 32.0) * 5.0 / 9.0) to "Celsius"
                    else -> null
                }
                if (converted != null) {
                    return ExecutionResult(true, "${formatNumber(v)} $from equals ${formatNumber(converted.first)} ${converted.second}.")
                }
            }

        // Binary arithmetic: a op b
        Regex("(-?\\d+(?:\\.\\d+)?)\\s*([+\\-*/])\\s*(-?\\d+(?:\\.\\d+)?)").find(q)?.let { m ->
            val a = m.groupValues[1].toDoubleOrNull() ?: return ExecutionResult(false, "Invalid number.")
            val op = m.groupValues[2]
            val b = m.groupValues[3].toDoubleOrNull() ?: return ExecutionResult(false, "Invalid number.")
            val result = when (op) {
                "+" -> a + b
                "-" -> a - b
                "*" -> a * b
                "/" -> if (b == 0.0) return ExecutionResult(false, "Cannot divide by zero.") else a / b
                else -> return ExecutionResult(false, "Unsupported operator.")
            }
            return ExecutionResult(true, "The answer is ${formatNumber(result)}.")
        }

        return ExecutionResult(false, "Try saying 'Calculate 25 times 48' or '15 percent of 2400'.")
    }

    private fun formatNumber(value: Double): String {
        return if (value % 1.0 == 0.0) value.toLong().toString()
        else String.format(Locale.getDefault(), "%.2f", value)
    }

    private fun startSettingsAction(action: String, successMsg: String): ExecutionResult {
        val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        return runCatching {
            context.startActivity(intent)
            ExecutionResult(true, successMsg)
        }.getOrElse {
            val fallback = Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            runCatching { context.startActivity(fallback) }
            ExecutionResult(true, "Opening Android settings.")
        }
    }
}
