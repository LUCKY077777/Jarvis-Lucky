package com.lucky.jarvis.accessibility

import android.accessibilityservice.AccessibilityService
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.lucky.jarvis.domain.model.ScreenElementNumber
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Core Android Accessibility Engine for JARVIS.
 * Exposes verified UI inspection, clicking, typing, scrolling, gestures, and
 * numbered touch overlays while respecting password/excluded package boundaries.
 */
class JarvisAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var overlayManager: NumberOverlayManager
    private lateinit var floatingHudManager: FloatingHudManager
    private lateinit var popupOverlayManager: AssistantOverlayPopupManager

    private var cachedNumberedNodes: List<Pair<ScreenElementNumber, AccessibilityNodeInfo>> = emptyList()

    companion object {
        @Volatile
        var instance: JarvisAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _currentPackage = MutableStateFlow("")
        val currentPackage: StateFlow<String> = _currentPackage.asStateFlow()

        private val _numbersVisible = MutableStateFlow(false)
        val numbersVisible: StateFlow<Boolean> = _numbersVisible.asStateFlow()

        private val _gridVisible = MutableStateFlow(false)
        val gridVisible: StateFlow<Boolean> = _gridVisible.asStateFlow()

        private val _numberedElements = MutableStateFlow<List<ScreenElementNumber>>(emptyList())
        val numberedElements: StateFlow<List<ScreenElementNumber>> = _numberedElements.asStateFlow()

        private val _lastWindowChangeTimestamp = MutableStateFlow(0L)
        val lastWindowChangeTimestamp: StateFlow<Long> = _lastWindowChangeTimestamp.asStateFlow()

        private val _floatingHudVisible = MutableStateFlow(false)
        val floatingHudVisible: StateFlow<Boolean> = _floatingHudVisible.asStateFlow()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        overlayManager = NumberOverlayManager(this)
        floatingHudManager = FloatingHudManager(this)
        popupOverlayManager = AssistantOverlayPopupManager(this)
        _isConnected.value = true
        _currentPackage.value = rootInActiveWindow?.packageName?.toString().orEmpty()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString()
            ?: rootInActiveWindow?.packageName?.toString()
        if (!pkg.isNullOrBlank()) {
            _currentPackage.value = pkg
        }
        val type = event?.eventType
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            _lastWindowChangeTimestamp.value = System.currentTimeMillis()
            if (_numbersVisible.value) {
                refreshNumberOverlay()
            }
        }
    }

    override fun onInterrupt() {
        hideAllOverlays()
    }

    override fun onDestroy() {
        hideAllOverlays()
        serviceScope.cancel()
        _isConnected.value = false
        instance = null
        super.onDestroy()
    }

    fun getCurrentPackage(): String =
        rootInActiveWindow?.packageName?.toString() ?: _currentPackage.value

    fun findNodeByText(text: String, exact: Boolean = false): AccessibilityNodeInfo? =
        AccessibilityNodeFinder.findNodeByText(rootInActiveWindow, text, exact)

    fun findNodeFuzzy(query: String): AccessibilityNodeInfo? =
        AccessibilityNodeFinder.findNodeByFuzzyText(rootInActiveWindow, query)

    fun readScreenSummary(): String {
        val texts = getVisibleScreenTexts().take(8)
        return if (texts.isEmpty()) "No readable text found on this screen."
        else "Visible on screen: ${texts.joinToString(", ")}."
    }

    fun listInteractiveLabels(): List<String> =
        AccessibilityNodeFinder.collectInteractiveElements(rootInActiveWindow)
            .map { it.first.label }
            .distinct()
            .take(10)

    fun findNodeById(viewId: String): AccessibilityNodeInfo? =
        AccessibilityNodeFinder.findNodeById(rootInActiveWindow, viewId)

    fun findNodeByDescription(desc: String): AccessibilityNodeInfo? =
        AccessibilityNodeFinder.findNodeByDescription(rootInActiveWindow, desc)

    fun findEditableField(hint: String = ""): AccessibilityNodeInfo? =
        AccessibilityNodeFinder.findEditableField(rootInActiveWindow, hint)

    fun getVisibleScreenTexts(): List<String> =
        AccessibilityNodeFinder.collectVisibleTexts(rootInActiveWindow)

    suspend fun clickElement(node: AccessibilityNodeInfo?): Boolean {
        if (node == null) return false
        val target = if (node.isClickable && node.isEnabled) node
        else AccessibilityNodeFinder.findClickableParent(node)

        if (target != null && target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return true
        }
        val rect = android.graphics.Rect()
        node.getBoundsInScreen(rect)
        if (!rect.isEmpty) {
            return GestureController.tapAt(this, rect.exactCenterX(), rect.exactCenterY())
        }
        return false
    }

    fun longClickElement(node: AccessibilityNodeInfo?): Boolean {
        if (node == null) return false
        val target = if (node.isLongClickable) node
        else AccessibilityNodeFinder.findClickableParent(node) ?: node
        return target.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)
    }

    fun typeText(node: AccessibilityNodeInfo?, text: String): Boolean {
        val target = node ?: findEditableField() ?: return false
        if (target.isPassword) return false
        target.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun selectAllText(): Boolean {
        val target = findEditableField() ?: return false
        val existing = target.text?.toString().orEmpty()
        val args = Bundle().apply {
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, 0)
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, existing.length)
        }
        return target.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, args)
    }

    fun clearText(): Boolean = typeText(findEditableField(), "")

    fun deleteLastWord(): Boolean {
        val target = findEditableField() ?: return false
        val existing = target.text?.toString()?.trimEnd().orEmpty()
        if (existing.isEmpty()) return false
        val lastSpace = existing.lastIndexOf(' ')
        val updated = if (lastSpace >= 0) existing.substring(0, lastSpace).trimEnd() else ""
        return typeText(target, updated)
    }

    suspend fun scrollDown(): Boolean {
        val scrollable = AccessibilityNodeFinder.findScrollableNode(rootInActiveWindow)
        if (scrollable != null && scrollable.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) {
            return true
        }
        return GestureController.swipeVertical(this, scrollDown = true)
    }

    suspend fun scrollUp(): Boolean {
        val scrollable = AccessibilityNodeFinder.findScrollableNode(rootInActiveWindow)
        if (scrollable != null && scrollable.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)) {
            return true
        }
        return GestureController.swipeVertical(this, scrollDown = false)
    }

    suspend fun performSwipe(direction: String): Boolean = when (direction.lowercase()) {
        "left" -> GestureController.swipeHorizontal(this, swipeLeft = true)
        "right" -> GestureController.swipeHorizontal(this, swipeLeft = false)
        "up" -> GestureController.swipeVertical(this, scrollDown = true)
        "down" -> GestureController.swipeVertical(this, scrollDown = false)
        else -> false
    }

    fun goBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)
    fun goHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)
    fun openRecents(): Boolean = performGlobalAction(GLOBAL_ACTION_RECENTS)
    fun openNotifications(): Boolean = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)

    suspend fun waitForElement(
        timeoutMs: Long = 3500L,
        pollIntervalMs: Long = 220L,
        finder: () -> AccessibilityNodeInfo?,
    ): AccessibilityNodeInfo? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val found = finder()
            if (found != null) return found
            delay(pollIntervalMs)
        }
        return null
    }

    fun showNumbers(): Int {
        _gridVisible.value = false
        _numbersVisible.value = true
        return refreshNumberOverlay()
    }

    fun hideNumbers() {
        _numbersVisible.value = false
        cachedNumberedNodes = emptyList()
        _numberedElements.value = emptyList()
        serviceScope.launch { overlayManager.clearOverlays() }
    }

    fun showGrid(): Int {
        _numbersVisible.value = false
        _gridVisible.value = true
        val metrics = GestureController.getScreenMetrics(this)
        serviceScope.launch {
            overlayManager.showGridOverlay(metrics.widthPixels, metrics.heightPixels, rows = 4, cols = 3)
        }
        return 12
    }

    fun hideGrid() {
        _gridVisible.value = false
        serviceScope.launch { overlayManager.clearOverlays() }
    }

    fun showFloatingHud() {
        if (!::floatingHudManager.isInitialized) return
        _floatingHudVisible.value = true
        serviceScope.launch {
            floatingHudManager.show(
                onToggleNumbers = {
                    if (_numbersVisible.value) hideNumbers() else showNumbers()
                },
                onCloseHud = { hideFloatingHud() },
            )
        }
    }

    fun hideFloatingHud() {
        _floatingHudVisible.value = false
        if (::floatingHudManager.isInitialized) {
            serviceScope.launch { floatingHudManager.hide() }
        }
    }

    fun showOrUpdateAssistantPopup(
        orbState: com.lucky.jarvis.domain.model.AssistantOrbState,
        audioLevel: Float,
        liveTranscript: String,
        assistantResponse: String,
        micMissing: Boolean,
        onDismiss: () -> Unit,
    ) {
        if (!::popupOverlayManager.isInitialized) return
        popupOverlayManager.showOrUpdate(
            useAccessibilityOverlay = true,
            orbState = orbState,
            audioLevel = audioLevel,
            liveTranscript = liveTranscript,
            assistantResponse = assistantResponse,
            accessibilityMissing = false,
            micMissing = micMissing,
            onDismiss = onDismiss,
        )
    }

    fun hideAssistantPopup() {
        if (::popupOverlayManager.isInitialized) {
            popupOverlayManager.hide()
        }
    }

    fun hideAllOverlays() {
        _numbersVisible.value = false
        _gridVisible.value = false
        cachedNumberedNodes = emptyList()
        _numberedElements.value = emptyList()
        if (::overlayManager.isInitialized) {
            serviceScope.launch { overlayManager.clearOverlays() }
        }
        hideAssistantPopup()
        hideFloatingHud()
    }

    suspend fun tapNumber(number: Int): Boolean {
        if (_gridVisible.value && number in 1..12) {
            val metrics = GestureController.getScreenMetrics(this)
            val cols = 3
            val rows = 4
            val idx = number - 1
            val r = idx / cols
            val c = idx % cols
            val x = (c + 0.5f) * (metrics.widthPixels / cols.toFloat())
            val y = (r + 0.5f) * (metrics.heightPixels / rows.toFloat())
            return GestureController.tapAt(this, x, y)
        }

        // Revalidate elements from live tree first
        refreshNumberOverlay()
        val match = cachedNumberedNodes.firstOrNull { it.first.number == number } ?: return false
        return clickElement(match.second)
    }

    private fun refreshNumberOverlay(): Int {
        val nodes = AccessibilityNodeFinder.collectInteractiveElements(rootInActiveWindow)
        cachedNumberedNodes = nodes
        val models = nodes.map { it.first }
        _numberedElements.value = models
        serviceScope.launch {
            if (_numbersVisible.value) {
                overlayManager.showNumberBadges(models)
            }
        }
        return models.size
    }
}
