package com.lucky.jarvis.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.util.DisplayMetrics
import android.view.WindowManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

object GestureController {

    fun getScreenMetrics(service: AccessibilityService): DisplayMetrics {
        val metrics = DisplayMetrics()
        val wm = service.getSystemService(AccessibilityService.WINDOW_SERVICE) as WindowManager
        @Suppress("DEPRECATION")
        wm.defaultDisplay?.getRealMetrics(metrics)
        if (metrics.widthPixels <= 0) metrics.widthPixels = 1080
        if (metrics.heightPixels <= 0) metrics.heightPixels = 2400
        return metrics
    }

    suspend fun performSwipe(
        service: AccessibilityService,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long = 280L,
    ): Boolean {
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val deferred = CompletableDeferred<Boolean>()
        val dispatched = service.dispatchGesture(
            gesture,
            object : AccessibilityService.GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    deferred.complete(true)
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    deferred.complete(false)
                }
            },
            null,
        )
        if (!dispatched) return false
        return withTimeoutOrNull(durationMs + 500L) { deferred.await() } ?: false
    }

    suspend fun tapAt(service: AccessibilityService, x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 45L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val deferred = CompletableDeferred<Boolean>()
        val dispatched = service.dispatchGesture(
            gesture,
            object : AccessibilityService.GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    deferred.complete(true)
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    deferred.complete(false)
                }
            },
            null,
        )
        if (!dispatched) return false
        return withTimeoutOrNull(600L) { deferred.await() } ?: false
    }

    suspend fun swipeVertical(service: AccessibilityService, scrollDown: Boolean): Boolean {
        val metrics = getScreenMetrics(service)
        val cx = metrics.widthPixels * 0.5f
        val top = metrics.heightPixels * 0.25f
        val bottom = metrics.heightPixels * 0.75f
        return if (scrollDown) {
            performSwipe(service, cx, bottom, cx, top)
        } else {
            performSwipe(service, cx, top, cx, bottom)
        }
    }

    suspend fun swipeHorizontal(service: AccessibilityService, swipeLeft: Boolean): Boolean {
        val metrics = getScreenMetrics(service)
        val cy = metrics.heightPixels * 0.5f
        val left = metrics.widthPixels * 0.15f
        val right = metrics.widthPixels * 0.85f
        return if (swipeLeft) {
            performSwipe(service, right, cy, left, cy)
        } else {
            performSwipe(service, left, cy, right, cy)
        }
    }
}
