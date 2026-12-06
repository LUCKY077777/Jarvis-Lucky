package com.lucky.jarvis.accessibility

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.lucky.jarvis.domain.model.AssistantOrbState
import com.lucky.jarvis.services.VoiceForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Renders the sleek dark io.jpeg-style bottom assistant popup directly over the Home Screen
 * or any foreground app using TYPE_ACCESSIBILITY_OVERLAY (when Accessibility is connected)
 * or TYPE_APPLICATION_OVERLAY (when Display Over Other Apps permission is granted).
 */
class AssistantOverlayPopupManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainScope = CoroutineScope(Dispatchers.Main.immediate)

    private var rootView: LinearLayout? = null
    private var statusDotView: View? = null
    private var statusTitleView: TextView? = null
    private var setupBannerView: LinearLayout? = null
    private var setupIssueTextView: TextView? = null
    private var responseTextView: TextView? = null
    private var transcriptTextView: TextView? = null
    private var micButtonView: TextView? = null
    private var dotViews: List<View> = emptyList()
    private var autoHideJob: Job? = null

    fun isShowing(): Boolean = rootView != null

    @SuppressLint("SetTextI18n")
    fun showOrUpdate(
        useAccessibilityOverlay: Boolean,
        orbState: AssistantOrbState,
        audioLevel: Float,
        liveTranscript: String,
        assistantResponse: String,
        accessibilityMissing: Boolean,
        micMissing: Boolean,
        onDismiss: () -> Unit,
    ) {
        if (!useAccessibilityOverlay && !Settings.canDrawOverlays(context)) return

        mainScope.launch {
            if (rootView == null) {
                createAndAttachView(useAccessibilityOverlay, onDismiss)
            }
            bindState(
                orbState = orbState,
                audioLevel = audioLevel,
                liveTranscript = liveTranscript,
                assistantResponse = assistantResponse,
                accessibilityMissing = accessibilityMissing,
                micMissing = micMissing,
            )
            autoHideJob?.cancel()
            if (orbState == AssistantOrbState.SUCCESS || orbState == AssistantOrbState.ERROR) {
                autoHideJob = mainScope.launch {
                    delay(4200L)
                    hide()
                }
            }
        }
    }

    fun hide() {
        autoHideJob?.cancel()
        autoHideJob = null
        mainScope.launch {
            val view = rootView ?: return@launch
            runCatching { windowManager.removeView(view) }
            rootView = null
            statusDotView = null
            statusTitleView = null
            setupBannerView = null
            setupIssueTextView = null
            responseTextView = null
            transcriptTextView = null
            micButtonView = null
            dotViews = emptyList()
        }
    }

    @SuppressLint("SetTextI18n")
    private fun createAndAttachView(
        useAccessibilityOverlay: Boolean,
        onDismiss: () -> Unit,
    ) {
        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(28).toFloat()
                setColor(Color.parseColor("#EE14171D"))
                setStroke(dp(1), Color.parseColor("#4D00E5FF"))
            }
        }

        // Top row: status dot + Listening + close
        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val statusDot = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#7BE495"))
            }
        }
        statusDotView = statusDot
        topRow.addView(statusDot, LinearLayout.LayoutParams(dp(10), dp(10)).apply {
            marginEnd = dp(10)
        })

        val statusTitle = TextView(context).apply {
            text = "Listening"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#F3F4F6"))
        }
        statusTitleView = statusTitle
        topRow.addView(statusTitle, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val closeBtn = TextView(context).apply {
            text = "✕"
            textSize = 16f
            setTextColor(Color.parseColor("#9CA3AF"))
            setPadding(dp(10), dp(4), dp(6), dp(4))
            setOnClickListener {
                hide()
                onDismiss()
            }
        }
        topRow.addView(closeBtn)
        card.addView(topRow)

        // Setup needed banner (matches io.jpeg!)
        val setupBanner = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#FF1A1D24"))
                setStroke(dp(1), Color.parseColor("#FF9B7B4F"))
            }
            setOnClickListener {
                runCatching {
                    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
            }
        }
        val setupHeadline = TextView(context).apply {
            text = "⚠  Setup needed · Tap to fix"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#FFE8C17C"))
        }
        val setupIssue = TextView(context).apply {
            text = "• Accessibility permission is off"
            textSize = 12.5f
            setTextColor(Color.parseColor("#FFD1D5DB"))
            setPadding(0, dp(3), 0, 0)
        }
        setupIssueTextView = setupIssue
        setupBanner.addView(setupHeadline)
        setupBanner.addView(setupIssue)
        setupBannerView = setupBanner
        card.addView(setupBanner, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = dp(10) })

        // Response text
        val respView = TextView(context).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#FFD1D5DB"))
            maxLines = 3
            ellipsize = TextUtils.TruncateAt.END
            visibility = View.GONE
        }
        responseTextView = respView
        card.addView(respView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = dp(8) })

        // Bottom pill: 5 animated dots + transcript + glowing circular mic
        val bottomPill = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(6), dp(6), dp(6))
            background = GradientDrawable().apply {
                cornerRadius = dp(28).toFloat()
                setColor(Color.parseColor("#FF1F232B"))
            }
        }

        val dotsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val dots = List(5) {
            val d = View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#FF7BE495"))
                }
            }
            dotsRow.addView(d, LinearLayout.LayoutParams(dp(6), dp(6)).apply {
                marginEnd = dp(4)
            })
            d
        }
        dotViews = dots
        bottomPill.addView(dotsRow, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { marginEnd = dp(10) })

        val transcriptView = TextView(context).apply {
            text = "Listening..."
            textSize = 15f
            setTextColor(Color.parseColor("#FFE5E7EB"))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        transcriptTextView = transcriptView
        bottomPill.addView(transcriptView, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val micBtn = TextView(context).apply {
            text = "🎙"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#FF0E1318"))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#FF8BE2A4"))
            }
            setOnClickListener {
                runCatching {
                    val intent = Intent(context, VoiceForegroundService::class.java).apply {
                        action = VoiceForegroundService.ACTION_MANUAL_LISTEN
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(intent)
                    } else {
                        context.startService(intent)
                    }
                }
            }
        }
        micButtonView = micBtn
        bottomPill.addView(micBtn, LinearLayout.LayoutParams(dp(44), dp(44)))

        card.addView(bottomPill, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = dp(12) })

        val windowType = if (useAccessibilityOverlay) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        }

        val params = WindowManager.LayoutParams(
            context.resources.displayMetrics.widthPixels - dp(24),
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(20)
        }

        runCatching {
            windowManager.addView(card, params)
            rootView = card
        }
    }

    @SuppressLint("SetTextI18n")
    private fun bindState(
        orbState: AssistantOrbState,
        audioLevel: Float,
        liveTranscript: String,
        assistantResponse: String,
        accessibilityMissing: Boolean,
        micMissing: Boolean,
    ) {
        val colorHex = when (orbState) {
            AssistantOrbState.LISTENING -> "#FF7BE495"
            AssistantOrbState.PROCESSING, AssistantOrbState.EXECUTING -> "#FF00E5FF"
            AssistantOrbState.SUCCESS -> "#FF00E676"
            AssistantOrbState.ERROR -> "#FFFF5252"
            else -> "#FF7BE495"
        }
        val label = when (orbState) {
            AssistantOrbState.LISTENING -> "Listening"
            AssistantOrbState.PROCESSING -> "Thinking..."
            AssistantOrbState.EXECUTING -> "Executing..."
            AssistantOrbState.SUCCESS -> "Done"
            AssistantOrbState.ERROR -> "Try again"
            AssistantOrbState.PAUSED -> "Paused"
            AssistantOrbState.IDLE -> "Ready"
        }

        statusTitleView?.text = label
        (statusDotView?.background as? GradientDrawable)?.setColor(Color.parseColor(colorHex))

        val showSetup = accessibilityMissing || micMissing
        setupBannerView?.visibility = if (showSetup) View.VISIBLE else View.GONE
        setupIssueTextView?.text = when {
            micMissing && accessibilityMissing -> "• Mic & Accessibility permissions are off"
            micMissing -> "• Microphone permission is off"
            else -> "• Accessibility permission is off"
        }

        if (assistantResponse.isNotBlank() && orbState != AssistantOrbState.LISTENING) {
            responseTextView?.visibility = View.VISIBLE
            responseTextView?.text = assistantResponse
        } else {
            responseTextView?.visibility = View.GONE
        }

        transcriptTextView?.text = when {
            liveTranscript.isNotBlank() -> liveTranscript
            orbState == AssistantOrbState.LISTENING -> "Listening..."
            orbState == AssistantOrbState.PROCESSING -> "Understanding..."
            else -> "Tap mic to speak..."
        }

        dotViews.forEachIndexed { idx, dot ->
            val scale = 0.85f + (audioLevel * (0.4f + (idx % 3) * 0.2f))
            dot.scaleX = scale
            dot.scaleY = scale
            (dot.background as? GradientDrawable)?.setColor(Color.parseColor(colorHex))
        }
    }
}
