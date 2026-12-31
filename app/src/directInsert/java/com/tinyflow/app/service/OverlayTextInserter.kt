package com.tinyflow.app.service

import android.content.Context
import android.content.Intent
import android.provider.Settings
import kotlinx.coroutines.flow.StateFlow

/**
 * Direct-insert flavor: uses FlowAccessibilityService to auto-show the overlay
 * in text fields and write finalized text straight into focused chats.
 */
object OverlayTextInserter {
    const val supportsDirectInsert: Boolean = true
    const val permissionLabel: String = "Accessibility"

    val isTextFieldFocused: StateFlow<Boolean>
        get() = FlowAccessibilityService.isTextFieldFocused

    fun permissionDetail(isReady: Boolean): String =
        if (isReady) "Enabled · Auto-shows & inserts" else "Enable direct chat insert"

    fun isReady(context: Context): Boolean = FlowAccessibilityService.instance != null

    fun openSettings(context: Context) {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    fun insertFromOverlay(context: Context, text: String): String {
        val svc = FlowAccessibilityService.instance
        if (svc != null) {
            return svc.insertIntoFocusedField(context, text)
        }
        TextInjector.copyToClipboard(context, text)
        return "Copied (enable Accessibility)"
    }
}
