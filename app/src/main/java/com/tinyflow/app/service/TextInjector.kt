package com.tinyflow.app.service

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo

enum class InjectionResult {
    INSERTED,
    PASTED,
    COPIED_ONLY,
    NO_TARGET
}

/**
 * Inserts transcribed text into the currently focused editable AccessibilityNodeInfo,
 * preserving surrounding text and cursor position when supported, with an automatic
 * clipboard + ACTION_PASTE fallback for WebViews and custom editors.
 */
object TextInjector {

    fun inject(
        context: Context,
        targetNode: AccessibilityNodeInfo?,
        textToInsert: String,
        allowPasteFallback: Boolean = true
    ): InjectionResult {
        val clean = textToInsert.trim()
        if (clean.isEmpty()) return InjectionResult.NO_TARGET

        if (targetNode != null) {
            try {
                if (targetNode.isEditable) {
                    val inserted = trySetText(targetNode, clean)
                    if (inserted) return InjectionResult.INSERTED

                    if (allowPasteFallback) {
                        copyToClipboard(context, clean)
                        val pasted = targetNode.performAction(AccessibilityNodeInfo.ACTION_PASTE)
                        return if (pasted) InjectionResult.PASTED else InjectionResult.COPIED_ONLY
                    }
                }
            } catch (_: Exception) {
                // Node may have gone stale; fall back to clipboard below
            }
        }

        copyToClipboard(context, clean)
        return if (targetNode == null) InjectionResult.NO_TARGET else InjectionResult.COPIED_ONLY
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

        val needsLeadingSpace = before.isNotEmpty() &&
            !before.last().isWhitespace() &&
            !before.last().let { it == '(' || it == '[' || it == '"' || it == '\'' } &&
            !addition.startsWith("\n") &&
            !addition.first().let { it == '.' || it == ',' || it == '!' || it == '?' || it == ';' || it == ':' }

        val needsTrailingSpace = after.isNotEmpty() &&
            !after.first().isWhitespace() &&
            !addition.endsWith(" ") &&
            !addition.endsWith("\n") &&
            !after.first().let { it == '.' || it == ',' || it == '!' || it == '?' || it == ';' || it == ':' || it == ')' }

        val middle = buildString {
            if (needsLeadingSpace) append(' ')
            append(addition)
            if (needsTrailingSpace) append(' ')
        }

        val combined = before + middle + after
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, combined)
        }

        val ok = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        if (ok) {
            val newCursor = (before.length + middle.length).coerceIn(0, combined.length)
            val selArgs = Bundle().apply {
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, newCursor)
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, newCursor)
            }
            try {
                node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, selArgs)
            } catch (_: Exception) {
            }
        }
        return ok
    }

    fun copyToClipboard(context: Context, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("TinyFlow Dictation", text))
    }
}
