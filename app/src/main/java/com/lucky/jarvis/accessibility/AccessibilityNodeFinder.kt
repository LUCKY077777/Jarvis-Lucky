package com.lucky.jarvis.accessibility

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import com.lucky.jarvis.domain.model.ScreenElementNumber

object AccessibilityNodeFinder {

    fun findNodeByText(
        root: AccessibilityNodeInfo?,
        query: String,
        exactMatch: Boolean = false,
    ): AccessibilityNodeInfo? {
        if (root == null || query.isBlank()) return null
        val target = query.trim().lowercase()
        val matches = mutableListOf<AccessibilityNodeInfo>()

        traverse(root) { node ->
            if (node.isPassword) return@traverse
            val nodeText = node.text?.toString()?.trim()?.lowercase().orEmpty()
            val contentDesc = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
            val matched = if (exactMatch) {
                nodeText == target || contentDesc == target
            } else {
                nodeText.contains(target) || contentDesc.contains(target)
            }
            if (matched) matches.add(node)
        }

        // Prefer exact match, then clickable node or node with clickable parent
        return matches.firstOrNull {
            val t = it.text?.toString()?.trim()?.lowercase()
            val d = it.contentDescription?.toString()?.trim()?.lowercase()
            (t == target || d == target) && (it.isClickable || findClickableParent(it) != null)
        } ?: matches.firstOrNull { it.isClickable || findClickableParent(it) != null }
            ?: matches.firstOrNull()
    }

    fun findAllNodesByText(
        root: AccessibilityNodeInfo?,
        query: String,
    ): List<AccessibilityNodeInfo> {
        if (root == null || query.isBlank()) return emptyList()
        val target = query.trim().lowercase()
        val matches = mutableListOf<AccessibilityNodeInfo>()
        traverse(root) { node ->
            if (node.isPassword) return@traverse
            val nodeText = node.text?.toString()?.trim()?.lowercase().orEmpty()
            val desc = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
            if (nodeText.contains(target) || desc.contains(target)) {
                matches.add(node)
            }
        }
        return matches
    }

    fun findNodeById(
        root: AccessibilityNodeInfo?,
        viewIdSubstring: String,
    ): AccessibilityNodeInfo? {
        if (root == null || viewIdSubstring.isBlank()) return null
        var found: AccessibilityNodeInfo? = null
        traverse(root) { node ->
            if (found != null || node.isPassword) return@traverse
            val id = node.viewIdResourceName ?: return@traverse
            if (id.equals(viewIdSubstring, ignoreCase = true) ||
                id.contains(viewIdSubstring, ignoreCase = true)
            ) {
                found = node
            }
        }
        return found
    }

    fun findNodeByDescription(
        root: AccessibilityNodeInfo?,
        descriptionQuery: String,
    ): AccessibilityNodeInfo? {
        if (root == null || descriptionQuery.isBlank()) return null
        val target = descriptionQuery.trim().lowercase()
        val matches = mutableListOf<AccessibilityNodeInfo>()
        traverse(root) { node ->
            if (node.isPassword) return@traverse
            val desc = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
            if (desc.contains(target)) matches.add(node)
        }
        return matches.firstOrNull { it.contentDescription?.toString()?.trim()?.lowercase() == target }
            ?: matches.firstOrNull()
    }

    fun findEditableField(root: AccessibilityNodeInfo?, hintOrText: String = ""): AccessibilityNodeInfo? {
        if (root == null) return null
        val editables = mutableListOf<AccessibilityNodeInfo>()
        traverse(root) { node ->
            if (node.isPassword) return@traverse
            if (node.isEditable) {
                editables.add(node)
            }
        }
        if (editables.isEmpty()) return null
        if (hintOrText.isNotBlank()) {
            val target = hintOrText.trim().lowercase()
            editables.firstOrNull { node ->
                val text = node.text?.toString()?.lowercase().orEmpty()
                val hint = node.hintText?.toString()?.lowercase().orEmpty()
                val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
                text.contains(target) || hint.contains(target) || desc.contains(target)
            }?.let { return it }
        }
        return editables.firstOrNull { it.isFocused } ?: editables.first()
    }

