package com.lucky.jarvis.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lucky.jarvis.core.memory.CalendarAndNotificationHelper
import com.lucky.jarvis.core.permissions.JarvisPermissionManager
import com.lucky.jarvis.data.database.ChatMessageEntity
import com.lucky.jarvis.data.database.CommandHistoryEntity
import com.lucky.jarvis.data.database.CustomCommandEntity
import com.lucky.jarvis.data.database.JarvisDatabase
import com.lucky.jarvis.data.database.MemoryItemEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class JarvisDatabaseAndPermissionsRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: JarvisDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, JarvisDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `custom commands and history persist locally in Room`() = runTest {
        val cmdDao = db.customCommandDao()
        val id = cmdDao.insert(
            CustomCommandEntity(
                triggerPhrase = "study mode",
                description = "Calculator + low volume",
                actionsJson = "[]",
            )
        )
        assertTrue(id > 0)
        val stored = cmdDao.observeAll().first()
        assertEquals(1, stored.size)
        assertEquals("study mode", stored.first().triggerPhrase)

        val histDao = db.commandHistoryDao()
        histDao.insert(
            CommandHistoryEntity(
                rawTranscript = "Volume badhao",
                normalizedCommand = "volume badhao",
                category = "SYSTEM_CONTROL",
                targetApp = null,
                status = "SUCCESS",
                responseText = "Volume increased.",
            )
        )
        val history = histDao.observeRecent().first()
        assertEquals(1, history.size)
        assertEquals("SUCCESS", history.first().status)
    }

    @Test
    fun `permission manager reports structured dashboard items`() {
        val manager = JarvisPermissionManager(context)
        val items = manager.getPermissionDashboardItems()
        assertEquals(8, items.size)
        assertTrue(items.any { it.id == "record_audio" && it.isMandatory })
        assertTrue(items.any { it.id == "accessibility" && it.isMandatory })
        assertTrue(items.any { it.id == "draw_overlays" })
        assertTrue(items.any { it.id == "calendar" })
        assertTrue(items.any { it.id == "notification_listener" })
    }

    @Test
    fun `system controller evaluates offline math and unit conversions`() {
        val controller = com.lucky.jarvis.automation.SystemController(context)
        val pct = controller.calculateMathExpression("what is 15 percent of 2400")
        assertTrue(pct.success)
        assertTrue(pct.message.contains("360"))

        val mult = controller.calculateMathExpression("calculate 25 times 48")
        assertTrue(mult.success)
        assertTrue(mult.message.contains("1200"))

        val kmToMiles = controller.calculateMathExpression("convert 10 km to miles")
        assertTrue(kmToMiles.success)
        assertTrue(kmToMiles.message.contains("6.21"))
    }

    @Test
    fun `memory and chat tables persist and OTP notifications are rejected`() = runTest {
        val memDao = db.memoryDao()
        val memId = memDao.insert(
            MemoryItemEntity(
                title = "Team standup at 10 AM",
                content = "Daily sync",
                source = "USER",
                category = "PLAN",
            )
        )
        assertTrue(memId > 0)
        val memories = memDao.observeAll().first()
        assertEquals(1, memories.size)
        assertEquals("Team standup at 10 AM", memories.first().title)

        val chatDao = db.chatMessageDao()
        chatDao.insert(ChatMessageEntity(isFromUser = true, text = "Catch me up on today"))
        chatDao.insert(ChatMessageEntity(isFromUser = false, text = "Team standup at 10 AM"))
        val chat = chatDao.observeAll().first()
        assertEquals(2, chat.size)

        val repo = com.lucky.jarvis.data.repository.JarvisRepository(
            context = context,
            customCommandDao = db.customCommandDao(),
            historyDao = db.commandHistoryDao(),
            aliasDao = db.appAliasDao(),
            modelDao = db.offlineModelDao(),
            memoryDao = memDao,
            chatMessageDao = chatDao,
            okHttpClient = okhttp3.OkHttpClient(),
            json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true },
        )
        val helper = CalendarAndNotificationHelper(context, repo)
        helper.addCapturedNotification("com.bank.app", "Bank", "Your OTP is 482910. Do not share.")
        helper.addCapturedNotification("com.whatsapp", "Rahul", "See you at 5 PM")
        val cached = helper.recentNotifications.first()
        assertEquals(1, cached.size)
        assertEquals("Rahul", cached.first().title)
    }
}
