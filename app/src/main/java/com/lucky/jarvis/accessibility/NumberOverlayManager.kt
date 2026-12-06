package com.lucky.jarvis.accessibility

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import com.lucky.jarvis.domain.model.ScreenElementNumber

/**
 * Renders Voice Access-style numbered badges and optional coordinate grid using
 * TYPE_ACCESSIBILITY_OVERLAY with FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE so
 * overlays never block normal touch input or obscure system security dialogs.
 */
class NumberOverlayManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var overlayContainer: FrameLayout? = null

    fun showNumberBadges(elements: List<ScreenElementNumber>) {
        clearOverlays()
        if (elements.isEmpty()) return

        val container = FrameLayout(context)
        val density = context.resources.displayMetrics.density
        val badgeSize = (24 * density).toInt()
        val statusBarOffset = getStatusBarHeight()

        elements.forEach { elem ->
            val badge = TextView(context).apply {
                text = elem.number.toString()
                textSize = 11f
                setTextColor(Color.parseColor("#050810"))
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#00E5FF"))
                    setStroke((1.5f * density).toInt(), Color.parseColor("#F8FAFC"))
                }
            }
            val lp = FrameLayout.LayoutParams(badgeSize, badgeSize).apply {
                leftMargin = elem.left.coerceAtLeast(4)
                topMargin = (elem.top - statusBarOffset).coerceAtLeast(4)
            }
            container.addView(badge, lp)
        }

        attachOverlayView(container)
    }

    fun showGridOverlay(screenWidth: Int, screenHeight: Int, rows: Int = 4, cols: Int = 3) {
        clearOverlays()
        val container = FrameLayout(context)
        val cellW = screenWidth / cols
        val cellH = screenHeight / rows
        val density = context.resources.displayMetrics.density
        var num = 1

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val cell = FrameLayout(context).apply {
                    background = GradientDrawable().apply {
                        setColor(Color.argb(24, 0, 229, 255))
                        setStroke((1 * density).toInt(), Color.argb(140, 0, 229, 255))
                    }
                }
                val label = TextView(context).apply {
                    text = num.toString()
                    textSize = 16f
                    setTextColor(Color.parseColor("#00E5FF"))
                    gravity = Gravity.CENTER
                }
                cell.addView(
                    label,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.CENTER,
                    )
                )
                container.addView(
                    cell,
                    FrameLayout.LayoutParams(cellW, cellH).apply {
                        leftMargin = c * cellW
                        topMargin = r * cellH
                    }
                )
                num++
            }
        }
        attachOverlayView(container)
    }

    fun clearOverlays() {
        val existing = overlayContainer ?: return
        runCatching { windowManager.removeView(existing) }
        overlayContainer = null
    }

    private fun attachOverlayView(view: FrameLayout) {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        runCatching {
            windowManager.addView(view, params)
            overlayContainer = view
        }
    }

    private fun getStatusBarHeight(): Int {
        val resId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) context.resources.getDimensionPixelSize(resId) else 0
    }
}
