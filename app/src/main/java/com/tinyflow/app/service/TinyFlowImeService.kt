package com.tinyflow.app.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.tinyflow.app.R
import com.tinyflow.app.TinyFlowApp
import com.tinyflow.app.data.NoteSource
import com.tinyflow.app.data.UserSettings
import com.tinyflow.app.models.ModelCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Play Protect–friendly Voice Keyboard (InputMethodService / IME).
 *
 * Works inside every Android app (WhatsApp, Gmail, Teams chat, Notes, Chrome,
 * and even banking apps that block Accessibility Services) with zero
 * BIND_ACCESSIBILITY_SERVICE permission.
 */
class TinyFlowImeService : InputMethodService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var app: TinyFlowApp

    private var statusLabel: TextView? = null
    private var previewLabel: TextView? = null
    private var micButtonBg: GradientDrawable? = null
    private var micButtonText: TextView? = null
    private var micButtonIcon: ImageView? = null
    private var currentSettings: UserSettings = UserSettings()

    override fun onCreate() {
        super.onCreate()
        app = application as TinyFlowApp
        observeState()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

    override fun onCreateInputView(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B1120"))
            setPadding(dp(14), dp(10), dp(14), dp(16))
        }

        // Top live transcript preview card
        val previewBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(14).toFloat()
            setColor(Color.parseColor("#182235"))
            setStroke(dp(1), Color.parseColor("#2A3955"))
        }

        val statusTv = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.parseColor("#22D3EE"))
            text = "TinyFlow Offline • Ready"
        }
        statusLabel = statusTv

        val previewTv = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#F1F5F9"))
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.START
            text = "Tap the mic below and speak naturally…"
            setPadding(0, dp(2), 0, 0)
        }
        previewLabel = previewTv

        val previewBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = previewBg
            setPadding(dp(12), dp(8), dp(12), dp(8))
            addView(statusTv)
            addView(previewTv)
        }
        root.addView(
            previewBox,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        )

        // Central prominent mic pill button
        val micBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(32).toFloat()
            setColor(Color.parseColor("#4F46E5"))
            setStroke(dp(2), Color.parseColor("#818CF8"))
        }
        micButtonBg = micBg

        val icon = ImageView(this).apply {
            setImageResource(R.drawable.ic_mic)
            setColorFilter(Color.WHITE)
        }
        micButtonIcon = icon

        val label = TextView(this).apply {
            text = "Tap to Speak"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(dp(10), 0, 0, 0)
        }
        micButtonText = label

        val micButton = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = micBg
            elevation = dp(6).toFloat()
            setOnClickListener { onMicPressed() }
            addView(icon, LinearLayout.LayoutParams(dp(26), dp(26)))
            addView(label)
        }
        root.addView(
            micButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(60)
            ).apply { bottomMargin = dp(12) }
        )

        // Utility key row: Switch Keyboard | Space | Backspace | Enter
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        fun makeKey(text: String, weight: Float, bgHex: String = "#1E293B", onClick: () -> Unit): Button {
            return Button(this).apply {
                this.text = text
                isAllCaps = false
                textSize = 13f
                setTextColor(Color.parseColor("#E2E8F0"))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.parseColor(bgHex))
                }
                setOnClickListener { onClick() }
                layoutParams = LinearLayout.LayoutParams(0, dp(42), weight).apply {
                    setMargins(dp(3), 0, dp(3), 0)
                }
            }
        }

        row.addView(makeKey("⌨ Switch", 1.15f) {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
        })
        row.addView(makeKey("Space", 1.5f) {
            currentInputConnection?.commitText(" ", 1)
        })
        row.addView(makeKey("⌫", 0.9f) {
            val ic = currentInputConnection ?: return@makeKey
            val selected = ic.getSelectedText(0)
            if (selected.isNullOrEmpty()) {
                ic.deleteSurroundingText(1, 0)
            } else {
                ic.commitText("", 1)
            }
        })
        row.addView(makeKey("↵", 0.9f, "#164E63") {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        })

        root.addView(
            row,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        return root
    }

    private fun onMicPressed() {
        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasMic) {
            statusLabel?.setTextColor(Color.parseColor("#FB7185"))
            statusLabel?.text = "Grant Microphone permission in TinyFlow first"
            return
        }

        val phase = app.dictationController.uiState.value.phase
        if (phase == DictationPhase.LISTENING || phase == DictationPhase.PREPARING) {
            app.dictationController.stopAndFinalize(source = NoteSource.KEYBOARD) { finalText ->
                if (finalText.isNotBlank()) {
                    val ic = currentInputConnection
                    if (ic != null) {
                        val before = ic.getTextBeforeCursor(1, 0)
                        val leadSpace = if (!before.isNullOrEmpty() && !before.last().isWhitespace()) " " else ""
                        ic.commitText("$leadSpace$finalText", 1)
                        statusLabel?.setTextColor(Color.parseColor("#34D399"))
                        statusLabel?.text = "✓ Inserted"
                    } else {
                        TextInjector.copyToClipboard(this, finalText)
                        statusLabel?.setTextColor(Color.parseColor("#34D399"))
                        statusLabel?.text = "Copied to clipboard"
                    }
                }
            }
        } else {
            app.dictationController.startDictation(
                fromOverlay = false,
                source = NoteSource.KEYBOARD,
                settings = currentSettings
            )
        }
    }

    private fun observeState() {
        scope.launch {
            combine(
                app.preferences.settings,
                app.dictationController.uiState
            ) { settings, dictation -> settings to dictation }
                .collectLatest { (settings, dictation) ->
                    currentSettings = settings
                    val langLabel = ModelCatalog.findLanguageLabel(settings.activePack, settings.activeLang)

                    when (dictation.phase) {
                        DictationPhase.LISTENING -> {
                            micButtonBg?.setColor(Color.parseColor("#0891B2"))
                            micButtonBg?.setStroke(dp(2), Color.parseColor("#22D3EE"))
                            micButtonText?.text = "Stop & Insert"
                            statusLabel?.setTextColor(Color.parseColor("#22D3EE"))
                            statusLabel?.text = "Listening ($langLabel)…"
                            previewLabel?.text = dictation.liveDisplayText.ifBlank { "Speak now…" }
                        }
                        DictationPhase.PREPARING -> {
                            micButtonBg?.setColor(Color.parseColor("#334155"))
                            micButtonText?.text = "Loading…"
                            statusLabel?.setTextColor(Color.parseColor("#22D3EE"))
                            statusLabel?.text = "Loading TinyASR…"
                        }
                        DictationPhase.PROCESSING -> {
                            micButtonBg?.setColor(Color.parseColor("#D97706"))
                            micButtonText?.text = "Polishing…"
                            statusLabel?.setTextColor(Color.parseColor("#FBBF24"))
                            statusLabel?.text = "Second-pass polish…"
                        }
                        DictationPhase.ERROR -> {
                            micButtonBg?.setColor(Color.parseColor("#991B1B"))
                            micButtonText?.text = "Tap to Speak"
                            statusLabel?.setTextColor(Color.parseColor("#FCA5A5"))
                            statusLabel?.text = dictation.statusNote
                        }
                        else -> {
                            micButtonBg?.setColor(Color.parseColor("#4F46E5"))
                            micButtonBg?.setStroke(dp(2), Color.parseColor("#818CF8"))
                            micButtonText?.text = "Tap to Speak"
                            statusLabel?.setTextColor(Color.parseColor("#94A3B8"))
                            statusLabel?.text = "TinyFlow Offline • $langLabel"
                            previewLabel?.text = dictation.finalTranscript.ifBlank {
                                "Tap the mic below and speak naturally…"
                            }
                        }
                    }
                }
        }
    }
}
