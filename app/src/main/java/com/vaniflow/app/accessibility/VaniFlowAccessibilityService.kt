package com.vaniflow.app.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.vaniflow.app.VaniFlowApp
import com.vaniflow.app.overlay.FloatingPillService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class VaniFlowAccessibilityService : AccessibilityService() {

    private var serviceScope: CoroutineScope? = null
    private var excludedPackages: Set<String> = emptySet()

    override fun onServiceConnected() {
        super.onServiceConnected()
        liveInstance = this
        _isConnected.value = true

        val app = VaniFlowApp.from(this)
        val initialSettings = app.repository.settings.value
        excludedPackages = initialSettings.excludedPackages

        serviceScope?.cancel()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        serviceScope = scope
        scope.launch {
            app.repository.settings.collect { settings ->
                excludedPackages = settings.excludedPackages
                recomputeShouldShowBubble()
            }
        }

        inspectWindowState(event = null)

        if (initialSettings.floatingPillEnabled &&
            initialSettings.autoShowBubbleOnKeyboard &&
            !FloatingPillService.isRunning.value
        ) {
            FloatingPillService.start(this)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        inspectWindowState(event)
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        teardown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        teardown()
        super.onDestroy()
    }

    private fun teardown() {
        serviceScope?.cancel()
        serviceScope = null
        if (liveInstance === this) {
            liveInstance = null
        }
        _isConnected.value = false
        _activePackageName.value = null
        _isKeyboardVisible.value = false
        _isEditableFocused.value = false
        _isPasswordField.value = false
        _shouldShowBubble.value = false
    }

    private fun inspectWindowState(event: AccessibilityEvent?) {
        val defaultImePkg = runCatching {
            Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
                ?.substringBefore('/')
        }.getOrNull()

        var imeVisible = false
        var activeAppPkg: String? = null

        runCatching {
            val windowList = windows
            if (windowList != null) {
                for (win in windowList) {
                    when (win.type) {
                        AccessibilityWindowInfo.TYPE_INPUT_METHOD -> {
                            imeVisible = true
                        }
                        AccessibilityWindowInfo.TYPE_APPLICATION -> {
                            if (win.isActive || win.isFocused || activeAppPkg == null) {
                                val root = win.root
                                try {
                                    val pkg = root?.packageName?.toString()
                                    if (!pkg.isNullOrBlank() &&
                                        pkg != SYSTEM_UI_PACKAGE &&
                                        pkg != defaultImePkg
                                    ) {
                                        if (win.isActive || win.isFocused) {
                                            activeAppPkg = pkg
                                        } else if (activeAppPkg == null) {
                                            activeAppPkg = pkg
                                        }
                                    }
                                } finally {
                                    recycleSafely(root)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (activeAppPkg == null) {
            val rootPkg = runCatching {
                val root = rootInActiveWindow
                try {
                    root?.packageName?.toString()
                } finally {
                    recycleSafely(root)
                }
            }.getOrNull()
            if (!rootPkg.isNullOrBlank() && rootPkg != SYSTEM_UI_PACKAGE && rootPkg != defaultImePkg) {
                activeAppPkg = rootPkg
            }
        }

        if (activeAppPkg == null) {
            val eventPkg = event?.packageName?.toString()
            if (!eventPkg.isNullOrBlank() && eventPkg != SYSTEM_UI_PACKAGE && eventPkg != defaultImePkg) {
                activeAppPkg = eventPkg
            }
        }

        if (!activeAppPkg.isNullOrBlank()) {
            _activePackageName.value = activeAppPkg
        }
        _isKeyboardVisible.value = imeVisible

        var editable = false
        var password = false
        val focusedNode = findFocusedInputNode()
        if (focusedNode != null) {
            try {
                editable = focusedNode.isEditable
                password = focusedNode.isPassword || isPasswordInputType(focusedNode.inputType)
            } finally {
                recycleSafely(focusedNode)
            }
        }
        _isEditableFocused.value = editable
        _isPasswordField.value = password

        recomputeShouldShowBubble()
    }

    private fun recomputeShouldShowBubble() {
        val pkg = _activePackageName.value
        val isExcluded = pkg != null && excludedPackages.contains(pkg)
        _shouldShowBubble.value = !_isPasswordField.value &&
            !isExcluded &&
            (_isKeyboardVisible.value || _isEditableFocused.value)
    }

    private fun findFocusedInputNode(): AccessibilityNodeInfo? {
        val direct = runCatching { findFocus(AccessibilityNodeInfo.FOCUS_INPUT) }.getOrNull()
        if (direct != null) return direct

        val root = runCatching { rootInActiveWindow }.getOrNull() ?: return null
        return try {
            runCatching { root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) }.getOrNull()
        } finally {
            recycleSafely(root)
        }
    }

    private fun performDirectInsert(context: Context, text: String): Boolean {
        val node = findFocusedInputNode() ?: return false
        try {
            if (node.isPassword || isPasswordInputType(node.inputType)) {
                return false
            }

            // Strategy A: ACTION_SET_TEXT preserving surrounding content & cursor position
            val supportsSetText = node.actionList.any {
                it.id == AccessibilityNodeInfo.ACTION_SET_TEXT
            }
            if (node.isEditable && supportsSetText) {
                val existing = if (node.isShowingHintText) {
                    ""
                } else {
                    node.text?.toString().orEmpty()
                }
                val selStart = node.textSelectionStart
                val selEnd = node.textSelectionEnd

                val (newText, newCursor) = computeMergedText(existing, selStart, selEnd, text)
                val setArgs = Bundle().apply {
                    putCharSequence(
                        AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                        newText
                    )
                }
                val didSetText = runCatching {
                    node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, setArgs)
                }.getOrDefault(false)

                if (didSetText) {
                    val selArgs = Bundle().apply {
                        putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, newCursor)
                        putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, newCursor)
                    }
                    runCatching {
                        node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, selArgs)
                    }
                    return true
                }
            }

            // Strategy B: Temporary clipboard + ACTION_PASTE with safe restore after 220ms
            return pasteWithClipboardRestore(context, node, text)
        } finally {
            recycleSafely(node)
        }
    }

    private fun pasteWithClipboardRestore(
        context: Context,
        node: AccessibilityNodeInfo,
        text: String
    ): Boolean {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return false

        val previousClip: ClipData? = runCatching {
            if (clipboard.hasPrimaryClip()) clipboard.primaryClip else null
        }.getOrNull()

        val tempLabel = TEMP_PASTE_LABEL
        val setOk = runCatching {
            clipboard.setPrimaryClip(ClipData.newPlainText(tempLabel, text))
            true
        }.getOrDefault(false)
        if (!setOk) return false

        val pasted = runCatching {
            node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        }.getOrDefault(false)

        if (!pasted) {
            restoreClipboardSafely(clipboard, previousClip, tempLabel)
            return false
        }

        mainHandler.postDelayed({
            restoreClipboardSafely(clipboard, previousClip, tempLabel)
        }, PASTE_RESTORE_DELAY_MS)
        return true
    }

    private fun restoreClipboardSafely(
        clipboard: ClipboardManager,
        previousClip: ClipData?,
        expectedTempLabel: String
    ) {
        runCatching {
            val currentLabel = clipboard.primaryClipDescription?.label?.toString()
            if (currentLabel != expectedTempLabel) return
            if (previousClip != null) {
                clipboard.setPrimaryClip(previousClip)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                clipboard.clearPrimaryClip()
            }
        }
    }

    companion object {
        private const val SYSTEM_UI_PACKAGE = "com.android.systemui"
        private const val TEMP_PASTE_LABEL = "vaniflow_temp_insert"
        private const val PASTE_RESTORE_DELAY_MS = 220L

        private val mainHandler = Handler(Looper.getMainLooper())
        @Volatile private var liveInstance: VaniFlowAccessibilityService? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _activePackageName = MutableStateFlow<String?>(null)
        val activePackageName: StateFlow<String?> = _activePackageName.asStateFlow()

        private val _isKeyboardVisible = MutableStateFlow(false)
        val isKeyboardVisible: StateFlow<Boolean> = _isKeyboardVisible.asStateFlow()

        private val _isEditableFocused = MutableStateFlow(false)
        val isEditableFocused: StateFlow<Boolean> = _isEditableFocused.asStateFlow()

        private val _isPasswordField = MutableStateFlow(false)
        val isPasswordField: StateFlow<Boolean> = _isPasswordField.asStateFlow()

        private val _shouldShowBubble = MutableStateFlow(false)
        val shouldShowBubble: StateFlow<Boolean> = _shouldShowBubble.asStateFlow()

        fun insertTextIntoActiveField(context: Context, text: String): Boolean {
            if (text.isEmpty() || _isPasswordField.value) return false
            val service = liveInstance ?: return false
            return runCatching {
                service.performDirectInsert(context, text)
            }.getOrDefault(false)
        }

        private fun computeMergedText(
            existing: String,
            selStart: Int,
            selEnd: Int,
            rawInsert: String
        ): Pair<String, Int> {
            val cleanInsert = rawInsert.trim()
            if (cleanInsert.isEmpty()) return existing to existing.length

            if (selStart in 0..existing.length && selEnd in 0..existing.length) {
                val start = minOf(selStart, selEnd)
                val end = maxOf(selStart, selEnd)
                val needsLeadingSpace = start > 0 &&
                    needsSpaceBetween(existing[start - 1], cleanInsert.first())
                val piece = if (needsLeadingSpace) " $cleanInsert" else cleanInsert
                val merged = existing.substring(0, start) + piece + existing.substring(end)
                return merged to (start + piece.length)
            }

            val needsLeadingSpace = existing.isNotEmpty() &&
                needsSpaceBetween(existing.last(), cleanInsert.first())
            val piece = if (needsLeadingSpace) " $cleanInsert" else cleanInsert
            val merged = existing + piece
            return merged to merged.length
        }

        private fun needsSpaceBetween(prev: Char, next: Char): Boolean {
            if (prev.isWhitespace() || next.isWhitespace()) return false
            if (prev in charArrayOf('(', '[', '{', '"', '\'', '\n', '/')) return false
            if (next in charArrayOf('.', ',', '!', '?', ';', ':', ')', ']', '}')) return false
            return true
        }

        private fun isPasswordInputType(inputType: Int): Boolean {
            if (inputType == 0) return false
            val inputClass = inputType and InputType.TYPE_MASK_CLASS
            val variation = inputType and InputType.TYPE_MASK_VARIATION
            return when (inputClass) {
                InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
                else -> false
            }
        }

        private fun recycleSafely(node: AccessibilityNodeInfo?) {
            if (node == null) return
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                @Suppress("DEPRECATION")
                runCatching { node.recycle() }
            }
        }
    }
}
