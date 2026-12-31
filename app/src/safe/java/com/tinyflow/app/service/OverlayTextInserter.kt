package com.tinyflow.app.service

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager

/**
 * Play Protect–safe flavor: zero BIND_ACCESSIBILITY_SERVICE.
 * Floating overlay copies finalized text to clipboard; Voice Keyboard inserts directly into chats.
 */
object OverlayTextInserter {
    const val supportsDirectInsert: Boolean = false
    const val permissionLabel: String = "Voice Keyboard"

    fun permissionDetail(isReady: Boolean): String =
        if (isReady) "Enabled · Play Protect–safe" else "Direct typing in any app"

    fun isReady(context: Context): Boolean {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager ?: return false
        return imm.enabledInputMethodList.any { it.packageName == context.packageName }
    }

    fun openSettings(context: Context) {
        context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
    }

    fun insertFromOverlay(context: Context, text: String): String {
        TextInjector.copyToClipboard(context, text)
        return "Copied & saved"
    }
}
