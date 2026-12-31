package com.tinyflow.app.service

import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * Direct-insert flavor: uses FlowAccessibilityService to write finalized text
 * straight into the focused chat field (with clipboard + ACTION_PASTE fallback).
 */
object OverlayTextInserter {
    const val supportsDirectInsert: Boolean = true
    const val permissionLabel: String = "Accessibility"

    fun permissionDetail(isReady: Boolean): String =
        if (isReady) "Enabled · Writes into chats" else "Enable direct chat insert"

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
