package com.tinyflow.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Included ONLY in the directInsert flavor so the floating overlay can:
 * 1. Auto-show only when a text box is focused (Wispr Flow behavior)
 * 2. Write finalized TinyASR text directly into WhatsApp, Gmail, Teams, Notes, Chrome, etc.
 */
class FlowAccessibilityService : AccessibilityService() {

    private var lastFocusedEditable: AccessibilityNodeInfo? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString()

        if (pkg == packageName) {
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                _isTextFieldFocused.value = false
            }
            return
        }

        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_FOCUSED,
            AccessibilityEvent.TYPE_VIEW_CLICKED,
            AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED -> {
                val node = findFocusedEditableNode()
                val editable = node != null || (event.source?.isEditable == true)
                _isTextFieldFocused.value = editable
                if (node != null) lastFocusedEditable = node
            }
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val node = findFocusedEditableNode()
                _isTextFieldFocused.value = node != null
                if (node != null) lastFocusedEditable = node
            }
            else -> Unit
        }
    }

    override fun onInterrupt() {
        _isTextFieldFocused.value = false
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        lastFocusedEditable = null
        _isTextFieldFocused.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        lastFocusedEditable = null
        _isTextFieldFocused.value = false
        super.onDestroy()
    }

    private fun findFocusedEditableNode(): AccessibilityNodeInfo? {
        return try {
            val active = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            if (active != null && active.isEditable && active.packageName?.toString() != packageName) {
                return active
            }
            for (win in windows) {
                val root = win.root ?: continue
                if (root.packageName?.toString() == packageName) continue
                val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                if (focused != null && focused.isEditable) {
                    return focused
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    fun insertIntoFocusedField(context: Context, text: String): String {
        val clean = text.trim()
        if (clean.isEmpty()) return ""

        val node = findFocusedEditableNode() ?: lastFocusedEditable
        if (node != null) {
            try {
                if (node.isEditable && trySetText(node, clean)) {
                    return "Inserted"
                }
                TextInjector.copyToClipboard(context, clean)
                if (node.isEditable && node.performAction(AccessibilityNodeInfo.ACTION_PASTE)) {
                    return "Pasted"
                }
                return "Copied & saved"
            } catch (_: Exception) {
            }
        }
        TextInjector.copyToClipboard(context, clean)
        return "Copied (no text field)"
    }

    private fun trySetText(node: AccessibilityNodeInfo, addition: String): Boolean {
        val existingRaw = node.text
        val isHint = node.isShowingHintText
        val existing = if (isHint || existingRaw == null) "" else existingRaw.toString()

        val selStart = node.textSelectionStart
        val selEnd = node.textSelectionEnd
        val (insertStart, insertEnd) = if (selStart in 0..existing.length && selEnd in 0..existing.length) {
            minOf(selStart, selEnd) to maxOf(selStart, selEnd)
        } else {
            existing.length to existing.length
        }

        val before = existing.substring(0, insertStart)
        val after = existing.substring(insertEnd)
        val needsLead = before.isNotEmpty() && !before.last().isWhitespace() &&
            !addition.startsWith("\n") &&
            addition.first() !in listOf('.', ',', '!', '?', ';', ':')
        val needsTrail = after.isNotEmpty() && !after.first().isWhitespace() &&
            !addition.endsWith(" ") && !addition.endsWith("\n")

        val middle = buildString {
            if (needsLead) append(' ')
            append(addition)
            if (needsTrail) append(' ')
        }

        val combined = before + middle + after
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, combined)
        }
        val ok = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        if (ok) {
            val cursor = (before.length + middle.length).coerceIn(0, combined.length)
            val selArgs = Bundle().apply {
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, cursor)
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, cursor)
            }
            try { node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, selArgs) } catch (_: Exception) {}
        }
        return ok
    }

    companion object {
        @Volatile
        var instance: FlowAccessibilityService? = null
            private set

        private val _isTextFieldFocused = MutableStateFlow(false)
        val isTextFieldFocused: StateFlow<Boolean> = _isTextFieldFocused.asStateFlow()
    }
}
