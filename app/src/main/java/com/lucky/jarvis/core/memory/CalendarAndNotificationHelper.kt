package com.lucky.jarvis.core.memory

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.lucky.jarvis.data.database.MemoryItemEntity
import com.lucky.jarvis.data.preferences.JarvisPreferences
import com.lucky.jarvis.data.repository.JarvisRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class CapturedNotificationSummary(
    val appName: String,
    val title: String,
    val body: String,
    val timestamp: Long,
)

@Singleton
class CalendarAndNotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: JarvisRepository,
) {
    private val _recentNotifications = MutableStateFlow<List<CapturedNotificationSummary>>(emptyList())
    val recentNotifications: StateFlow<List<CapturedNotificationSummary>> = _recentNotifications.asStateFlow()

    fun addCapturedNotification(appName: String, title: String, body: String) {
        val combined = "$title $body".lowercase()
        // Never keep OTPs / verification codes / banking PINs
        val isOneTimeCode = Regex("\\b\\d{4,8}\\b").containsMatchIn(combined) &&
            (combined.contains("otp") || combined.contains("code") || combined.contains("verification") || combined.contains("pin"))
        if (isOneTimeCode) return

        val current = _recentNotifications.value.toMutableList()
        current.add(0, CapturedNotificationSummary(appName, title, body.take(140), System.currentTimeMillis()))
        _recentNotifications.value = current.take(15)
    }

    suspend fun syncTodayCalendarToMemory(): Int = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            return@withContext 0
        }
        val calStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }.timeInMillis
        val calEnd = calStart + 24L * 60L * 60L * 1000L

        val items = mutableListOf<MemoryItemEntity>()
        val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())

        runCatching {
            val projection = arrayOf(
                CalendarContract.Events.TITLE,
                CalendarContract.Events.DTSTART,
                CalendarContract.Events.EVENT_LOCATION,
            )
            val selection = "${CalendarContract.Events.DTSTART} >= ? AND ${CalendarContract.Events.DTSTART} <= ?"
            val args = arrayOf(calStart.toString(), calEnd.toString())
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                selection,
                args,
                "${CalendarContract.Events.DTSTART} ASC",
            )?.use { cursor ->
                val titleIdx = cursor.getColumnIndex(CalendarContract.Events.TITLE)
                val startIdx = cursor.getColumnIndex(CalendarContract.Events.DTSTART)
                val locIdx = cursor.getColumnIndex(CalendarContract.Events.EVENT_LOCATION)
                while (cursor.moveToNext() && items.size < 10) {
                    val title = cursor.getString(titleIdx)?.trim().orEmpty()
                    val startMs = cursor.getLong(startIdx)
                    val loc = cursor.getString(locIdx)?.trim().orEmpty()
                    if (title.isNotBlank()) {
                        val timeStr = timeFmt.format(Date(startMs))
                        items.add(
                            MemoryItemEntity(
                                title = title,
                                content = if (loc.isNotBlank()) "At $loc" else "Scheduled calendar event",
                                source = "CALENDAR",
                                category = "PLAN",
                                dueTimeLabel = timeStr,
                            )
                        )
                    }
                }
            }
        }
        repository.replaceMemoriesBySource("CALENDAR", items)
        items.size
    }

    suspend fun buildMorningBriefing(prefs: JarvisPreferences): String {
        if (prefs.memoryCalendarEnabled) {
            syncTodayCalendarToMemory()
        }
        val allMemories = repository.getAllMemoriesOnce()
        val plans = allMemories.filter { it.category == "PLAN" }
        val notes = allMemories.filter { it.category == "MEMORY" }

        val now = Date()
        val timeStr = SimpleDateFormat("h:mm a", Locale.getDefault()).format(now)
        val dateStr = SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(now)
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val batteryPct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)

        return buildString {
            append("Good briefing, ${prefs.userName}. Today is $dateStr, $timeStr. ")
            append("Battery is at $batteryPct percent. ")
            if (plans.isNotEmpty()) {
                val summary = plans.take(3).joinToString("; ") {
                    if (it.dueTimeLabel.isNotBlank()) "${it.title} at ${it.dueTimeLabel}" else it.title
                }
                append("Today's plan: $summary. ")
            } else {
                append("Nothing scheduled in Today's plan yet. ")
            }
            if (notes.isNotEmpty()) {
                append("You have ${notes.size} remembered note${if (notes.size == 1) "" else "s"}, starting with: ${notes.first().title}. ")
            }
            val notifs = _recentNotifications.value
            if (prefs.memoryNotificationsEnabled && notifs.isNotEmpty()) {
                append("Recent notification from ${notifs.first().appName}: ${notifs.first().title}.")
            }
        }.trim()
    }
}
