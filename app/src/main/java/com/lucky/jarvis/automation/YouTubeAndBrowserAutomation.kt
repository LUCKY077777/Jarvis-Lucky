package com.lucky.jarvis.automation

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.view.KeyEvent
import com.lucky.jarvis.accessibility.GestureController
import com.lucky.jarvis.accessibility.JarvisAccessibilityService
import com.lucky.jarvis.domain.model.ExecutionResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class YouTubeAutomation @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appLauncher: AppLauncher,
) {
    companion object {
        const val YOUTUBE_PACKAGE = "com.google.android.youtube"
    }

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    fun openYouTube(): ExecutionResult {
        return when (appLauncher.launchPackage(YOUTUBE_PACKAGE, "YouTube")) {
            is AppLaunchOutcome.Launched -> ExecutionResult(true, "YouTube opened.")
            else -> {
                appLauncher.openDeepLink("https://www.youtube.com")
                ExecutionResult(true, "Opening YouTube.")
            }
        }
    }

    suspend fun searchVideos(query: String): ExecutionResult {
        val clean = query.trim()
        if (clean.isBlank()) return ExecutionResult(false, "What would you like to search on YouTube?")

        val encoded = Uri.encode(clean)
        val searchIntent = Intent(Intent.ACTION_SEARCH).apply {
            setPackage(YOUTUBE_PACKAGE)
            putExtra("query", clean)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            context.startActivity(searchIntent)
            true
        }.getOrElse {
            appLauncher.openDeepLink("https://www.youtube.com/results?search_query=$encoded", YOUTUBE_PACKAGE)
        }
        if (launched) delay(900)
        return if (launched) ExecutionResult(true, "Searching YouTube for $clean.")
        else ExecutionResult(false, "Unable to search YouTube.")
    }

    suspend fun playFirstResult(): ExecutionResult {
        val service = JarvisAccessibilityService.instance
            ?: return ExecutionResult(false, "Enable JARVIS Accessibility Service to play the first result.")
        delay(600)
        val root = service.rootInActiveWindow ?: return ExecutionResult(false, "YouTube screen not accessible.")
        val playCandidate = service.findNodeByDescription("Play video")
            ?: service.findNodeByDescription("views")
            ?: run {
                // Find first prominent clickable item in list below top search bar
                val elems = com.lucky.jarvis.accessibility.AccessibilityNodeFinder.collectInteractiveElements(root)
                elems.firstOrNull { it.first.top > 300 && it.first.right - it.first.left > 300 }?.second
            }

        return if (playCandidate != null && service.clickElement(playCandidate)) {
            ExecutionResult(true, "Playing video.")
        } else {
            ExecutionResult(false, "Couldn't find the first video result to play.")
        }
    }

    fun pauseMedia(): ExecutionResult {
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE)
        return ExecutionResult(true, "Media paused.")
    }

    fun resumeMedia(): ExecutionResult {
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
        return ExecutionResult(true, "Media resumed.")
    }

    fun nextVideo(): ExecutionResult {
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        return ExecutionResult(true, "Skipping to next track or video.")
    }

    fun previousVideo(): ExecutionResult {
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        return ExecutionResult(true, "Returning to previous track or video.")
    }

    suspend fun skipForward10Seconds(): ExecutionResult {
        val service = JarvisAccessibilityService.instance
        if (service != null) {
            val fastForwardBtn = service.findNodeByDescription("Fast forward")
                ?: service.findNodeByDescription("Forward 10 seconds")
            if (fastForwardBtn != null && service.clickElement(fastForwardBtn)) {
                return ExecutionResult(true, "Skipped forward 10 seconds.")
            }
            val metrics = GestureController.getScreenMetrics(service)
            val rightX = metrics.widthPixels * 0.78f
            val playerY = metrics.heightPixels * 0.24f
            GestureController.tapAt(service, rightX, playerY)
            delay(80)
            GestureController.tapAt(service, rightX, playerY)
            return ExecutionResult(true, "Skipped forward 10 seconds.")
        }
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)
        return ExecutionResult(true, "Skipped forward.")
    }

    suspend fun likeCurrentVideo(): ExecutionResult {
        val service = JarvisAccessibilityService.instance
            ?: return ExecutionResult(false, "Enable JARVIS Accessibility Service to like videos.")
        val likeBtn = service.findNodeByDescription("like this video")
            ?: service.findNodeByDescription("Like")
            ?: service.findNodeByText("Like")
            ?: return ExecutionResult(false, "Could not find the Like button on screen.")
        return if (service.clickElement(likeBtn)) ExecutionResult(true, "Liked.")
        else ExecutionResult(false, "Unable to tap Like.")
    }

    suspend fun toggleFullscreen(): ExecutionResult {
        val service = JarvisAccessibilityService.instance
            ?: return ExecutionResult(false, "Enable JARVIS Accessibility Service to toggle fullscreen.")
        val btn = service.findNodeByDescription("Enter fullscreen")
            ?: service.findNodeByDescription("Exit fullscreen")
            ?: service.findNodeByDescription("Fullscreen")
            ?: return ExecutionResult(false, "Fullscreen toggle button not visible.")
        return if (service.clickElement(btn)) ExecutionResult(true, "Toggled fullscreen.")
        else ExecutionResult(false, "Could not toggle fullscreen.")
    }

    suspend fun toggleCaptions(): ExecutionResult {
        val service = JarvisAccessibilityService.instance
            ?: return ExecutionResult(false, "Enable JARVIS Accessibility Service to toggle captions.")
        val btn = service.findNodeByDescription("Captions")
            ?: service.findNodeByDescription("Subtitles")
            ?: return ExecutionResult(false, "Captions button not visible on player.")
        return if (service.clickElement(btn)) ExecutionResult(true, "Toggled captions.")
        else ExecutionResult(false, "Could not toggle captions.")
    }

    private fun dispatchMediaKey(keyCode: Int) {
        val eventTime = SystemClock.uptimeMillis()
        audioManager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0))
        audioManager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0))
    }
}

@Singleton
class BrowserAutomation @Inject constructor(
    private val appLauncher: AppLauncher,
) {
    companion object {
        const val CHROME_PACKAGE = "com.android.chrome"
    }

    fun openChrome(): ExecutionResult {
        return when (appLauncher.launchPackage(CHROME_PACKAGE, "Chrome")) {
            is AppLaunchOutcome.Launched -> ExecutionResult(true, "Chrome opened.")
            else -> {
                appLauncher.openDeepLink("https://www.google.com")
                ExecutionResult(true, "Browser opened.")
            }
        }
    }

    fun searchGoogle(query: String): ExecutionResult {
        val clean = query.trim()
        if (clean.isBlank()) return ExecutionResult(false, "What would you like to search on Google?")
        val url = "https://www.google.com/search?q=${Uri.encode(clean)}"
        val ok = appLauncher.openDeepLink(url, CHROME_PACKAGE.takeIf { appLauncher.isPackageInstalled(it) })
        return if (ok) ExecutionResult(true, "Searching Google for $clean.")
        else ExecutionResult(false, "Unable to open browser search.")
    }

    fun openWebsite(rawUrl: String): ExecutionResult {
        var url = rawUrl.trim().replace(" dot ", ".").replace(" ", "")
        if (url.isBlank()) return ExecutionResult(false, "Which website should I open?")
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "https://$url"
        }
        val ok = appLauncher.openDeepLink(url, CHROME_PACKAGE.takeIf { appLauncher.isPackageInstalled(it) })
        return if (ok) ExecutionResult(true, "Opening $url.")
        else ExecutionResult(false, "Could not open website $url.")
    }
}
