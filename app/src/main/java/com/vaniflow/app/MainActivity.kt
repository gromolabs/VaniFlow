package com.vaniflow.app

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import com.vaniflow.app.accessibility.VaniFlowAccessibilityService
import com.vaniflow.app.overlay.FloatingPillService
import com.vaniflow.app.ui.VaniFlowRoot
import java.io.File

class MainActivity : ComponentActivity() {

    private var hasMicPermission by mutableStateOf(false)
    private var hasOverlayPermission by mutableStateOf(false)
    private var isImeEnabled by mutableStateOf(false)
    private var isImeSelected by mutableStateOf(false)
    private var isAccessibilityEnabled by mutableStateOf(false)
    private var incomingProcessText by mutableStateOf<String?>(null)
    private var pendingStartBubbleAfterPermission by mutableStateOf(false)

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        refreshSystemStates()
        if (granted && pendingStartBubbleAfterPermission) {
            pendingStartBubbleAfterPermission = false
            toggleFloatingPill(true)
        } else {
            pendingStartBubbleAfterPermission = false
            if (!granted) {
                Toast.makeText(this, "Microphone permission is needed to dictate", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        // Notification permission enhances bubble controls on Android 13+; non-blocking
    }

    private val overlaySettingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        refreshSystemStates()
        if (hasOverlayPermission && pendingStartBubbleAfterPermission) {
            pendingStartBubbleAfterPermission = false
            toggleFloatingPill(true)
        } else {
            pendingStartBubbleAfterPermission = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        extractIncomingProcessText(intent)
        refreshSystemStates()

        val app = VaniFlowApp.from(this)
        setContent {
            val isBubbleRunning by FloatingPillService.isRunning.collectAsState()
            val isA11yConnected by VaniFlowAccessibilityService.isConnected.collectAsState()
            val settings by app.repository.settings.collectAsState()
            val view = LocalView.current

            SideEffect {
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !settings.darkTheme
                insetsController.isAppearanceLightNavigationBars = !settings.darkTheme
            }

            VaniFlowRoot(
                repository = app.repository,
                controller = app.controller,
                hasMicPermission = hasMicPermission,
                hasOverlayPermission = hasOverlayPermission,
                isImeEnabled = isImeEnabled,
                isImeSelected = isImeSelected,
                isBubbleRunning = isBubbleRunning,
                isAccessibilityEnabled = isAccessibilityEnabled || isA11yConnected,
                incomingProcessText = incomingProcessText,
                onConsumeIncomingText = { incomingProcessText = null },
                onRequestMicPermission = {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
                onOpenImeSettings = {
                    runCatching {
                        startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                    }.onFailure {
                        Toast.makeText(this, "Open Settings → Languages → Virtual keyboard", Toast.LENGTH_SHORT).show()
                    }
                },
                onShowImePicker = {
                    runCatching {
                        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                        imm?.showInputMethodPicker()
                    }
                },
                onRequestOverlayPermission = {
                    requestOverlayPermission()
                },
                onToggleFloatingPill = { enable ->
                    toggleFloatingPill(enable)
                },
                onOpenAccessibilitySettings = {
                    runCatching {
                        startActivity(
                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }.onFailure {
                        Toast.makeText(this, "Open Settings → Accessibility → VaniFlow", Toast.LENGTH_SHORT).show()
                    }
                },
                onCopyText = { text ->
                    copyText(text)
                },
                onShareText = { text ->
                    shareText(text)
                },
                onExportFile = { filename, mimeType, content ->
                    exportFile(filename, mimeType, content)
                },
                onOpenUrl = { url ->
                    openUrl(url)
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractIncomingProcessText(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshSystemStates()
    }

    private fun extractIncomingProcessText(intent: Intent?) {
        if (intent?.action == Intent.ACTION_PROCESS_TEXT) {
            val text = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim()
            if (!text.isNullOrEmpty()) {
                incomingProcessText = text
            }
        }
    }

    private fun refreshSystemStates() {
        hasMicPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        hasOverlayPermission = Settings.canDrawOverlays(this)

        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        isImeEnabled = runCatching {
            imm?.enabledInputMethodList?.any { it.packageName == packageName } == true
        }.getOrDefault(false)

        isImeSelected = runCatching {
            val defaultIme = Settings.Secure.getString(
                contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD
            )
            defaultIme?.startsWith("$packageName/") == true
        }.getOrDefault(false)

        isAccessibilityEnabled = runCatching {
            val enabledServices = Settings.Secure.getString(
                contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
            val fullComponent = "$packageName/${VaniFlowAccessibilityService::class.java.name}"
            val shortComponent = "$packageName/.accessibility.VaniFlowAccessibilityService"
            VaniFlowAccessibilityService.isConnected.value ||
                enabledServices.split(':').any {
                    it.equals(fullComponent, ignoreCase = true) ||
                        it.equals(shortComponent, ignoreCase = true) ||
                        it.startsWith("$packageName/", ignoreCase = true)
                }
        }.getOrDefault(VaniFlowAccessibilityService.isConnected.value)
    }

    private fun requestOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        runCatching {
            overlaySettingsLauncher.launch(intent)
        }.onFailure {
            Toast.makeText(this, "Enable 'Display over other apps' in Settings", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleFloatingPill(enable: Boolean) {
        if (!enable) {
            FloatingPillService.stop(this)
            return
        }

        refreshSystemStates()
        if (!hasMicPermission) {
            pendingStartBubbleAfterPermission = true
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        if (!hasOverlayPermission) {
            pendingStartBubbleAfterPermission = true
            requestOverlayPermission()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        FloatingPillService.start(this)
    }

    private fun copyText(text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("VaniFlow", text))
        Toast.makeText(this, "Copied to clipboard", Toast.LENGTH_SHORT).show()
    }

    private fun shareText(text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching {
            startActivity(Intent.createChooser(intent, "Share dictation"))
        }.onFailure {
            Toast.makeText(this, "No app available to share text", Toast.LENGTH_SHORT).show()
        }
    }

    private fun exportFile(filename: String, mimeType: String, content: String) {
        runCatching {
            val safeName = filename
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .trim('_')
                .ifBlank { "vaniflow_export.txt" }
            val exportDir = File(cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, safeName)
            file.writeText(content, Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType.ifBlank { "text/plain" }
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(sendIntent, "Export $safeName"))
        }.onFailure {
            Toast.makeText(this, "Export failed: ${it.message ?: "unknown error"}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openUrl(url: String) {
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            Toast.makeText(this, "Could not open link", Toast.LENGTH_SHORT).show()
        }
    }
}
