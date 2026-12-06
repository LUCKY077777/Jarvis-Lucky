package com.lucky.jarvis.accessibility

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.lucky.jarvis.services.VoiceForegroundService
import kotlin.math.abs

/**
 * Draggable, non-focus-stealing futuristic Floating HUD Pill rendered via
 * TYPE_ACCESSIBILITY_OVERLAY when AccessibilityService is enabled.
 * Matches the compact side edge assistant pill visible on screen.
 */
class FloatingHudManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var hudView: LinearLayout? = null
    private var statusTextView: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    @SuppressLint("ClickableViewAccessibility", "SetTextI18n")
    fun show(onToggleNumbers: () -> Unit, onCloseHud: () -> Unit) {
        if (hudView != null) return
        val density = context.resources.displayMetrics.density
        val padH = (12 * density).toInt()
        val padV = (8 * density).toInt()

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(padH, padV, padH, padV)
            background = GradientDrawable().apply {
                cornerRadius = 28 * density
                setColor(Color.argb(238, 17, 22, 32))
                setStroke((1.5f * density).toInt(), Color.parseColor("#00E5FF"))
            }
        }

        val micBtn = TextView(context).apply {
            text = "● LUCKY"
            textSize = 12f
            setTextColor(Color.parseColor("#00E5FF"))
            setPadding(0, 0, (10 * density).toInt(), 0)
            setOnClickListener {
                runCatching {
                    val intent = Intent(context, VoiceForegroundService::class.java).apply {
                        action = VoiceForegroundService.ACTION_MANUAL_LISTEN
                    }
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                        context.startForegroundService(intent)
                    } else {
                        context.startService(intent)
                    }
                }
            }
        }
        statusTextView = micBtn

        val numbersBtn = TextView(context).apply {
            text = " # "
            textSize = 13f
            setTextColor(Color.parseColor("#F8FAFC"))
            setPadding((6 * density).toInt(), (2 * density).toInt(), (6 * density).toInt(), (2 * density).toInt())
            background = GradientDrawable().apply {
                cornerRadius = 12 * density
                setColor(Color.argb(70, 0, 229, 255))
            }
            setOnClickListener { onToggleNumbers() }
        }

        val closeBtn = TextView(context).apply {
            text = " ✕"
            textSize = 13f
            setTextColor(Color.parseColor("#FF5252"))
            setPadding((8 * density).toInt(), 0, 0, 0)
            setOnClickListener { onCloseHud() }
        }

        container.addView(micBtn)
        container.addView(numbersBtn)
        container.addView(closeBtn)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.START
            x = (14 * density).toInt()
            y = (96 * density).toInt()
        }

        var initialX = 0
        var initialY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        var isDragging = false

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    isDragging = false
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchStartX).toInt()
                    val dy = (touchStartY - event.rawY).toInt()
                    if (abs(dx) > 12 || abs(dy) > 12) {
                        isDragging = true
                        params.x = initialX + dx
                        params.y = initialY + dy
                        runCatching { windowManager.updateViewLayout(container, params) }
                        true
                    } else false
                }
                else -> isDragging
            }
        }

        runCatching {
            windowManager.addView(container, params)
            hudView = container
            layoutParams = params
        }
    }

    fun updateStatus(label: String, colorHex: String = "#00E5FF") {
        statusTextView?.post {
            statusTextView?.text = "● $label"
            statusTextView?.setTextColor(Color.parseColor(colorHex))
        }
    }

    fun hide() {
        val existing = hudView ?: return
        runCatching { windowManager.removeView(existing) }
        hudView = null
        statusTextView = null
        layoutParams = null
    }
}
