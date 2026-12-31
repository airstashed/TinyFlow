package com.tinyflow.app.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.tinyflow.app.MainActivity
import com.tinyflow.app.R
import com.tinyflow.app.TinyFlowApp
import com.tinyflow.app.data.UserSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Persistent foreground service drawing a draggable Wispr Flow–style floating
 * dictation bubble and live transcript pill over any Android app.
 */
class OverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var windowManager: WindowManager
    private lateinit var app: TinyFlowApp

    private var bubbleView: View? = null
    private var bubbleIcon: ImageView? = null
    private var bubbleBg: GradientDrawable? = null
    private var bubbleParams: WindowManager.LayoutParams? = null

    private var pillView: LinearLayout? = null
    private var pillText: TextView? = null
    private var pillStatus: TextView? = null
    private var pillParams: WindowManager.LayoutParams? = null

    private var currentSettings: UserSettings = UserSettings()
    private var hideFeedbackRunnable: Runnable? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        app = application as TinyFlowApp
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        createNotificationChannel()
        startForegroundWithType(buildNotification("Floating bubble ready"))

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Grant 'Display over other apps' permission first", Toast.LENGTH_SHORT).show()
            stopSelf()
            return
        }

        setupViews()
        observeState()
        isRunning = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                serviceScope.launch { app.preferences.setOverlayEnabled(false) }
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_RECORD -> toggleDictation()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        hideFeedbackRunnable?.let { handler.removeCallbacks(it) }
        removeViews()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundWithType(notification: Notification) {
        val hasMic = androidx.core.content.ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.RECORD_AUDIO
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val type = if (hasMic) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
            startForeground(NOTIFICATION_ID, notification, type)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && hasMic) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_overlay),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps the TinyFlow floating dictation bubble active across apps"
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(status: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, OverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mic)
            .setContentTitle("TinyFlow Active")
            .setContentText(status)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "Turn Off", stopIntent)
            .build()
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

    @SuppressLint("ClickableViewAccessibility")
    private fun setupViews() {
        val sizePx = dp(58)
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#E60F172A"))
            setStroke(dp(2), Color.parseColor("#818CF8"))
        }
        bubbleBg = bg

        val icon = ImageView(this).apply {
            setImageResource(R.drawable.ic_mic)
            setColorFilter(Color.parseColor("#E0E7FF"))
            val pad = dp(15)
            setPadding(pad, pad, pad, pad)
        }
        bubbleIcon = icon

        val container = LinearLayout(this).apply {
            background = bg
            gravity = Gravity.CENTER
            elevation = dp(10).toFloat()
            addView(icon, LinearLayout.LayoutParams(sizePx, sizePx))
        }
        bubbleView = container

        val displayWidth = resources.displayMetrics.widthPixels
        val bParams = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = displayWidth - sizePx - dp(16)
            y = resources.displayMetrics.heightPixels / 2
        }
        bubbleParams = bParams

        // Drag + tap listener
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        val slop = dp(8)

        container.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = bParams.x
                    initialY = bParams.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > slop || abs(dy) > slop) moved = true
                    if (moved) {
                        bParams.x = initialX + dx
                        bParams.y = (initialY + dy).coerceIn(dp(40), resources.displayMetrics.heightPixels - sizePx - dp(40))
                        try {
                            windowManager.updateViewLayout(container, bParams)
                            positionPill()
                        } catch (_: Exception) {
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        toggleDictation()
                    } else {
                        // Snap neatly to nearest horizontal edge
                        val screenW = resources.displayMetrics.widthPixels
                        val mid = bParams.x + sizePx / 2
                        bParams.x = if (mid < screenW / 2) dp(12) else screenW - sizePx - dp(12)
                        try {
                            windowManager.updateViewLayout(container, bParams)
                            positionPill()
                        } catch (_: Exception) {
                        }
                    }
                    true
                }
                else -> false
            }
        }

        // Live streaming pill shown above the bubble during dictation
        val pillBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(16).toFloat()
            setColor(Color.parseColor("#F00F172A"))
            setStroke(dp(1), Color.parseColor("#475569"))
        }

        val statusTv = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.parseColor("#22D3EE"))
            text = "Listening…"
        }
        pillStatus = statusTv

        val textTv = TextView(this).apply {
            textSize = 13.5f
            setTextColor(Color.WHITE)
            maxLines = 3
            text = ""
        }
        pillText = textTv

        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = pillBg
            setPadding(dp(14), dp(10), dp(14), dp(10))
            elevation = dp(12).toFloat()
            visibility = View.GONE
            addView(statusTv)
            addView(textTv)
        }
        pillView = pill

        val pParams = WindowManager.LayoutParams(
            minOf(dp(290), resources.displayMetrics.widthPixels - dp(40)),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(20)
            y = bParams.y - dp(90)
        }
        pillParams = pParams

        try {
            windowManager.addView(container, bParams)
            windowManager.addView(pill, pParams)
            positionPill()
        } catch (e: Exception) {
            Toast.makeText(this, "Overlay error: ${e.message}", Toast.LENGTH_SHORT).show()
            stopSelf()
        }
    }

    private fun positionPill() {
        val pill = pillView ?: return
        val pp = pillParams ?: return
        val bp = bubbleParams ?: return
        val screenW = resources.displayMetrics.widthPixels
        pp.x = ((screenW - pp.width) / 2).coerceAtLeast(dp(12))
        pp.y = (bp.y - dp(96)).coerceAtLeast(dp(48))
        try {
            windowManager.updateViewLayout(pill, pp)
        } catch (_: Exception) {
        }
    }

    private fun removeViews() {
        bubbleView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        pillView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        bubbleView = null
        pillView = null
    }

    private fun toggleDictation() {
        val state = app.dictationController.uiState.value
        if (state.phase == DictationPhase.LISTENING || state.phase == DictationPhase.PREPARING) {
            app.dictationController.stopAndFinalize { finalText ->
                if (finalText.isBlank()) {
                    showTempPill("No speech detected", "#94A3B8", "")
                    return@stopAndFinalize
                }
                val a11y = FlowAccessibilityService.instance
                val result = if (a11y != null) {
                    a11y.insertText(finalText, currentSettings.autoPasteFallback)
                } else {
                    TextInjector.copyToClipboard(this, finalText)
                    InjectionResult.COPIED_ONLY
                }
                val label = when (result) {
                    InjectionResult.INSERTED -> "✓ Inserted"
                    InjectionResult.PASTED -> "✓ Pasted"
                    InjectionResult.COPIED_ONLY -> "Copied to clipboard"
                    InjectionResult.NO_TARGET -> "Copied (no text field)"
                }
                showTempPill(label, "#34D399", finalText)
            }
        } else {
            app.dictationController.startDictation(fromOverlay = true, settings = currentSettings)
        }
    }

    private fun showTempPill(status: String, hexColor: String, text: String) {
        val pill = pillView ?: return
        pillStatus?.setTextColor(Color.parseColor(hexColor))
        pillStatus?.text = status
        pillText?.text = text
        pillText?.visibility = if (text.isEmpty()) View.GONE else View.VISIBLE
        positionPill()
        pill.visibility = View.VISIBLE

        hideFeedbackRunnable?.let { handler.removeCallbacks(it) }
        val r = Runnable {
            if (app.dictationController.uiState.value.phase != DictationPhase.LISTENING &&
                app.dictationController.uiState.value.phase != DictationPhase.PROCESSING
            ) {
                pillView?.visibility = View.GONE
            }
        }
        hideFeedbackRunnable = r
        handler.postDelayed(r, 2200L)
    }

    private fun observeState() {
        serviceScope.launch {
            combine(
                app.preferences.settings,
                FlowAccessibilityService.isConnected,
                FlowAccessibilityService.isTextFieldFocused,
                app.dictationController.uiState
            ) { settings, a11yConnected, textFocused, dictation ->
                Quad(settings, a11yConnected, textFocused, dictation)
            }.collectLatest { (settings, a11yConnected, textFocused, dictation) ->
                currentSettings = settings
                app.dictationController.updateSettingsSnapshot(settings)

                val activeDictation = dictation.phase == DictationPhase.LISTENING ||
                    dictation.phase == DictationPhase.PREPARING ||
                    dictation.phase == DictationPhase.PROCESSING

                val shouldShowBubble = activeDictation ||
                    !settings.showBubbleOnlyInTextField ||
                    !a11yConnected ||
                    textFocused

                bubbleView?.visibility = if (shouldShowBubble) View.VISIBLE else View.GONE

                when (dictation.phase) {
                    DictationPhase.LISTENING -> {
                        bubbleBg?.setColor(Color.parseColor("#FF4F46E5"))
                        bubbleBg?.setStroke(dp(3), Color.parseColor("#22D3EE"))
                        bubbleIcon?.setColorFilter(Color.WHITE)
                        val scale = 1.0f + (dictation.amplitude * 0.14f)
                        bubbleView?.scaleX = scale
                        bubbleView?.scaleY = scale

                        hideFeedbackRunnable?.let { handler.removeCallbacks(it) }
                        pillStatus?.setTextColor(Color.parseColor("#22D3EE"))
                        pillStatus?.text = "Listening • Tap bubble to insert"
                        pillText?.text = dictation.liveDisplayText.ifBlank { "Speak now…" }
                        pillText?.visibility = View.VISIBLE
                        positionPill()
                        pillView?.visibility = View.VISIBLE
                    }
                    DictationPhase.PREPARING -> {
                        bubbleBg?.setColor(Color.parseColor("#E6334155"))
                        bubbleBg?.setStroke(dp(2), Color.parseColor("#22D3EE"))
                        bubbleView?.scaleX = 1f
                        bubbleView?.scaleY = 1f
                        pillStatus?.setTextColor(Color.parseColor("#22D3EE"))
                        pillStatus?.text = "Loading TinyASR…"
                        pillText?.visibility = View.GONE
                        positionPill()
                        pillView?.visibility = View.VISIBLE
                    }
                    DictationPhase.PROCESSING -> {
                        bubbleBg?.setColor(Color.parseColor("#E6D97706"))
                        bubbleBg?.setStroke(dp(2), Color.parseColor("#FDE68A"))
                        bubbleView?.scaleX = 1f
                        bubbleView?.scaleY = 1f
                        pillStatus?.setTextColor(Color.parseColor("#FBBF24"))
                        pillStatus?.text = "Polishing…"
                        pillText?.text = dictation.liveDisplayText
                        pillText?.visibility = if (dictation.liveDisplayText.isEmpty()) View.GONE else View.VISIBLE
                        positionPill()
                        pillView?.visibility = View.VISIBLE
                    }
                    DictationPhase.DONE -> {
                        bubbleBg?.setColor(Color.parseColor("#E60F172A"))
                        bubbleBg?.setStroke(dp(2), Color.parseColor("#34D399"))
                        bubbleIcon?.setColorFilter(Color.parseColor("#E0E7FF"))
                        bubbleView?.scaleX = 1f
                        bubbleView?.scaleY = 1f
                    }
                    DictationPhase.ERROR -> {
                        bubbleBg?.setColor(Color.parseColor("#E67F1D1D"))
                        bubbleBg?.setStroke(dp(2), Color.parseColor("#FCA5A5"))
                        bubbleView?.scaleX = 1f
                        bubbleView?.scaleY = 1f
                        showTempPill("Error", "#FCA5A5", dictation.statusNote)
                    }
                    DictationPhase.IDLE -> {
                        bubbleBg?.setColor(Color.parseColor("#E60F172A"))
                        bubbleBg?.setStroke(dp(2), Color.parseColor("#818CF8"))
                        bubbleIcon?.setColorFilter(Color.parseColor("#E0E7FF"))
                        bubbleView?.scaleX = 1f
                        bubbleView?.scaleY = 1f
                    }
                }
            }
        }
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    companion object {
        const val CHANNEL_ID = "tinyflow_overlay"
        const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.tinyflow.app.ACTION_STOP_OVERLAY"
        const val ACTION_TOGGLE_RECORD = "com.tinyflow.app.ACTION_TOGGLE_RECORD"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val intent = Intent(context, OverlayService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayService::class.java))
        }
    }
}
