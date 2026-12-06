package com.lucky.jarvis

import android.app.Application
import com.lucky.jarvis.core.notification.JarvisNotificationHelper
import com.lucky.jarvis.data.repository.JarvisRepository
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class JarvisApplication : Application() {

    @Inject lateinit var repository: JarvisRepository
    @Inject lateinit var appScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        JarvisNotificationHelper.createNotificationChannels(this)
        appScope.launch {
            repository.ensureSeeded()
        }
    }
}
