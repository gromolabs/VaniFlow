package com.vaniflow.app.overlay

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.vaniflow.app.MainActivity
import com.vaniflow.app.R
import com.vaniflow.app.VaniFlowApp
import com.vaniflow.app.accessibility.VaniFlowAccessibilityService
import com.vaniflow.app.data.AppSettings
import com.vaniflow.app.data.CommonApps
import com.vaniflow.app.data.DictationPhase
import com.vaniflow.app.data.DictationUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

class FloatingPillService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var windowManager: WindowManager? = null
    private var rootRow: LinearLayout? = null
    private var bubbleFrame: FrameLayout? = null
    private var outerRingView: FrameLayout? = null
    private var innerCircleView: FrameLayout? = null
    private var iconView: ImageView? = null
    private var statusDotView: View? = null
    private var cancelPillView: FrameLayout? = null
    private var cancelIconView: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var pulseAnimator: ValueAnimator? = null
    private var snapAnimator: ValueAnimator? = null

    private var currentSettings: AppSettings = AppSettings()
    private var currentPhase: DictationPhase = DictationPhase.IDLE
    private var a11yConnected: Boolean = false
    private var a11yShouldShow: Boolean = false
    private var activePackage: String? = null
    private var isSnappedLeft: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        val app = VaniFlowApp.from(this)
        if (!app.controller.hasMicPermission() || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        if (!startForegroundSafely()) {
            stopSelf()
            return
        }

        currentSettings = app.repository.settings.value
        a11yConnected = VaniFlowAccessibilityService.isConnected.value
        a11yShouldShow = VaniFlowAccessibilityService.shouldShowBubble.value
        activePackage = VaniFlowAccessibilityService.activePackageName.value

        if (!attachFloatingBubble()) {
            stopSelf()
            return
        }

        _isRunning.value = true
        updateBubbleVisibility()

        scope.launch {
            app.repository.settings.collect { settings ->
                val themeChanged = currentSettings.darkTheme != settings.darkTheme
                currentSettings = settings
                if (themeChanged) {
                    applyVisualState(currentPhase)
                }
                updateBubbleVisibility()
            }
        }

        scope.launch {
            app.controller.uiState.collect { uiState: DictationUiState ->
                if (currentPhase != uiState.phase) {
                    currentPhase = uiState.phase
                    applyVisualState(uiState.phase)
                    updateCancelPillVisibility()
                    updateBubbleVisibility()
                }
            }
        }

        scope.launch {
            VaniFlowAccessibilityService.isConnected.collect { connected ->
                a11yConnected = connected
                updateBubbleVisibility()
            }
        }

        scope.launch {
            VaniFlowAccessibilityService.shouldShowBubble.collect { show ->
                a11yShouldShow = show
                updateBubbleVisibility()
            }
        }

        scope.launch {
            VaniFlowAccessibilityService.activePackageName.collect { pkg ->
                activePackage = pkg
                updateBubbleVisibility()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        pulseAnimator?.cancel()
        pulseAnimator = null
        snapAnimator?.cancel()
        snapAnimator = null
        scope.cancel()

        val view = rootRow
        rootRow = null
        if (view != null) {
            runCatching { windowManager?.removeView(view) }
        }
        _isRunning.value = false
        super.onDestroy()
    }

    private fun startForegroundSafely(): Boolean {
        val notification = buildNotification()
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                startForeground(
                    NOTIF_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIF_ID, notification)
            }
            true
        }.getOrElse {
            false
        }
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, FloatingPillService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_mic)
            .setContentTitle(getString(R.string.bubble_notif_title))
            .setContentText(getString(R.string.bubble_notif_text))
            .setContentIntent(openPending)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setColor(Color.parseColor("#3A94FF"))
            .addAction(0, "Hide", stopPending)
            .build()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachFloatingBubble(): Boolean {
        val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return false
        windowManager = wm

        val bubblePx = dp(BUBBLE_SIZE_DP)
        val dotPx = dp(12f)
        val cancelPx = dp(CANCEL_SIZE_DP)
        val slotPx = bubblePx + dp(6f)
        val metrics = resources.displayMetrics
        val marginPx = dp(12f)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (metrics.widthPixels - slotPx - marginPx).coerceAtLeast(marginPx)
            y = (metrics.heightPixels * 0.38f).toInt()
        }
        layoutParams = params
        isSnappedLeft = false

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
        }

        // Cute compact circular Cancel pill shown only while actively listening
        val cancelPill = FrameLayout(this).apply {
            visibility = View.GONE
            elevation = dp(8f).toFloat()
            setOnClickListener { onCancelTapped() }
        }
        val cancelText = TextView(this).apply {
            text = "×"
            textSize = 18f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            includeFontPadding = false
        }
        cancelPill.addView(
            cancelText,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        cancelPillView = cancelPill
        cancelIconView = cancelText

        // Bubble frame holding frosted ring + inner sky-blue circle + live coral dot
        val bFrame = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
            layoutParams = LinearLayout.LayoutParams(slotPx, slotPx)
        }
        bubbleFrame = bFrame

        val ring = FrameLayout(this).apply {
            val pad = dp(4f)
            setPadding(pad, pad, pad, pad)
            elevation = dp(10f).toFloat()
        }
        bFrame.addView(ring, FrameLayout.LayoutParams(bubblePx, bubblePx, Gravity.CENTER))
        outerRingView = ring

        val inner = FrameLayout(this)
        ring.addView(
            inner,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        innerCircleView = inner

        val mic = ImageView(this).apply {
            setImageResource(R.drawable.ic_stat_mic)
            setColorFilter(Color.WHITE)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        inner.addView(mic, FrameLayout.LayoutParams(dp(24f), dp(24f), Gravity.CENTER))
        iconView = mic

        val dot = View(this).apply {
            visibility = View.GONE
            elevation = dp(12f).toFloat()
        }
        bFrame.addView(
            dot,
            FrameLayout.LayoutParams(dotPx, dotPx, Gravity.TOP or Gravity.END).apply {
                topMargin = dp(4f)
                marginEnd = dp(4f)
            }
        )
        statusDotView = dot

        // Default right-snapped order: [× Cancel] [Bubble]
        val cancelLp = LinearLayout.LayoutParams(cancelPx, cancelPx).apply {
            marginEnd = dp(8f)
        }
        row.addView(cancelPill, cancelLp)
        row.addView(bFrame)

        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var isDragging = false

        bFrame.setOnTouchListener { _, event ->
            val currentParams = layoutParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnimator?.cancel()
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = currentParams.x
                    startY = currentParams.y
                    isDragging = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        isDragging = true
                    }
                    if (isDragging) {
                        val screenW = resources.displayMetrics.widthPixels
                        val screenH = resources.displayMetrics.heightPixels
                        val estWidth = row.width.takeIf { it > 0 } ?: slotPx
                        val estHeight = row.height.takeIf { it > 0 } ?: slotPx
                        val maxX = (screenW - estWidth).coerceAtLeast(0)
                        val maxY = (screenH - estHeight - dp(48f)).coerceAtLeast(dp(48f))
                        currentParams.x = (startX + dx).coerceIn(0, maxX)
                        currentParams.y = (startY + dy).coerceIn(dp(48f), maxY)
                        runCatching { wm.updateViewLayout(row, currentParams) }
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    if (!isDragging) {
                        onBubbleTapped()
                    } else {
                        snapToNearestEdge(row, currentParams)
                    }
                    true
                }

                MotionEvent.ACTION_CANCEL -> {
                    if (isDragging) {
                        snapToNearestEdge(row, currentParams)
                    }
                    true
                }

                else -> false
            }
        }

        rootRow = row
        applyVisualState(currentPhase)
        updateCancelPillVisibility()

        return runCatching {
            wm.addView(row, params)
            true
        }.getOrElse {
            rootRow = null
            false
        }
    }

    private fun updateCancelPillVisibility() {
        val row = rootRow ?: return
        val cancel = cancelPillView ?: return
        val bubble = bubbleFrame ?: return
        val params = layoutParams ?: return
        val wm = windowManager ?: return

        val shouldShowCancel = currentPhase == DictationPhase.LISTENING
        val wasShowingCancel = cancel.visibility == View.VISIBLE
        if (shouldShowCancel == wasShowingCancel) return

        val cancelOffsetPx = dp(CANCEL_SIZE_DP) + dp(8f)

        // Place cancel pill on the inward side facing screen center
        row.removeAllViews()
        if (isSnappedLeft) {
            row.addView(bubble)
            row.addView(
                cancel,
                LinearLayout.LayoutParams(dp(CANCEL_SIZE_DP), dp(CANCEL_SIZE_DP)).apply {
                    marginStart = dp(8f)
                }
            )
        } else {
            row.addView(
                cancel,
                LinearLayout.LayoutParams(dp(CANCEL_SIZE_DP), dp(CANCEL_SIZE_DP)).apply {
                    marginEnd = dp(8f)
                }
            )
            row.addView(bubble)
        }

        cancel.visibility = if (shouldShowCancel) View.VISIBLE else View.GONE
        if (!isSnappedLeft) {
            // Keep right-snapped bubble pinned cleanly in place as cancel pill appears/disappears
            params.x = if (shouldShowCancel) {
                (params.x - cancelOffsetPx).coerceAtLeast(dp(8f))
            } else {
                val maxRight = (resources.displayMetrics.widthPixels - dp(BUBBLE_SIZE_DP + 6f) - dp(12f)).coerceAtLeast(dp(12f))
                (params.x + cancelOffsetPx).coerceAtMost(maxRight)
            }
        }
        runCatching { wm.updateViewLayout(row, params) }
    }

    private fun updateBubbleVisibility() {
        val row = rootRow ?: return
        val isActiveSession = currentPhase == DictationPhase.LISTENING ||
            currentPhase == DictationPhase.PROCESSING
        val pkg = activePackage
        val isExcluded = pkg != null && currentSettings.excludedPackages.contains(pkg)

        val shouldBeVisible = when {
            isActiveSession -> true
            isExcluded -> false
            currentSettings.autoShowBubbleOnKeyboard && a11yConnected -> a11yShouldShow
            else -> true
        }

        val target = if (shouldBeVisible) View.VISIBLE else View.GONE
        if (row.visibility != target) {
            row.visibility = target
            layoutParams?.let { params ->
                runCatching { windowManager?.updateViewLayout(row, params) }
            }
        }
    }

    private fun snapToNearestEdge(view: View, params: WindowManager.LayoutParams) {
        val wm = windowManager ?: return
        val screenW = resources.displayMetrics.widthPixels
        val margin = dp(12f)
        val viewWidth = view.width.takeIf { it > 0 } ?: dp(BUBBLE_SIZE_DP + 6f)
        val center = params.x + viewWidth / 2
        isSnappedLeft = center < screenW / 2
        val targetX = if (isSnappedLeft) {
            margin
        } else {
            (screenW - viewWidth - margin).coerceAtLeast(margin)
        }

        snapAnimator?.cancel()
        snapAnimator = ValueAnimator.ofInt(params.x, targetX).apply {
            duration = 200L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                params.x = anim.animatedValue as Int
                runCatching { wm.updateViewLayout(view, params) }
            }
            start()
        }
    }

    private fun onCancelTapped() {
        val app = VaniFlowApp.from(this)
        app.controller.cancelDictation()
        if (currentSettings.hapticFeedback) {
            triggerSubtleVibrate()
        }
        Toast.makeText(this, "Cancelled", Toast.LENGTH_SHORT).show()
    }

    private fun onBubbleTapped() {
        val app = VaniFlowApp.from(this)
        if (!app.controller.hasMicPermission()) {
            Toast.makeText(this, "Grant microphone permission in VaniFlow", Toast.LENGTH_SHORT).show()
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            runCatching { startActivity(intent) }
            return
        }

        val settings = app.repository.settings.value
        val pkg = VaniFlowAccessibilityService.activePackageName.value
        val effectiveTone = if (settings.perAppAutoTone) {
            settings.appToneOverrides[pkg]
                ?: CommonApps.defaultToneForPackage(pkg)
                ?: settings.activeTone
        } else {
            settings.activeTone
        }

        app.controller.toggleDictation(
            source = "bubble",
            toneOverride = effectiveTone,
            onFinalText = { item ->
                val text = item.polishedText.trim()
                if (text.isNotEmpty()) {
                    if (settings.clipboardHistoryEnabled) {
                        app.repository.addClipboardItem(text)
                    }

                    val insertedDirectly = if (
                        settings.autoPasteViaAccessibility &&
                        VaniFlowAccessibilityService.isConnected.value
                    ) {
                        VaniFlowAccessibilityService.insertTextIntoActiveField(this, text)
                    } else {
                        false
                    }

                    if (insertedDirectly) {
                        if (settings.hapticFeedback) triggerSubtleVibrate()
                        Toast.makeText(this, "Inserted!", Toast.LENGTH_SHORT).show()
                    } else {
                        copyToClipboard(text)
                        if (settings.hapticFeedback) triggerSubtleVibrate()
                        val msg = if (settings.autoPasteViaAccessibility && VaniFlowAccessibilityService.isConnected.value) {
                            "Saved to clipboard — tap Paste"
                        } else {
                            val preview = if (text.length > 42) text.take(42) + "…" else text
                            "Copied: $preview"
                        }
                        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onError = { msg ->
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun applyVisualState(phase: DictationPhase) {
        val ring = outerRingView ?: return
        val inner = innerCircleView ?: return
        val icon = iconView ?: return
        val dot = statusDotView ?: return
        val cancelPill = cancelPillView
        val cancelIcon = cancelIconView

        val isDark = currentSettings.darkTheme
        val ringBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            when (phase) {
                DictationPhase.LISTENING -> {
                    setColor(if (isDark) Color.parseColor("#E6223859") else Color.parseColor("#FAFFFFFF"))
                    setStroke(dp(1.5f), Color.parseColor("#6BC0FF"))
                }
                DictationPhase.PROCESSING -> {
                    setColor(if (isDark) Color.parseColor("#E61C2E4A") else Color.parseColor("#F5FFFFFF"))
                    setStroke(dp(1.5f), Color.parseColor("#A3DCFF"))
                }
                DictationPhase.ERROR -> {
                    setColor(if (isDark) Color.parseColor("#E6241B29") else Color.parseColor("#FAFFFFFF"))
                    setStroke(dp(1.5f), Color.parseColor("#FF6B57"))
                }
                else -> {
                    setColor(if (isDark) Color.parseColor("#E01A2B44") else Color.parseColor("#F2FFFFFF"))
                    setStroke(
                        dp(1.2f),
                        if (isDark) Color.parseColor("#35527A") else Color.parseColor("#DCEBFF")
                    )
                }
            }
        }
        ring.background = ringBg

        val innerGradientColors = when (phase) {
            DictationPhase.LISTENING -> intArrayOf(
                Color.parseColor("#1D6FF2"),
                Color.parseColor("#4BC4FF")
            )
            DictationPhase.PROCESSING -> intArrayOf(
                Color.parseColor("#6DBBFF"),
                Color.parseColor("#A3DCFF")
            )
            DictationPhase.ERROR -> intArrayOf(
                Color.parseColor("#FF6B57"),
                Color.parseColor("#FF9385")
            )
            else -> if (isDark) {
                intArrayOf(
                    Color.parseColor("#2A78E4"),
                    Color.parseColor("#6EB8FF")
                )
            } else {
                intArrayOf(
                    Color.parseColor("#3A94FF"),
                    Color.parseColor("#7BC8FF")
                )
            }
        }
        inner.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            innerGradientColors
        ).apply {
            shape = GradientDrawable.OVAL
        }
        icon.setColorFilter(Color.WHITE)

        cancelPill?.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (isDark) Color.parseColor("#E61A2B44") else Color.parseColor("#F5FFFFFF"))
            setStroke(
                dp(1.2f),
                if (isDark) Color.parseColor("#35527A") else Color.parseColor("#DCEBFF")
            )
        }
        cancelIcon?.setTextColor(Color.parseColor("#FF6B57"))

        if (phase == DictationPhase.LISTENING || phase == DictationPhase.ERROR) {
            dot.visibility = View.VISIBLE
            dot.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#FF6B57"))
                setStroke(dp(1.8f), if (isDark) Color.parseColor("#0E1A2B") else Color.WHITE)
            }
        } else {
            dot.visibility = View.GONE
        }

        pulseAnimator?.cancel()
        pulseAnimator = null
        ring.scaleX = 1f
        ring.scaleY = 1f
        ring.alpha = 1f

        when (phase) {
            DictationPhase.LISTENING -> {
                pulseAnimator = ValueAnimator.ofFloat(1f, 1.07f).apply {
                    duration = 720L
                    repeatMode = ValueAnimator.REVERSE
                    repeatCount = ObjectAnimator.INFINITE
                    interpolator = AccelerateDecelerateInterpolator()
                    addUpdateListener { anim ->
                        val s = anim.animatedValue as Float
                        ring.scaleX = s
                        ring.scaleY = s
                    }
                    start()
                }
            }
            DictationPhase.PROCESSING -> {
                pulseAnimator = ValueAnimator.ofFloat(0.76f, 1f).apply {
                    duration = 620L
                    repeatMode = ValueAnimator.REVERSE
                    repeatCount = ObjectAnimator.INFINITE
                    interpolator = AccelerateDecelerateInterpolator()
                    addUpdateListener { anim ->
                        ring.alpha = anim.animatedValue as Float
                    }
                    start()
                }
            }
            else -> Unit
        }
    }

    private fun copyToClipboard(text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("VaniFlow Dictation", text))
    }

    private fun triggerSubtleVibrate() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (vibrator.hasVibrator()) {
                vibrator.vibrate(VibrationEffect.createOneShot(24L, 110))
            }
        }
    }

    private fun dp(value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics).toInt()

    companion object {
        private const val CHANNEL_ID = "vaniflow_bubble"
        private const val NOTIF_ID = 4201
        private const val BUBBLE_SIZE_DP = 58f
        private const val CANCEL_SIZE_DP = 36f
        private const val ACTION_STOP = "com.vaniflow.app.action.STOP_BUBBLE"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            val hasOverlay = Settings.canDrawOverlays(context)
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.RECORD_AUDIO
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!hasOverlay || !hasMic) return

            val intent = Intent(context, FloatingPillService::class.java)
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingPillService::class.java)
            runCatching {
                context.stopService(intent)
            }
        }
    }
}
