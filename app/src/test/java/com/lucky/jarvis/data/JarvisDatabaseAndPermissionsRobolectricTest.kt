package com.lucky.jarvis.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lucky.jarvis.core.permissions.JarvisPermissionManager
import com.lucky.jarvis.data.database.CommandHistoryEntity
import com.lucky.jarvis.data.database.CustomCommandEntity
import com.lucky.jarvis.data.database.JarvisDatabase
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
        assertEquals(5, items.size)
        assertTrue(items.any { it.id == "record_audio" && it.isMandatory })
        assertTrue(items.any { it.id == "accessibility" && it.isMandatory })
    }
}
