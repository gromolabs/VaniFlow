package com.vaniflow.app.ime

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.vaniflow.app.MainActivity
import com.vaniflow.app.VaniFlowApp
import com.vaniflow.app.data.ClipboardItem
import com.vaniflow.app.data.CommonApps
import com.vaniflow.app.data.DictationPhase
import com.vaniflow.app.data.DictationUiState
import com.vaniflow.app.data.EngineType
import com.vaniflow.app.data.SupportedLanguages
import com.vaniflow.app.data.ToneMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class VaniFlowImeService : InputMethodService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stateJob: Job? = null
    private var clipboardJob: Job? = null
    private val repeatHandler = Handler(Looper.getMainLooper())
    private var backspaceRunnable: Runnable? = null

    private var palette: ImePalette = LIGHT_SKY_GLASS
    private var selectedTone: ToneMode = ToneMode.NATURAL
    private var selectedLanguageCode: String = "en-IN"
    private var currentTargetPackage: String? = null
    private var lastCapturedClipboard: String = ""
    private var lastCommittedLength: Int = 0
    private var lastCommittedText: String = ""
    private var imeOwnsActiveSession: Boolean = false
    private var currentImeAction: Int = EditorInfo.IME_ACTION_NONE
    private var lastLatencyMs: Long? = null
    private var isClipboardOpen: Boolean = false

    private var rootLayout: LinearLayout? = null
    private var topHairline: View? = null
    private var engineBadgeView: TextView? = null
    private var clipTogglePill: TextView? = null
    private var langPillView: TextView? = null
    private var settingsIconView: ImageView? = null
    private val toneChipViews = mutableMapOf<ToneMode, TextView>()

    private var voiceAreaContainer: LinearLayout? = null
    private var statusDotView: View? = null
    private var statusTextView: TextView? = null
    private var statusStripView: LinearLayout? = null

    private var micPillContainer: FrameLayout? = null
    private var micIconBadge: FrameLayout? = null
    private var micIconView: ImageView? = null
    private var waveformView: WaveformBarView? = null
    private var micPulseAnimator: ValueAnimator? = null

    private var clipboardDrawer: LinearLayout? = null
    private var clipboardTitleView: TextView? = null
    private var clipboardClearBtn: TextView? = null
    private var clipboardBackBtn: TextView? = null
    private var clipboardListLayout: LinearLayout? = null

    private var globeKey: FrameLayout? = null
    private var undoKey: FrameLayout? = null
    private var undoLabel: TextView? = null
    private var spaceKey: FrameLayout? = null
    private var spaceLabel: TextView? = null
    private var commaKey: TextView? = null
    private var periodKey: TextView? = null
    private var backspaceKey: FrameLayout? = null
    private var enterKey: FrameLayout? = null
    private var enterLabel: TextView? = null

    private var latestUiState: DictationUiState = DictationUiState()
    private var latestClipboardItems: List<ClipboardItem> = emptyList()

    override fun onCreateInputView(): View {
        val app = VaniFlowApp.from(this)
        val settings = app.repository.settings.value
        palette = if (settings.darkTheme) DARK_SKY_NIGHT else LIGHT_SKY_GLASS
        selectedTone = settings.activeTone
        selectedLanguageCode = settings.languageCode
        return buildKeyboardView()
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val app = VaniFlowApp.from(this)
        val settings = app.repository.settings.value
        palette = if (settings.darkTheme) DARK_SKY_NIGHT else LIGHT_SKY_GLASS
        currentTargetPackage = info?.packageName
        selectedTone = if (settings.perAppAutoTone) {
            settings.appToneOverrides[currentTargetPackage]
                ?: CommonApps.defaultToneForPackage(currentTargetPackage)
                ?: settings.activeTone
        } else {
            settings.activeTone
        }
        selectedLanguageCode = settings.languageCode
        currentImeAction = resolveImeAction(info)
        isClipboardOpen = false

        if (settings.clipboardHistoryEnabled) {
            captureCurrentClipboardIntoVault()
        }

        applyThemeToViews()
        updateEnterKeyStyle()
        updateUndoKeyStyle()
        updateToneChipStyles()
        updateClipToggleStyle()
        updateEngineAndLangLabels()
        updateMiddlePanelVisibility()

        stateJob?.cancel()
        stateJob = scope.launch {
            app.controller.uiState.collect { uiState ->
                latestUiState = uiState
                renderUiState(uiState)
            }
        }

        clipboardJob?.cancel()
        clipboardJob = scope.launch {
            app.repository.clipboardItems.collect { items ->
                latestClipboardItems = items
                if (isClipboardOpen) {
                    renderClipboardItems(items)
                }
            }
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        stopBackspaceRepeat()
        stopMicPulse()
        stateJob?.cancel()
        stateJob = null
        clipboardJob?.cancel()
        clipboardJob = null
        val app = VaniFlowApp.from(this)
        if (imeOwnsActiveSession && app.controller.uiState.value.phase == DictationPhase.LISTENING) {
            app.controller.cancelDictation()
            imeOwnsActiveSession = false
        }
        super.onFinishInputView(finishingInput)
    }

    override fun onDestroy() {
        stopBackspaceRepeat()
        stopMicPulse()
        stateJob?.cancel()
        clipboardJob?.cancel()
        val app = VaniFlowApp.from(this)
        if (app.controller.uiState.value.phase == DictationPhase.LISTENING) {
            app.controller.cancelDictation()
        }
        scope.cancel()
        super.onDestroy()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildKeyboardView(): View {
        val baseBottomPad = dp(10f)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10f), 0, dp(10f), baseBottomPad)
        }
        rootLayout = root

        val hairline = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1f)
            ).apply { bottomMargin = dp(7f) }
        }
        topHairline = hairline
        root.addView(hairline)

        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val navBottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            v.setPadding(dp(10f), 0, dp(10f), baseBottomPad + navBottom)
            insets
        }

        // Row 1: Top toolbar (Engine badge | Tone chips | Clip vault | Language | Settings)
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(34f)
            ).apply { bottomMargin = dp(6f) }
        }

        val engineBadge = TextView(this).apply {
            textSize = 10.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(8f), dp(5f), dp(8f), dp(5f))
            maxLines = 1
            setOnClickListener { openMainApp() }
        }
        engineBadgeView = engineBadge
        topRow.addView(
            engineBadge,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(28f)).apply {
                marginEnd = dp(5f)
            }
        )

        val chipScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val chipRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        toneChipViews.clear()
        ToneMode.entries.forEach { tone ->
            val chip = TextView(this).apply {
                text = tone.shortLabel
                textSize = 11f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                gravity = Gravity.CENTER
                setPadding(dp(10f), dp(4f), dp(10f), dp(4f))
                maxLines = 1
                setOnClickListener {
                    selectedTone = tone
                    VaniFlowApp.from(this@VaniFlowImeService).repository.updateSettings {
                        it.copy(activeTone = tone)
                    }
                    updateToneChipStyles()
                }
            }
            toneChipViews[tone] = chip
            chipRow.addView(
                chip,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(28f)).apply {
                    marginEnd = dp(4f)
                }
            )
        }
        chipScroll.addView(chipRow)
        topRow.addView(chipScroll, LinearLayout.LayoutParams(0, dp(30f), 1f).apply { marginEnd = dp(5f) })

        val clipBtn = TextView(this).apply {
            text = "Clip"
            textSize = 10.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(9f), dp(5f), dp(9f), dp(5f))
            maxLines = 1
            setOnClickListener { toggleClipboardDrawer() }
        }
        clipTogglePill = clipBtn
        topRow.addView(
            clipBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(28f)).apply {
                marginEnd = dp(5f)
            }
        )

        val langPill = TextView(this).apply {
            textSize = 10.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(8f), dp(5f), dp(8f), dp(5f))
            maxLines = 1
            setOnClickListener { cycleLanguage() }
        }
        langPillView = langPill
        topRow.addView(
            langPill,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(28f)).apply {
                marginEnd = dp(4f)
            }
        )

        val settingsIcon = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER
            setPadding(dp(5f), dp(5f), dp(5f), dp(5f))
            contentDescription = "Open VaniFlow settings"
            setOnClickListener { openMainApp() }
        }
        settingsIconView = settingsIcon
        topRow.addView(settingsIcon, LinearLayout.LayoutParams(dp(28f), dp(28f)))
        root.addView(topRow)

        // Middle Area (136dp total including bottom margin) — Voice view OR inline Clipboard Vault drawer
        val voiceArea = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(136f)
            )
        }
        voiceAreaContainer = voiceArea

        val statusStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12f), dp(4f), dp(12f), dp(4f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(38f)
            ).apply { bottomMargin = dp(8f) }
        }
        statusStripView = statusStrip

        val statusDot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(7f), dp(7f)).apply { marginEnd = dp(8f) }
        }
        statusDotView = statusDot
        statusStrip.addView(statusDot)

        val statusText = TextView(this).apply {
            textSize = 12.5f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            text = "Tap mic & speak naturally"
        }
        statusTextView = statusText
        statusStrip.addView(statusText, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        voiceArea.addView(statusStrip)

        val micRowWrapper = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(82f)
            ).apply { bottomMargin = dp(8f) }
        }

        val micPill = FrameLayout(this).apply {
            elevation = dp(4f).toFloat()
            setOnClickListener { handleMicPillTap() }
        }
        micPillContainer = micPill

        val micContent = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(14f), 0, dp(18f), 0)
        }
        val micBadge = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44f), dp(44f)).apply { marginEnd = dp(14f) }
        }
        micIconBadge = micBadge

        val micIcon = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        micIconView = micIcon
        micBadge.addView(micIcon, FrameLayout.LayoutParams(dp(22f), dp(22f), Gravity.CENTER))
        micContent.addView(micBadge)

        val waveView = WaveformBarView(this)
        waveformView = waveView
        micContent.addView(waveView, LinearLayout.LayoutParams(0, dp(42f), 1f))
        micPill.addView(
            micContent,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        micRowWrapper.addView(
            micPill,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(68f), Gravity.CENTER).apply {
                marginStart = dp(12f)
                marginEnd = dp(12f)
            }
        )
        voiceArea.addView(micRowWrapper)
        root.addView(voiceArea)

        // Inline Unlimited Clipboard Vault drawer (matches exact 136dp height)
        val clipDrawer = buildClipboardDrawer()
        clipboardDrawer = clipDrawer
        root.addView(clipDrawer)

        // Row 4: Utility key row (Globe | Undo | Space | , | . | Backspace | Enter)
        val keyRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42f))
        }

        val globe = FrameLayout(this).apply { setOnClickListener { showKeyboardPicker() } }
        globe.addView(ImageView(this), FrameLayout.LayoutParams(dp(20f), dp(20f), Gravity.CENTER))
        globeKey = globe
        keyRow.addView(globe, keyLayoutParams(0.95f, 5f))

        val undo = FrameLayout(this).apply { setOnClickListener { performUndoLast() } }
        val undoTxt = TextView(this).apply {
            text = "Undo"
            textSize = 11.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
        }
        undoLabel = undoTxt
        undo.addView(undoTxt, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        undoKey = undo
        keyRow.addView(undo, keyLayoutParams(1.15f, 5f))

        val space = FrameLayout(this).apply { setOnClickListener { commitRaw(" ") } }
        val spaceTxt = TextView(this).apply {
            text = "space"
            textSize = 12f
            gravity = Gravity.CENTER
        }
        spaceLabel = spaceTxt
        space.addView(spaceTxt, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        spaceKey = space
        keyRow.addView(space, keyLayoutParams(2.25f, 5f))

        val comma = TextView(this).apply {
            text = ","
            textSize = 18f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            setOnClickListener { commitRaw(",") }
        }
        commaKey = comma
        keyRow.addView(comma, keyLayoutParams(0.75f, 5f))

        val period = TextView(this).apply {
            text = "."
            textSize = 18f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            setOnClickListener { commitRaw(".") }
        }
        periodKey = period
        keyRow.addView(period, keyLayoutParams(0.75f, 5f))

        val bs = FrameLayout(this).apply {
            setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.alpha = 0.72f
                        performBackspace()
                        startBackspaceRepeat()
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.alpha = 1f
                        stopBackspaceRepeat()
                        true
                    }
                    else -> false
                }
            }
        }
        bs.addView(ImageView(this), FrameLayout.LayoutParams(dp(20f), dp(20f), Gravity.CENTER))
        backspaceKey = bs
        keyRow.addView(bs, keyLayoutParams(1.05f, 5f))

        val enter = FrameLayout(this).apply { setOnClickListener { performEnterAction() } }
        val enterTxt = TextView(this).apply {
            text = "↵"
            textSize = 13f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            maxLines = 1
        }
        enterLabel = enterTxt
        enter.addView(enterTxt, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        enterKey = enter
        keyRow.addView(enter, keyLayoutParams(1.25f, 0f))

        root.addView(keyRow)

        applyThemeToViews()
        updateToneChipStyles()
        updateClipToggleStyle()
        updateEngineAndLangLabels()
        updateEnterKeyStyle()
        updateUndoKeyStyle()
        updateMiddlePanelVisibility()
        renderUiState(latestUiState)
        return root
    }

    private fun buildClipboardDrawer(): LinearLayout {
        val drawer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(136f)
            ).apply { bottomMargin = 0 }
            setPadding(0, 0, 0, dp(8f))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(28f)
            ).apply { bottomMargin = dp(5f) }
        }

        val title = TextView(this).apply {
            text = "Clipboard Vault"
            textSize = 12f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        clipboardTitleView = title
        header.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val clearBtn = TextView(this).apply {
            text = "Clear"
            textSize = 10.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            setPadding(dp(9f), dp(3f), dp(9f), dp(3f))
            setOnClickListener {
                VaniFlowApp.from(this@VaniFlowImeService).repository.clearUnpinnedClipboard()
            }
        }
        clipboardClearBtn = clearBtn
        header.addView(
            clearBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(24f)).apply {
                marginEnd = dp(6f)
            }
        )

        val backBtn = TextView(this).apply {
            text = "Back to Mic"
            textSize = 10.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(10f), dp(3f), dp(10f), dp(3f))
            setOnClickListener {
                isClipboardOpen = false
                updateClipToggleStyle()
                updateMiddlePanelVisibility()
            }
        }
        clipboardBackBtn = backBtn
        header.addView(backBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(24f)))
        drawer.addView(header)

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val listLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        clipboardListLayout = listLayout
        scroll.addView(listLayout)
        drawer.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        return drawer
    }

    private fun toggleClipboardDrawer() {
        isClipboardOpen = !isClipboardOpen
        if (isClipboardOpen) {
            val app = VaniFlowApp.from(this)
            if (app.repository.settings.value.clipboardHistoryEnabled) {
                captureCurrentClipboardIntoVault()
            }
            latestClipboardItems = app.repository.clipboardItems.value
            renderClipboardItems(latestClipboardItems)
        }
        updateClipToggleStyle()
        updateMiddlePanelVisibility()
    }

    private fun updateMiddlePanelVisibility() {
        voiceAreaContainer?.visibility = if (isClipboardOpen) View.GONE else View.VISIBLE
        clipboardDrawer?.visibility = if (isClipboardOpen) View.VISIBLE else View.GONE
    }

    private fun renderClipboardItems(items: List<ClipboardItem>) {
        val list = clipboardListLayout ?: return
        val p = palette
        val app = VaniFlowApp.from(this)
        list.removeAllViews()

        val sorted = items.sortedWith(
            compareByDescending<ClipboardItem> { it.pinned }
                .thenByDescending { it.timestampMs }
        )
        clipboardTitleView?.text = if (sorted.isEmpty()) "Clipboard Vault" else "Clipboard Vault (${sorted.size})"

        if (sorted.isEmpty()) {
            val empty = TextView(this).apply {
                text = "Copied text & voice dictations appear here automatically."
                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(p.mutedText)
                setPadding(dp(12f), dp(26f), dp(12f), dp(26f))
            }
            list.addView(empty, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            return
        }

        sorted.forEach { item ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10f), dp(6f), dp(6f), dp(6f))
                background = GradientDrawable().apply {
                    cornerRadius = dp(12f).toFloat()
                    setColor(p.keySurface)
                    setStroke(dp(1f), if (item.pinned) p.accentStart else p.keyBorder)
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(5f) }
            }

            if (item.pinned) {
                val pinDot = View(this).apply {
                    background = circleDrawable(p.accentStart)
                    layoutParams = LinearLayout.LayoutParams(dp(6f), dp(6f)).apply { marginEnd = dp(7f) }
                }
                row.addView(pinDot)
            }

            val textView = TextView(this).apply {
                text = item.text.replace('\n', ' ').trim()
                textSize = 12f
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(p.primaryText)
                setOnClickListener {
                    currentInputConnection?.commitText(item.text, 1)
                    lastCommittedText = item.text
                    lastCommittedLength = item.text.length
                    updateUndoKeyStyle()
                }
            }
            row.addView(
                textView,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(4f)
                }
            )

            val pinBtn = ImageView(this).apply {
                setImageDrawable(
                    SimpleVectorIcon(
                        SimpleVectorIcon.Kind.PIN,
                        if (item.pinned) p.accentStart else p.mutedText
                    )
                )
                setPadding(dp(6f), dp(6f), dp(6f), dp(6f))
                contentDescription = if (item.pinned) "Unpin" else "Pin"
                setOnClickListener { app.repository.togglePinClipboard(item.id) }
            }
            row.addView(pinBtn, LinearLayout.LayoutParams(dp(28f), dp(28f)))

            val deleteBtn = TextView(this).apply {
                text = "×"
                textSize = 16f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                gravity = Gravity.CENTER
                setTextColor(p.mutedText)
                contentDescription = "Delete"
                setOnClickListener { app.repository.deleteClipboardItem(item.id) }
            }
            row.addView(deleteBtn, LinearLayout.LayoutParams(dp(26f), dp(28f)))
            list.addView(row)
        }
    }

    private fun captureCurrentClipboardIntoVault() {
        runCatching {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
            if (!clipboard.hasPrimaryClip()) return
            val label = clipboard.primaryClipDescription?.label?.toString()
            if (label == "vaniflow_temp_insert") return
            val clipText = clipboard.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim().orEmpty()
            if (clipText.isNotEmpty() && clipText != lastCapturedClipboard) {
                lastCapturedClipboard = clipText
                VaniFlowApp.from(this).repository.addClipboardItem(clipText)
            }
        }
    }

    private fun handleMicPillTap() {
        val app = VaniFlowApp.from(this)
        if (!app.controller.hasMicPermission()) {
            statusTextView?.text = "Tap to grant mic permission in VaniFlow"
            openMainApp()
            return
        }

        val phase = app.controller.uiState.value.phase
        if (phase != DictationPhase.LISTENING && phase != DictationPhase.PROCESSING) {
            imeOwnsActiveSession = true
        }

        app.controller.toggleDictation(
            source = "ime",
            toneOverride = selectedTone,
            onFinalText = { item ->
                imeOwnsActiveSession = false
                lastLatencyMs = item.processingMs
                commitPolishedText(item.polishedText)
            },
            onError = { imeOwnsActiveSession = false }
        )
    }

    private fun commitPolishedText(polished: String) {
        val clean = polished.trim()
        if (clean.isEmpty()) return
        val ic = currentInputConnection ?: return

        val before = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
        val needsSpace = before.isNotEmpty() &&
            !before.last().isWhitespace() &&
            before.last() !in charArrayOf('(', '[', '{', '"', '\'', '\n')
        val payload = if (needsSpace) " $clean" else clean

        ic.commitText(payload, 1)
        lastCommittedLength = payload.length
        lastCommittedText = payload
        updateUndoKeyStyle()
    }

    private fun commitRaw(text: String) {
        currentInputConnection?.commitText(text, 1)
    }

    private fun performUndoLast() {
        val len = lastCommittedLength
        if (len <= 0) return
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(len, 0)?.toString().orEmpty()
        if (before == lastCommittedText) {
            ic.deleteSurroundingText(len, 0)
            statusTextView?.text = "Undid last dictation"
        } else {
            statusTextView?.text = "Text changed — undo cleared"
        }
        lastCommittedLength = 0
        lastCommittedText = ""
        updateUndoKeyStyle()
    }

    private fun performBackspace() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
        }
    }

    private fun startBackspaceRepeat() {
        stopBackspaceRepeat()
        val runnable = object : Runnable {
            override fun run() {
                performBackspace()
                repeatHandler.postDelayed(this, 55L)
            }
        }
        backspaceRunnable = runnable
        repeatHandler.postDelayed(runnable, 380L)
    }

    private fun stopBackspaceRepeat() {
        backspaceRunnable?.let { repeatHandler.removeCallbacks(it) }
        backspaceRunnable = null
    }

    private fun performEnterAction() {
        val ic = currentInputConnection ?: return
        if (currentImeAction != EditorInfo.IME_ACTION_NONE &&
            currentImeAction != EditorInfo.IME_ACTION_UNSPECIFIED
        ) {
            val handled = ic.performEditorAction(currentImeAction)
            if (!handled) {
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
            }
        } else {
            ic.commitText("\n", 1)
        }
    }

    private fun resolveImeAction(info: EditorInfo?): Int {
        if (info == null) return EditorInfo.IME_ACTION_NONE
        if ((info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) {
            return EditorInfo.IME_ACTION_NONE
        }
        return info.imeOptions and EditorInfo.IME_MASK_ACTION
    }

    private fun cycleLanguage() {
        val list = SupportedLanguages.ALL
        val currentIdx = list.indexOfFirst { it.code == selectedLanguageCode }.takeIf { it >= 0 } ?: 0
        val next = list[(currentIdx + 1) % list.size]
        selectedLanguageCode = next.code
        VaniFlowApp.from(this).repository.updateSettings { it.copy(languageCode = next.code) }
        updateEngineAndLangLabels()
        statusTextView?.text = "Language: ${next.label}"
    }

    private fun showKeyboardPicker() {
        runCatching {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
        }
    }

    private fun openMainApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        runCatching { startActivity(intent) }
    }

    private fun renderUiState(state: DictationUiState) {
        val p = palette
        val dot = statusDotView ?: return
        val status = statusTextView ?: return
        val micPill = micPillContainer ?: return
        val micBadge = micIconBadge ?: return
        val micIcon = micIconView ?: return
        val wave = waveformView ?: return

        val hasMic = VaniFlowApp.from(this).controller.hasMicPermission()
        stopMicPulse()

        when (state.phase) {
            DictationPhase.LISTENING -> {
                dot.background = circleDrawable(Color.parseColor("#FF6B57"))
                status.text = state.interimText.ifBlank { "Listening… speak naturally" }
                status.setTextColor(p.primaryText)

                micPill.background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor("#1F74F0"), Color.parseColor("#59C0FF"))
                ).apply {
                    cornerRadius = dp(34f).toFloat()
                    setStroke(dp(1.5f), Color.parseColor("#B5E4FF"))
                }
                micBadge.background = circleDrawable(Color.parseColor("#33FFFFFF"))
                micIcon.setImageDrawable(SimpleVectorIcon(SimpleVectorIcon.Kind.STOP, Color.WHITE))
                wave.setBarColors(Color.WHITE, Color.parseColor("#D8F0FF"))
                wave.updateAmplitudes(state.waveformHistory, isActive = true)
            }

            DictationPhase.PROCESSING -> {
                dot.background = circleDrawable(p.accentStart)
                status.text = state.interimText.ifBlank { "Polishing…" }
                status.setTextColor(p.primaryText)

                micPill.background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor("#6DBBFF"), Color.parseColor("#A3DCFF"))
                ).apply {
                    cornerRadius = dp(34f).toFloat()
                    setStroke(dp(1.5f), Color.WHITE)
                }
                micBadge.background = circleDrawable(Color.parseColor("#38FFFFFF"))
                micIcon.setImageDrawable(SimpleVectorIcon(SimpleVectorIcon.Kind.MIC, Color.WHITE))
                wave.setBarColors(Color.WHITE, Color.parseColor("#E3F4FF"))
                wave.updateAmplitudes(state.waveformHistory, isActive = true)
                startMicPulse(micPill)
            }

            DictationPhase.ERROR -> {
                dot.background = circleDrawable(Color.parseColor("#FF6B57"))
                status.text = state.errorMessage ?: "Couldn't catch that — tap mic"
                status.setTextColor(Color.parseColor("#D84A3A"))
                applyIdleMicAppearance(micPill, micBadge, micIcon, wave, state)
            }

            else -> {
                if (!hasMic) {
                    dot.background = circleDrawable(Color.parseColor("#FF6B57"))
                    status.text = "Tap mic to grant microphone permission"
                    status.setTextColor(p.mutedText)
                } else {
                    dot.background = circleDrawable(p.accentStart)
                    val latency = lastLatencyMs ?: state.lastResult?.processingMs
                    status.text = when {
                        state.statusNote != null -> state.statusNote
                        latency != null && latency > 0L -> "$latency ms • Ready"
                        else -> "Tap mic & speak naturally"
                    }
                    status.setTextColor(p.mutedText)
                }
                applyIdleMicAppearance(micPill, micBadge, micIcon, wave, state)
            }
        }
    }

    private fun applyIdleMicAppearance(
        micPill: FrameLayout,
        micBadge: FrameLayout,
        micIcon: ImageView,
        wave: WaveformBarView,
        state: DictationUiState
    ) {
        val p = palette
        if (p.isDark) {
            micPill.background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#1D3250"), Color.parseColor("#172840"))
            ).apply {
                cornerRadius = dp(34f).toFloat()
                setStroke(dp(1.2f), Color.parseColor("#355680"))
            }
            micBadge.background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#2A78E4"), Color.parseColor("#6EB8FF"))
            ).apply { shape = GradientDrawable.OVAL }
            wave.setBarColors(Color.parseColor("#6EB8FF"), Color.parseColor("#A7D6FF"))
        } else {
            micPill.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#F7FFFFFF"), Color.parseColor("#E6F2FF"))
            ).apply {
                cornerRadius = dp(34f).toFloat()
                setStroke(dp(1.4f), Color.WHITE)
            }
            micBadge.background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#2F87FF"), Color.parseColor("#66BDFF"))
            ).apply { shape = GradientDrawable.OVAL }
            wave.setBarColors(Color.parseColor("#3B93FF"), Color.parseColor("#82CFFF"))
        }
        micIcon.setImageDrawable(SimpleVectorIcon(SimpleVectorIcon.Kind.MIC, Color.WHITE))
        wave.updateAmplitudes(state.waveformHistory, isActive = false)
    }

    private fun startMicPulse(target: View) {
        stopMicPulse()
        micPulseAnimator = ValueAnimator.ofFloat(0.76f, 1f).apply {
            duration = 620L
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { anim -> target.alpha = anim.animatedValue as Float }
            start()
        }
    }

    private fun stopMicPulse() {
        micPulseAnimator?.cancel()
        micPulseAnimator = null
        micPillContainer?.alpha = 1f
    }

    private fun applyThemeToViews() {
        val p = palette
        rootLayout?.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(p.bgTop, p.bgBottom)
        )
        topHairline?.setBackgroundColor(p.topHairline)
        statusStripView?.background = GradientDrawable().apply {
            cornerRadius = dp(14f).toFloat()
            setColor(p.statusSurface)
            setStroke(dp(1f), p.keyBorder)
        }
        statusTextView?.setTextColor(p.mutedText)
        clipboardTitleView?.setTextColor(p.primaryText)
        clipboardClearBtn?.apply {
            setTextColor(p.mutedText)
            background = keyDrawable(12f)
        }
        clipboardBackBtn?.apply {
            setTextColor(Color.WHITE)
            background = accentDrawable(12f)
        }
        langPillView?.apply {
            setTextColor(p.primaryText)
            background = keyDrawable(14f)
        }
        settingsIconView?.apply {
            setImageDrawable(SimpleVectorIcon(SimpleVectorIcon.Kind.GEAR, p.mutedText))
            background = keyDrawable(14f)
        }
        globeKey?.apply {
            background = keyDrawable(14f)
            (getChildAt(0) as? ImageView)?.setImageDrawable(SimpleVectorIcon(SimpleVectorIcon.Kind.GLOBE, p.primaryText))
        }
        spaceKey?.background = keyDrawable(14f)
        spaceLabel?.setTextColor(p.mutedText)
        commaKey?.apply { setTextColor(p.primaryText); background = keyDrawable(14f) }
        periodKey?.apply { setTextColor(p.primaryText); background = keyDrawable(14f) }
        backspaceKey?.apply {
            background = keyDrawable(14f)
            (getChildAt(0) as? ImageView)?.setImageDrawable(SimpleVectorIcon(SimpleVectorIcon.Kind.BACKSPACE, p.primaryText))
        }
        if (isClipboardOpen) {
            renderClipboardItems(latestClipboardItems)
        }
    }

    private fun updateToneChipStyles() {
        val p = palette
        toneChipViews.forEach { (tone, view) ->
            if (tone == selectedTone) {
                view.setTextColor(Color.WHITE)
                view.background = accentDrawable(14f)
            } else {
                view.setTextColor(p.mutedText)
                view.background = keyDrawable(14f)
            }
        }
    }

    private fun updateClipToggleStyle() {
        val p = palette
        clipTogglePill?.apply {
            if (isClipboardOpen) {
                setTextColor(Color.WHITE)
                background = accentDrawable(14f)
            } else {
                setTextColor(p.primaryText)
                background = keyDrawable(14f)
            }
        }
    }

    private fun updateEngineAndLangLabels() {
        val settings = VaniFlowApp.from(this).repository.settings.value
        val badgeText = when (settings.engineType) {
            EngineType.ON_DEVICE -> "OFFLINE"
            EngineType.GROQ_TURBO -> if (settings.groqApiKey.isBlank()) "LOCAL" else "TURBO"
            EngineType.CUSTOM_OPENAI -> if (settings.customBaseUrl.isBlank()) "LOCAL" else "PRO"
        }
        engineBadgeView?.apply {
            text = badgeText
            setTextColor(Color.WHITE)
            background = accentDrawable(14f)
        }
        langPillView?.text = SupportedLanguages.byCode(selectedLanguageCode).shortLabel
    }

    private fun updateUndoKeyStyle() {
        val p = palette
        val enabled = lastCommittedLength > 0
        undoKey?.apply {
            isEnabled = enabled
            background = keyDrawable(14f)
            alpha = if (enabled) 1f else 0.55f
        }
        undoLabel?.setTextColor(if (enabled) p.accentStart else p.mutedText)
    }

    private fun updateEnterKeyStyle() {
        val p = palette
        val label = when (currentImeAction) {
            EditorInfo.IME_ACTION_SEND -> "Send"
            EditorInfo.IME_ACTION_SEARCH -> "Search"
            EditorInfo.IME_ACTION_GO -> "Go"
            EditorInfo.IME_ACTION_NEXT -> "Next"
            EditorInfo.IME_ACTION_DONE -> "Done"
            else -> "↵"
        }
        val highlighted = currentImeAction in listOf(
            EditorInfo.IME_ACTION_SEND,
            EditorInfo.IME_ACTION_SEARCH,
            EditorInfo.IME_ACTION_GO,
            EditorInfo.IME_ACTION_DONE
        )
        enterLabel?.apply {
            text = label
            setTextColor(if (highlighted) Color.WHITE else p.primaryText)
        }
        enterKey?.background = if (highlighted) accentDrawable(14f) else keyDrawable(14f)
    }

    private fun accentDrawable(radiusDp: Float): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        intArrayOf(palette.accentStart, palette.accentEnd)
    ).apply { cornerRadius = dp(radiusDp).toFloat() }

    private fun keyDrawable(radiusDp: Float): GradientDrawable = GradientDrawable().apply {
        cornerRadius = dp(radiusDp).toFloat()
        setColor(palette.keySurface)
        setStroke(dp(1f), palette.keyBorder)
    }

    private fun circleDrawable(color: Int): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
    }

    private fun keyLayoutParams(weight: Float, endMargin: Float): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, weight).apply {
            marginEnd = dp(endMargin)
        }

    private fun dp(value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics).toInt()

    private data class ImePalette(
        val isDark: Boolean,
        val bgTop: Int,
        val bgBottom: Int,
        val topHairline: Int,
        val statusSurface: Int,
        val keySurface: Int,
        val keyBorder: Int,
        val primaryText: Int,
        val mutedText: Int,
        val accentStart: Int,
        val accentEnd: Int
    )

    companion object {
        private val LIGHT_SKY_GLASS = ImePalette(
            isDark = false,
            bgTop = Color.parseColor("#E8F3FF"),
            bgBottom = Color.parseColor("#F7FBFF"),
            topHairline = Color.parseColor("#FFFFFF"),
            statusSurface = Color.parseColor("#CCFFFFFF"),
            keySurface = Color.parseColor("#D9FFFFFF"),
            keyBorder = Color.parseColor("#DCEBFF"),
            primaryText = Color.parseColor("#0E2239"),
            mutedText = Color.parseColor("#627D98"),
            accentStart = Color.parseColor("#3B93FF"),
            accentEnd = Color.parseColor("#6BC0FF")
        )

        private val DARK_SKY_NIGHT = ImePalette(
            isDark = true,
            bgTop = Color.parseColor("#0E1A2B"),
            bgBottom = Color.parseColor("#122136"),
            topHairline = Color.parseColor("#284061"),
            statusSurface = Color.parseColor("#CC16253A"),
            keySurface = Color.parseColor("#D91A2B44"),
            keyBorder = Color.parseColor("#2A4263"),
            primaryText = Color.parseColor("#F2F7FF"),
            mutedText = Color.parseColor("#8CA7C9"),
            accentStart = Color.parseColor("#3A8DF5"),
            accentEnd = Color.parseColor("#6EB8FF")
        )
    }

    private class WaveformBarView(context: Context) : View(context) {
        private val barCount = 20
        private val targetLevels = FloatArray(barCount) { 0.22f }
        private val drawnLevels = FloatArray(barCount) { 0.22f }
        private val barRect = RectF()
        private var startColor: Int = Color.parseColor("#3B93FF")
        private var endColor: Int = Color.parseColor("#82CFFF")
        private var active: Boolean = false
        private var lastWidth: Int = 0
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        fun setBarColors(start: Int, end: Int) {
            if (startColor != start || endColor != end) {
                startColor = start
                endColor = end
                lastWidth = 0
                invalidate()
            }
        }

        fun updateAmplitudes(history: List<Float>, isActive: Boolean) {
            active = isActive
            if (!isActive || history.isEmpty()) {
                for (i in 0 until barCount) {
                    targetLevels[i] = when (i) {
                        0, 19 -> 0.18f
                        1, 18 -> 0.26f
                        2, 17 -> 0.34f
                        5, 14 -> 0.50f
                        9, 10 -> 0.62f
                        else -> 0.38f
                    }
                }
            } else {
                val tailStart = (history.size - barCount).coerceAtLeast(0)
                for (i in 0 until barCount) {
                    val srcIdx = (tailStart + i).coerceIn(0, history.lastIndex)
                    val envelope = 0.65f + 0.35f * sin(Math.PI * (i + 0.5) / barCount).toFloat()
                    targetLevels[i] = (history[srcIdx] * envelope).coerceIn(0.14f, 1f)
                }
            }
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            if (lastWidth != width) {
                lastWidth = width
                paint.shader = LinearGradient(0f, 0f, w, 0f, startColor, endColor, Shader.TileMode.CLAMP)
            }
            val gap = w / (barCount * 2.15f)
            val barWidth = ((w - gap * (barCount - 1)) / barCount).coerceAtLeast(3f)
            val totalUsed = barWidth * barCount + gap * (barCount - 1)
            var x = (w - totalUsed) / 2f
            val centerY = h / 2f
            val radius = barWidth / 2f
            var needsMoreFrames = false
            for (i in 0 until barCount) {
                val diff = targetLevels[i] - drawnLevels[i]
                if (abs(diff) > 0.01f) {
                    drawnLevels[i] += diff * if (active) 0.45f else 0.25f
                    needsMoreFrames = true
                } else {
                    drawnLevels[i] = targetLevels[i]
                }
                val barH = (h * drawnLevels[i]).coerceAtLeast(barWidth * 1.4f)
                barRect.set(x, centerY - barH / 2f, x + barWidth, centerY + barH / 2f)
                canvas.drawRoundRect(barRect, radius, radius, paint)
                x += barWidth + gap
            }
            if (needsMoreFrames) postInvalidateOnAnimation()
        }
    }

    private class SimpleVectorIcon(private val kind: Kind, color: Int) : Drawable() {
        enum class Kind { MIC, STOP, GEAR, GLOBE, BACKSPACE, PIN }

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            val size = minOf(b.width(), b.height()).toFloat()
            if (size <= 0f) return
            val cx = b.exactCenterX()
            val cy = b.exactCenterY()
            val u = size / 24f
            strokePaint.strokeWidth = 2f * u

            when (kind) {
                Kind.MIC -> {
                    canvas.drawRoundRect(RectF(cx - 3.2f * u, cy - 9f * u, cx + 3.2f * u, cy + 2f * u), 3.2f * u, 3.2f * u, fillPaint)
                    canvas.drawArc(RectF(cx - 6.2f * u, cy - 4.2f * u, cx + 6.2f * u, cy + 5.2f * u), 0f, 180f, false, strokePaint)
                    canvas.drawLine(cx, cy + 5.2f * u, cx, cy + 9f * u, strokePaint)
                    canvas.drawLine(cx - 3.6f * u, cy + 9f * u, cx + 3.6f * u, cy + 9f * u, strokePaint)
                }
                Kind.STOP -> {
                    canvas.drawRoundRect(RectF(cx - 5.5f * u, cy - 5.5f * u, cx + 5.5f * u, cy + 5.5f * u), 2.6f * u, 2.6f * u, fillPaint)
                }
                Kind.GEAR -> {
                    canvas.drawCircle(cx, cy, 3.6f * u, strokePaint)
                    canvas.drawCircle(cx, cy, 6.8f * u, strokePaint)
                    for (i in 0 until 8) {
                        val angle = Math.toRadians(i * 45.0)
                        canvas.drawLine(
                            cx + (cos(angle) * 6.8f * u).toFloat(),
                            cy + (sin(angle) * 6.8f * u).toFloat(),
                            cx + (cos(angle) * 9.2f * u).toFloat(),
                            cy + (sin(angle) * 9.2f * u).toFloat(),
                            strokePaint
                        )
                    }
                }
                Kind.GLOBE -> {
                    val r = 8.4f * u
                    canvas.drawCircle(cx, cy, r, strokePaint)
                    canvas.drawOval(RectF(cx - 4.2f * u, cy - r, cx + 4.2f * u, cy + r), strokePaint)
                    canvas.drawLine(cx - r, cy, cx + r, cy, strokePaint)
                }
                Kind.BACKSPACE -> {
                    val path = Path().apply {
                        moveTo(cx - 9f * u, cy)
                        lineTo(cx - 4.2f * u, cy - 5.6f * u)
                        lineTo(cx + 8.5f * u, cy - 5.6f * u)
                        lineTo(cx + 8.5f * u, cy + 5.6f * u)
                        lineTo(cx - 4.2f * u, cy + 5.6f * u)
                        close()
                    }
                    canvas.drawPath(path, strokePaint)
                    canvas.drawLine(cx - 0.5f * u, cy - 2.4f * u, cx + 4.3f * u, cy + 2.4f * u, strokePaint)
                    canvas.drawLine(cx + 4.3f * u, cy - 2.4f * u, cx - 0.5f * u, cy + 2.4f * u, strokePaint)
                }
                Kind.PIN -> {
                    val head = Path().apply {
                        moveTo(cx - 4.5f * u, cy - 8f * u)
                        lineTo(cx + 4.5f * u, cy - 8f * u)
                        lineTo(cx + 3f * u, cy - 2f * u)
                        lineTo(cx + 6f * u, cy + 1.5f * u)
                        lineTo(cx - 6f * u, cy + 1.5f * u)
                        lineTo(cx - 3f * u, cy - 2f * u)
                        close()
                    }
                    canvas.drawPath(head, strokePaint)
                    canvas.drawLine(cx, cy + 1.5f * u, cx, cy + 8.5f * u, strokePaint)
                }
            }
        }

        override fun setAlpha(alpha: Int) {
            fillPaint.alpha = alpha
            strokePaint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            fillPaint.colorFilter = colorFilter
            strokePaint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
