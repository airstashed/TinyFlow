package com.tinyflow.app.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks focused editable text inputs across Android apps so TinyFlow can:
 * 1. Automatically show/hide the floating dictation bubble when typing (Wispr Flow behavior)
 * 2. Insert TinyASR speech-to-text output straight into the focused field.
 */
class FlowAccessibilityService : AccessibilityService() {

    private var lastEditablePackage: String? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString()

        // Ignore our own overlay/app events when deciding whether to float the bubble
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
                val focused = findFocusedEditableNode()
                val isEditable = focused != null || (event.source?.isEditable == true)
                _isTextFieldFocused.value = isEditable
                if (isEditable && pkg != null) {
                    lastEditablePackage = pkg
                }
            }
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val focused = findFocusedEditableNode()
                _isTextFieldFocused.value = focused != null
                if (focused != null && pkg != null) {
                    lastEditablePackage = pkg
                }
            }
            else -> Unit
        }
    }

    override fun onInterrupt() {
        _isTextFieldFocused.value = false
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        _isConnected.value = false
        _isTextFieldFocused.value = false
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        _isConnected.value = false
        _isTextFieldFocused.value = false
        instance = null
        super.onDestroy()
    }

    fun findFocusedEditableNode(): AccessibilityNodeInfo? {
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

    fun insertText(text: String, allowPasteFallback: Boolean): InjectionResult {
        val node = findFocusedEditableNode()
        return TextInjector.inject(this, node, text, allowPasteFallback)
    }

    companion object {
        @Volatile
        var instance: FlowAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _isTextFieldFocused = MutableStateFlow(false)
        val isTextFieldFocused: StateFlow<Boolean> = _isTextFieldFocused.asStateFlow()
    }
}
