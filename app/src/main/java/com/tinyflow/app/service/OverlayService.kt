package com.tinyflow.app.service

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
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
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.tinyflow.app.MainActivity
import com.tinyflow.app.R
import com.tinyflow.app.TinyFlowApp
import com.tinyflow.app.data.NoteSource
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
 * Refined floating dictation overlay inspired by Wispr Flow, styled for TinyFlow:
 * - Idle: 48dp × 48dp squircle (16dp radius) in Obsidian Ink (#141619) with 1dp border (#2A2E35)
 *         and the 3-primitive TinyFlow mark. Smooth drag + snap to screen edges.
 * - Recording: Spring-morphs horizontally into a 148dp × 48dp pill (24dp radius) containing:
 *              [ × cancel ]  [ reactive 4-bar terracotta waveform ]  [ ✓ confirm ]
 * - Processing: Subtle morphing pulse while TinyASR finalizes before collapsing back to squircle.
 */
class OverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var windowManager: WindowManager
    private lateinit var app: TinyFlowApp

    private var rootFrame: FrameLayout? = null
    private var rootBg: GradientDrawable? = null
    private var rootParams: WindowManager.LayoutParams? = null

    private var idleMarkView: ImageView? = null
    private var activeRow: LinearLayout? = null
    private var waveformView: WaveformBarsView? = null
    private var cancelBtn: View? = null
    private var confirmBtn: View? = null

    private var morphAnimator: ValueAnimator? = null
    private var snapAnimator: ValueAnimator? = null
    private var pulseAnimator: AnimatorSet? = null

    private var isExpanded = false
    private var snappedRight = true
    private var currentSettings: UserSettings = UserSettings()

    private val idleSizePx by lazy { dp(48) }
    private val expandedWidthPx by lazy { dp(148) }
    private val idleRadiusPx by lazy { dp(16).toFloat() }
    private val expandedRadiusPx by lazy { dp(24).toFloat() }
    private val edgeMarginPx by lazy { dp(12) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        app = application as TinyFlowApp
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        createNotificationChannel()
        startForegroundWithType(buildNotification("Overlay ready"))

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Grant 'Display over other apps' first", Toast.LENGTH_SHORT).show()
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
            ACTION_TOGGLE_RECORD -> toggleFromIdle()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        morphAnimator?.cancel()
        snapAnimator?.cancel()
        stopPulse()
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
            description = "Keeps the TinyFlow floating dictation overlay ready"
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
            .setSmallIcon(R.drawable.ic_tinyflow_mono)
            .setContentTitle("TinyFlow")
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
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = idleRadiusPx
            setColor(Color.parseColor("#141619")) // Obsidian Ink
            setStroke(dp(1), Color.parseColor("#2A2E35"))
        }
        rootBg = bg

        val frame = FrameLayout(this).apply {
            background = bg
            clipChildren = true
            clipToPadding = true
        }
        rootFrame = frame

        // Idle: centered 3-primitive TinyFlow mark
        val mark = ImageView(this).apply {
            setImageResource(R.drawable.ic_tinyflow_mark)
            scaleType = ImageView.ScaleType.FIT_CENTER
            val pad = dp(12)
            setPadding(pad, pad, pad, pad)
        }
        idleMarkView = mark
        frame.addView(mark, FrameLayout.LayoutParams(idleSizePx, idleSizePx, Gravity.CENTER))

        // Active Recording Row: [ × ] [ 4-bar waveform ] [ ✓ ]
        val cancel = SymbolButtonView(this, SymbolButtonView.Symbol.CLOSE, Color.parseColor("#F4F4F0")).apply {
            contentDescription = "Cancel dictation"
            setOnClickListener {
                app.dictationController.cancelDictation()
            }
        }
        cancelBtn = cancel

        val wave = WaveformBarsView(this, Color.parseColor("#D95D39"))
        waveformView = wave

        val confirm = SymbolButtonView(this, SymbolButtonView.Symbol.CHECK, Color.parseColor("#D95D39")).apply {
            contentDescription = "Confirm dictation"
            setOnClickListener {
                confirmDictation()
            }
        }
        confirmBtn = confirm

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            alpha = 0f
            visibility = View.GONE
            setPadding(dp(8), 0, dp(8), 0)
            addView(cancel, LinearLayout.LayoutParams(dp(36), dp(36)))
            addView(wave, LinearLayout.LayoutParams(0, dp(28), 1f))
            addView(confirm, LinearLayout.LayoutParams(dp(36), dp(36)))
        }
        activeRow = row
        frame.addView(row, FrameLayout.LayoutParams(expandedWidthPx, idleSizePx, Gravity.CENTER))

        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels

        val params = WindowManager.LayoutParams(
            idleSizePx,
            idleSizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenW - idleSizePx - edgeMarginPx
            y = screenH / 2 - idleSizePx / 2
        }
        rootParams = params

        // Smooth drag + edge-snap + tap OR hold-to-talk when collapsed
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        var holdingToTalk = false
        val slop = dp(7)
        val holdRunnable = Runnable {
            if (!moved && !isExpanded) {
                holdingToTalk = true
                frame.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                toggleFromIdle()
            }
        }

        frame.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnimator?.cancel()
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    holdingToTalk = false
                    if (!isExpanded) {
                        handler.postDelayed(holdRunnable, 320L)
                    }
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > slop || abs(dy) > slop) {
                        moved = true
                        handler.removeCallbacks(holdRunnable)
                    }
                    if (moved && !holdingToTalk) {
                        val maxX = resources.displayMetrics.widthPixels - params.width - edgeMarginPx
                        val maxY = resources.displayMetrics.heightPixels - idleSizePx - dp(36)
                        params.x = (initialX + dx).coerceIn(edgeMarginPx, maxOf(edgeMarginPx, maxX))
                        params.y = (initialY + dy).coerceIn(dp(36), maxOf(dp(36), maxY))
                        safeUpdateLayout()
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(holdRunnable)
                    if (holdingToTalk) {
                        holdingToTalk = false
                        val phase = app.dictationController.uiState.value.phase
                        if (phase == DictationPhase.LISTENING || phase == DictationPhase.PREPARING) {
                            confirmDictation()
                        }
                    } else if (!moved && event.actionMasked == MotionEvent.ACTION_UP) {
                        if (!isExpanded) {
                            toggleFromIdle()
                        }
                    } else if (moved) {
                        snapToNearestEdge()
                    }
                    true
                }
                else -> false
            }
        }

        try {
            windowManager.addView(frame, params)
        } catch (e: Exception) {
            Toast.makeText(this, "Overlay error: ${e.message}", Toast.LENGTH_SHORT).show()
            stopSelf()
        }
    }

    private fun toggleFromIdle() {
        val phase = app.dictationController.uiState.value.phase
        if (phase == DictationPhase.LISTENING || phase == DictationPhase.PREPARING) {
            confirmDictation()
        } else {
            app.dictationController.startDictation(
                fromOverlay = true,
                source = NoteSource.BUBBLE,
                settings = currentSettings
            )
        }
    }

    private fun confirmDictation() {
        app.dictationController.stopAndFinalize(source = NoteSource.BUBBLE) { finalText ->
            if (finalText.isBlank()) {
                Toast.makeText(this, "No speech detected", Toast.LENGTH_SHORT).show()
                return@stopAndFinalize
            }
            val status = OverlayTextInserter.insertFromOverlay(this, finalText)
            Toast.makeText(this, status, Toast.LENGTH_SHORT).show()
        }
    }

    private fun snapToNearestEdge() {
        val params = rootParams ?: return
        val screenW = resources.displayMetrics.widthPixels
        val midX = params.x + params.width / 2
        snappedRight = midX >= screenW / 2
        val targetX = if (snappedRight) {
            screenW - params.width - edgeMarginPx
        } else {
            edgeMarginPx
        }

        snapAnimator?.cancel()
        snapAnimator = ValueAnimator.ofInt(params.x, targetX).apply {
            duration = 200L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                params.x = it.animatedValue as Int
                safeUpdateLayout()
            }
            start()
        }
    }

    private fun morphTo(expand: Boolean) {
        if (isExpanded == expand) return
        isExpanded = expand
        val params = rootParams ?: return
        val bg = rootBg ?: return
        val mark = idleMarkView ?: return
        val row = activeRow ?: return

        val startW = params.width
        val endW = if (expand) expandedWidthPx else idleSizePx
        val startR = if (expand) idleRadiusPx else expandedRadiusPx
        val endR = if (expand) expandedRadiusPx else idleRadiusPx
        val startX = params.x
        val screenW = resources.displayMetrics.widthPixels
        val endX = if (snappedRight) {
            (screenW - endW - edgeMarginPx).coerceAtLeast(edgeMarginPx)
        } else {
            startX
        }

        if (expand) {
            row.visibility = View.VISIBLE
        }

        morphAnimator?.cancel()
        morphAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (expand) 230L else 190L
            interpolator = if (expand) OvershootInterpolator(0.75f) else DecelerateInterpolator()
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                val clamped = f.coerceIn(0f, 1f)
                params.width = (startW + (endW - startW) * f).toInt().coerceAtLeast(idleSizePx)
                params.x = (startX + (endX - startX) * f).toInt()
                    .coerceIn(edgeMarginPx, maxOf(edgeMarginPx, screenW - params.width - edgeMarginPx))
                bg.cornerRadius = startR + (endR - startR) * clamped

                if (expand) {
                    mark.alpha = (1f - clamped * 1.8f).coerceIn(0f, 1f)
                    row.alpha = ((clamped - 0.25f) / 0.75f).coerceIn(0f, 1f)
                } else {
                    mark.alpha = ((clamped - 0.2f) / 0.8f).coerceIn(0f, 1f)
                    row.alpha = (1f - clamped * 1.8f).coerceIn(0f, 1f)
                    if (clamped >= 1f) {
                        row.visibility = View.GONE
                    }
                }
                safeUpdateLayout()
            }
            start()
        }
    }

    private fun startPulse() {
        val frame = rootFrame ?: return
        if (pulseAnimator?.isRunning == true) return
        rootBg?.setStroke(dp(1), Color.parseColor("#D95D39"))
        val sx = ObjectAnimator.ofFloat(frame, View.SCALE_X, 1f, 0.94f, 1f).apply {
            repeatCount = ObjectAnimator.INFINITE
            duration = 680L
        }
        val sy = ObjectAnimator.ofFloat(frame, View.SCALE_Y, 1f, 0.94f, 1f).apply {
            repeatCount = ObjectAnimator.INFINITE
            duration = 680L
        }
        pulseAnimator = AnimatorSet().apply {
            playTogether(sx, sy)
            start()
        }
    }

    private fun stopPulse() {
        pulseAnimator?.cancel()
        pulseAnimator = null
        rootFrame?.scaleX = 1f
        rootFrame?.scaleY = 1f
    }

    private fun safeUpdateLayout() {
        val frame = rootFrame ?: return
        val params = rootParams ?: return
        try {
            windowManager.updateViewLayout(frame, params)
        } catch (_: Exception) {
        }
    }

    private fun removeViews() {
        rootFrame?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        rootFrame = null
    }

    private fun observeState() {
        serviceScope.launch {
            combine(
                app.preferences.settings,
                app.dictationController.uiState
            ) { settings, dictation ->
                settings to dictation
            }.collectLatest { (settings, dictation) ->
                currentSettings = settings
                app.dictationController.updateSettingsSnapshot(settings)

                when (dictation.phase) {
                    DictationPhase.LISTENING -> {
                        stopPulse()
                        rootBg?.setStroke(dp(1), Color.parseColor("#D95D39"))
                        morphTo(expand = true)
                        waveformView?.setAmplitude(dictation.amplitude)
                    }
                    DictationPhase.PREPARING -> {
                        rootBg?.setStroke(dp(1), Color.parseColor("#D95D39"))
                        morphTo(expand = true)
                        waveformView?.setAmplitude(0.18f)
                        startPulse()
                    }
                    DictationPhase.PROCESSING -> {
                        waveformView?.setAmplitude(0.12f)
                        startPulse()
                    }
                    DictationPhase.DONE -> {
                        stopPulse()
                        rootBg?.setStroke(dp(1), Color.parseColor("#2F6F4E"))
                        morphTo(expand = false)
                        handler.postDelayed({
                            if (app.dictationController.uiState.value.phase == DictationPhase.DONE ||
                                app.dictationController.uiState.value.phase == DictationPhase.IDLE
                            ) {
                                rootBg?.setStroke(dp(1), Color.parseColor("#2A2E35"))
                            }
                        }, 900L)
                    }
                    DictationPhase.ERROR -> {
                        stopPulse()
                        rootBg?.setStroke(dp(1), Color.parseColor("#D95D39"))
                        morphTo(expand = false)
                        if (dictation.statusNote.isNotBlank()) {
                            Toast.makeText(this@OverlayService, dictation.statusNote, Toast.LENGTH_SHORT).show()
                        }
                    }
                    DictationPhase.IDLE -> {
                        stopPulse()
                        rootBg?.setStroke(dp(1), Color.parseColor("#2A2E35"))
                        waveformView?.setAmplitude(0f)
                        morphTo(expand = false)
                    }
                }
            }
        }
    }

    /**
     * Minimal 4-bar reactive audio waveform in Burnt Terracotta (#D95D39).
     */
    private class WaveformBarsView(context: Context, color: Int) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        private val rect = RectF()
        private var targetAmp = 0f
        private var displayAmp = 0f
        private val weights = floatArrayOf(0.55f, 1.0f, 0.82f, 0.48f)

        fun setAmplitude(amp: Float) {
            targetAmp = amp.coerceIn(0f, 1f)
            postInvalidateOnAnimation()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            // Smooth exponential decay/attack
            displayAmp += (targetAmp - displayAmp) * 0.42f

            val density = resources.displayMetrics.density
            val barW = 3f * density
            val gap = 5f * density
            val totalW = barW * 4f + gap * 3f
            val startX = (width - totalW) / 2f
            val maxH = height * 0.78f
            val minH = 4f * density
            val radius = barW / 2f

            for (i in 0..3) {
                val h = (minH + (maxH - minH) * (0.16f + displayAmp * 0.84f) * weights[i])
                    .coerceIn(minH, maxH)
                val left = startX + i * (barW + gap)
                val top = (height - h) / 2f
                rect.set(left, top, left + barW, top + h)
                canvas.drawRoundRect(rect, radius, radius, paint)
            }

            if (abs(targetAmp - displayAmp) > 0.01f) {
                postInvalidateOnAnimation()
            }
        }
    }

    /**
     * Crisp geometric × (cancel) or ✓ (confirm) button for the expanded overlay pill.
     */
    private class SymbolButtonView(
        context: Context,
        private val symbol: Symbol,
        color: Int
    ) : View(context) {
        enum class Symbol { CLOSE, CHECK }

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 2f * context.resources.displayMetrics.density
        }

        init {
            isClickable = true
            isFocusable = true
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val r = 5.5f * resources.displayMetrics.density
            when (symbol) {
                Symbol.CLOSE -> {
                    canvas.drawLine(cx - r, cy - r, cx + r, cy + r, paint)
                    canvas.drawLine(cx + r, cy - r, cx - r, cy + r, paint)
                }
                Symbol.CHECK -> {
                    canvas.drawLine(cx - r * 1.1f, cy, cx - r * 0.2f, cy + r * 0.85f, paint)
                    canvas.drawLine(cx - r * 0.2f, cy + r * 0.85f, cx + r * 1.15f, cy - r * 0.85f, paint)
                }
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "tinyflow_overlay"
        const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.tinyflow.app.ACTION_STOP_OVERLAY"
        const val ACTION_TOGGLE_RECORD = "com.tinyflow.app.ACTION_TOGGLE_RECORD"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            context.startForegroundService(Intent(context, OverlayService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayService::class.java))
        }
    }
}