    fun findScrollableNode(root: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (root == null) return null
        var best: AccessibilityNodeInfo? = null
        var bestArea = 0
        traverse(root) { node ->
            if (node.isScrollable && node.isVisibleToUser) {
                val r = Rect()
                node.getBoundsInScreen(r)
                val area = r.width() * r.height()
                if (area > bestArea) {
                    bestArea = area
                    best = node
                }
            }
        }
        return best
    }

    fun findClickableParent(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        var current = node
        var depth = 0
        while (current != null && depth < 6) {
            if (current.isClickable && current.isEnabled) return current
            current = current.parent
            depth++
        }
        return null
    }

    fun collectInteractiveElements(root: AccessibilityNodeInfo?): List<Pair<ScreenElementNumber, AccessibilityNodeInfo>> {
        if (root == null) return emptyList()
        val result = mutableListOf<Pair<ScreenElementNumber, AccessibilityNodeInfo>>()
        val seenBounds = HashSet<String>()
        var index = 1

        traverse(root) { node ->
            if (!node.isVisibleToUser || node.isPassword || !node.isEnabled) return@traverse
            val isInteractive = node.isClickable || node.isEditable || node.isCheckable
            if (!isInteractive) return@traverse

            val rect = Rect()
            node.getBoundsInScreen(rect)
            if (rect.width() < 24 || rect.height() < 24 || rect.left < 0 || rect.top < 0) return@traverse

            val key = "${rect.left / 12}_${rect.top / 12}_${rect.right / 12}_${rect.bottom / 12}"
            if (!seenBounds.add(key)) return@traverse

            val label = node.text?.toString()?.takeIf { it.isNotBlank() }
                ?: node.contentDescription?.toString()?.takeIf { it.isNotBlank() }
                ?: node.hintText?.toString()?.takeIf { it.isNotBlank() }
                ?: "Control $index"

            result.add(
                ScreenElementNumber(
                    number = index++,
                    label = label.take(40),
                    viewId = node.viewIdResourceName,
                    left = rect.left,
                    top = rect.top,
                    right = rect.right,
                    bottom = rect.bottom,
                ) to node
            )
        }
        return result.take(45)
    }

    fun collectVisibleTexts(root: AccessibilityNodeInfo?): List<String> {
        if (root == null) return emptyList()
        val texts = mutableListOf<String>()
        traverse(root) { node ->
            if (!node.isVisibleToUser || node.isPassword) return@traverse
            node.text?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { texts.add(it) }
            node.contentDescription?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { texts.add(it) }
        }
        return texts.distinct()
    }

    fun findNodeByFuzzyText(root: AccessibilityNodeInfo?, query: String): AccessibilityNodeInfo? {
        findNodeByText(root, query, exactMatch = false)?.let { return it }
        if (root == null || query.isBlank()) return null
        val targetTokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.length >= 2 }
        if (targetTokens.isEmpty()) return null

        var bestNode: AccessibilityNodeInfo? = null
        var bestScore = 0
        traverse(root) { node ->
            if (!node.isVisibleToUser || node.isPassword) return@traverse
            val combined = "${node.text ?: ""} ${node.contentDescription ?: ""}".lowercase()
            if (combined.isBlank()) return@traverse
            val hits = targetTokens.count { combined.contains(it) }
            if (hits > bestScore && (node.isClickable || findClickableParent(node) != null)) {
                bestScore = hits
                bestNode = node
            }
        }
        return bestNode
    }

    private inline fun traverse(root: AccessibilityNodeInfo, visit: (AccessibilityNodeInfo) -> Unit) {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < 600) {
            val current = queue.removeFirst()
            visited++
            visit(current)
            for (i in 0 until current.childCount) {
                current.getChild(i)?.let { queue.add(it) }
            }
        }
    }
}
