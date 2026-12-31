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
 * Refined Obsidian Ink Voice Keyboard (InputMethodService / IME).
 * Matches TinyFlow's quiet editorial palette with Burnt Terracotta recording state.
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
            setBackgroundColor(Color.parseColor("#141619")) // Obsidian Ink
            setPadding(dp(16), dp(12), dp(16), dp(16))
        }

        val previewBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(12).toFloat()
            setColor(Color.parseColor("#1B1E23"))
            setStroke(dp(1), Color.parseColor("#2A2E35"))
        }

        val statusTv = TextView(this).apply {
            textSize = 10.5f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#8E9196"))
            text = "OFFLINE · TINYASR"
        }
        statusLabel = statusTv

        val previewTv = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#F4F4F0"))
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.START
            text = "Tap to speak naturally…"
            setPadding(0, dp(3), 0, 0)
        }
        previewLabel = previewTv

        val previewBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = previewBg
            setPadding(dp(12), dp(9), dp(12), dp(9))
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

        val micBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(16).toFloat()
            setColor(Color.parseColor("#1B1E23"))
            setStroke(dp(1), Color.parseColor("#2A2E35"))
        }
        micButtonBg = micBg

        val icon = ImageView(this).apply {
            setImageResource(R.drawable.ic_tinyflow_mark)
        }
        micButtonIcon = icon

        val label = TextView(this).apply {
            text = "Tap to Speak"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#F4F4F0"))
            setPadding(dp(10), 0, 0, 0)
        }
        micButtonText = label

        val micButton = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = micBg
            setOnClickListener { onMicPressed() }
            addView(icon, LinearLayout.LayoutParams(dp(22), dp(22)))
            addView(label)
        }
        root.addView(
            micButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(54)
            ).apply { bottomMargin = dp(12) }
        )

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        fun makeKey(text: String, weight: Float, onClick: () -> Unit): Button {
            return Button(this).apply {
                this.text = text
                isAllCaps = false
                textSize = 12.5f
                setTextColor(Color.parseColor("#F4F4F0"))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.parseColor("#1B1E23"))
                    setStroke(dp(1), Color.parseColor("#2A2E35"))
                }
                setOnClickListener { onClick() }
                layoutParams = LinearLayout.LayoutParams(0, dp(42), weight).apply {
                    setMargins(dp(3), 0, dp(3), 0)
                }
            }
        }

        row.addView(makeKey("Switch", 1.1f) {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
        })
        row.addView(makeKey("Space", 1.55f) {
            currentInputConnection?.commitText(" ", 1)
        })
        row.addView(makeKey("⌫", 0.85f) {
            val ic = currentInputConnection ?: return@makeKey
            val selected = ic.getSelectedText(0)
            if (selected.isNullOrEmpty()) {
                ic.deleteSurroundingText(1, 0)
            } else {
                ic.commitText("", 1)
            }
        })
        row.addView(makeKey("↵", 0.85f) {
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
            statusLabel?.setTextColor(Color.parseColor("#D95D39"))
            statusLabel?.text = "GRANT MICROPHONE IN TINYFLOW"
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
                        statusLabel?.setTextColor(Color.parseColor("#5FA67F"))
                        statusLabel?.text = "INSERTED"
                        if (currentSettings.autoReturnKeyboard) {
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                                switchToPreviousInputMethod()
                            } else {
                                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                imm?.showInputMethodPicker()
                            }
                        }
                    } else {
                        TextInjector.copyToClipboard(this, finalText)
                        statusLabel?.setTextColor(Color.parseColor("#5FA67F"))
                        statusLabel?.text = "COPIED"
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
                            micButtonBg?.setColor(Color.parseColor("#D95D39"))
                            micButtonBg?.setStroke(dp(1), Color.parseColor("#D95D39"))
                            micButtonIcon?.setImageResource(R.drawable.ic_tinyflow_mono)
                            micButtonText?.text = "Done"
                            statusLabel?.setTextColor(Color.parseColor("#D95D39"))
                            statusLabel?.text = "RECORDING · ${langLabel.uppercase()}"
                            previewLabel?.text = dictation.liveDisplayText.ifBlank { "Listening…" }
                        }
                        DictationPhase.PREPARING -> {
                            micButtonBg?.setColor(Color.parseColor("#1B1E23"))
                            micButtonBg?.setStroke(dp(1), Color.parseColor("#D95D39"))
                            micButtonText?.text = "Starting…"
                            statusLabel?.setTextColor(Color.parseColor("#D95D39"))
                            statusLabel?.text = "LOADING TINYASR"
                        }
                        DictationPhase.PROCESSING -> {
                            micButtonBg?.setColor(Color.parseColor("#1B1E23"))
                            micButtonBg?.setStroke(dp(1), Color.parseColor("#D95D39"))
                            micButtonText?.text = "Finalizing…"
                            statusLabel?.setTextColor(Color.parseColor("#D95D39"))
                            statusLabel?.text = "POLISHING"
                        }
                        DictationPhase.ERROR -> {
                            micButtonBg?.setColor(Color.parseColor("#1B1E23"))
                            micButtonBg?.setStroke(dp(1), Color.parseColor("#D95D39"))
                            micButtonIcon?.setImageResource(R.drawable.ic_tinyflow_mark)
                            micButtonText?.text = "Tap to Speak"
                            statusLabel?.setTextColor(Color.parseColor("#D95D39"))
                            statusLabel?.text = dictation.statusNote.uppercase()
                        }
                        else -> {
                            micButtonBg?.setColor(Color.parseColor("#1B1E23"))
                            micButtonBg?.setStroke(dp(1), Color.parseColor("#2A2E35"))
                            micButtonIcon?.setImageResource(R.drawable.ic_tinyflow_mark)
                            micButtonText?.text = "Tap to Speak"
                            statusLabel?.setTextColor(Color.parseColor("#8E9196"))
                            statusLabel?.text = "OFFLINE · ${langLabel.uppercase()}"
                            previewLabel?.text = dictation.finalTranscript.ifBlank {
                                "Tap to speak naturally…"
                            }
                        }
                    }
                }
        }
    }
}
