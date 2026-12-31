package com.tinyflow.app.service

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

/**
 * Clipboard helper used by OverlayService and TinyFlowImeService fallback
 * without requiring BIND_ACCESSIBILITY_SERVICE.
 */
object TextInjector {
    fun copyToClipboard(context: Context, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("TinyFlow Dictation", text))
    }
}
