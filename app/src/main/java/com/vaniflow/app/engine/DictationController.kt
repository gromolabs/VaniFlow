package com.vaniflow.app.engine

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
import com.vaniflow.app.core.DictationStatsHelper
import com.vaniflow.app.core.SmartTextProcessor
import com.vaniflow.app.data.AppRepository
import com.vaniflow.app.data.AppSettings
import com.vaniflow.app.data.DictationItem
import com.vaniflow.app.data.DictationPhase
import com.vaniflow.app.data.DictationUiState
import com.vaniflow.app.data.EngineType
import com.vaniflow.app.data.ToneMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class DictationController(
    context: Context,
    private val repository: AppRepository
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioRecorder = AudioWavRecorder(appContext)
    private val speechEngine = OnDeviceSpeechEngine(appContext)

    private val _uiState = MutableStateFlow(
        DictationUiState(activeEngineLabel = computeEngineLabel(repository.settings.value))
    )
    val uiState: StateFlow<DictationUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var processJob: Job? = null

    @Volatile private var sessionToken: Long = 0L
    private var activeSessionMode: EngineType = EngineType.ON_DEVICE
    private var activeSource: String = "studio"
    private var activeTone: ToneMode = ToneMode.NATURAL
    private var activeSettings: AppSettings = repository.settings.value
    private var sessionStartElapsedMs: Long = 0L

    private var onLivePartialCallback: ((String) -> Unit)? = null
    private var onFinalTextCallback: ((DictationItem) -> Unit)? = null
    private var onErrorCallback: ((String) -> Unit)? = null

    private val waveformBuffer = FloatArray(WAVEFORM_BARS) { IDLE_BAR_LEVEL }
    private var smoothedAmplitude = 0f

    init {
        scope.launch {
            repository.settings.collect { settings ->
                _uiState.update { state ->
                    state.copy(activeEngineLabel = computeEngineLabel(settings))
                }
            }
        }
    }

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    fun activeEngineDisplayLabel(): String = computeEngineLabel(repository.settings.value)

    fun startDictation(
        source: String = "studio",
        toneOverride: ToneMode? = null,
        onLivePartial: ((String) -> Unit)? = null,
        onFinalText: ((DictationItem) -> Unit)? = null,
        onError: ((String) -> Unit)? = null
    ) {
        if (!hasMicPermission()) {
            val msg = "Microphone permission is required."
            _uiState.update {
                it.copy(
                    phase = DictationPhase.ERROR,
                    errorMessage = msg,
                    interimText = "",
                    statusNote = null
                )
            }
            onError?.invoke(msg)
            return
        }

        // Stop any previous active session cleanly before beginning a fresh one
        cancelInternal(resetState = false)

        val settings = repository.settings.value
        val tone = toneOverride ?: settings.activeTone
        var statusNote: String? = null

        val effectiveEngine = when (settings.engineType) {
            EngineType.ON_DEVICE -> EngineType.ON_DEVICE
            EngineType.GROQ_TURBO -> {
                if (settings.groqApiKey.isBlank()) {
                    if (settings.autoFallbackToLocal) {
                        statusNote = "No API key — used On-Device"
                        EngineType.ON_DEVICE
                    } else {
                        val msg = "Add a free Groq API key in Settings or enable Auto-Fallback."
                        emitError(msg, onError)
                        return
                    }
                } else {
                    EngineType.GROQ_TURBO
                }
            }
            EngineType.CUSTOM_OPENAI -> {
                if (settings.customBaseUrl.isBlank()) {
                    if (settings.autoFallbackToLocal) {
                        statusNote = "No endpoint URL — used On-Device"
                        EngineType.ON_DEVICE
                    } else {
                        val msg = "Enter a Custom Endpoint URL in Settings or enable Auto-Fallback."
                        emitError(msg, onError)
                        return
                    }
                } else {
                    EngineType.CUSTOM_OPENAI
                }
            }
        }

        val token = ++sessionToken
        activeSessionMode = effectiveEngine
        activeSource = source
        activeTone = tone
        activeSettings = settings
        sessionStartElapsedMs = SystemClock.elapsedRealtime()
        onLivePartialCallback = onLivePartial
        onFinalTextCallback = onFinalText
        onErrorCallback = onError

        resetWaveform()
        _uiState.update {
            it.copy(
                phase = DictationPhase.LISTENING,
                liveAmplitude = 0f,
                waveformHistory = waveformBuffer.toList(),
                interimText = "",
                elapsedMs = 0L,
                statusNote = statusNote,
                errorMessage = null,
                activeEngineLabel = computeEngineLabel(settings)
            )
        }

        if (settings.hapticFeedback) {
            triggerHaptic(light = true)
        }

        startElapsedTimer(token)

        if (effectiveEngine == EngineType.ON_DEVICE) {
            startOnDeviceSession(token, settings.languageCode)
        } else {
            startCloudAudioSession(token)
        }
    }

    fun stopDictation() {
        val currentPhase = _uiState.value.phase
        if (currentPhase != DictationPhase.LISTENING) return

        val token = sessionToken
        stopElapsedTimer()

        if (activeSessionMode == EngineType.ON_DEVICE) {
            _uiState.update {
                it.copy(
                    phase = DictationPhase.PROCESSING,
                    interimText = it.interimText.ifBlank { "Polishing..." },
                    liveAmplitude = 0f
                )
            }
            speechEngine.stop()
        } else {
            finishCloudAudioSession(token)
        }
    }

    fun cancelDictation() {
        cancelInternal(resetState = true)
    }

    fun toggleDictation(
        source: String = "studio",
        toneOverride: ToneMode? = null,
        onLivePartial: ((String) -> Unit)? = null,
        onFinalText: ((DictationItem) -> Unit)? = null,
        onError: ((String) -> Unit)? = null
    ) {
        when (_uiState.value.phase) {
            DictationPhase.LISTENING -> stopDictation()
            DictationPhase.PROCESSING -> Unit
            else -> startDictation(
                source = source,
                toneOverride = toneOverride,
                onLivePartial = onLivePartial,
                onFinalText = onFinalText,
                onError = onError
            )
        }
    }

    fun repolishText(
        rawText: String,
        tone: ToneMode,
        onComplete: (DictationItem) -> Unit
    ) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return

        processJob?.cancel()
        val settings = repository.settings.value
        val dictionary = repository.dictionary.value
        val snippets = repository.snippets.value

        _uiState.update {
            it.copy(
                phase = DictationPhase.PROCESSING,
                interimText = "Polishing as ${tone.label}...",
                errorMessage = null,
                statusNote = null
            )
        }

        processJob = scope.launch {
            val startMs = SystemClock.elapsedRealtime()
            val (baseUrl, apiKey, _, llmModel) = resolveCloudConfig(settings)
            val canUseLlm = when (settings.engineType) {
                EngineType.GROQ_TURBO -> settings.groqApiKey.isNotBlank() && llmModel.isNotBlank() && llmModel != "none"
                EngineType.CUSTOM_OPENAI -> settings.customBaseUrl.isNotBlank() && llmModel.isNotBlank() && llmModel != "none"
                EngineType.ON_DEVICE -> false
            }

            var usedEngine = EngineType.ON_DEVICE
            var fallbackNote: String? = null
            var polished: String
            var fillersRemoved: Int

            if (canUseLlm) {
                val llmResult = withContext(Dispatchers.IO) {
                    GroqClient.polishText(
                        rawText = trimmed,
                        tone = tone,
                        baseUrl = baseUrl,
                        apiKey = apiKey,
                        model = llmModel,
                        languageCode = settings.languageCode,
                        dictionary = dictionary,
                        snippets = snippets,
                        removeFillers = settings.removeFillers,
                        removeHinglishFillers = settings.removeHinglishFillers,
                        resolveSelfCorrections = settings.resolveSelfCorrections
                    )
                }
                val llmText = llmResult.getOrNull()?.trim().orEmpty()
                if (llmText.isNotBlank()) {
                    polished = llmText
                    usedEngine = settings.engineType
                    fillersRemoved = estimateFillersRemoved(trimmed, polished)
                } else {
                    val local = withContext(Dispatchers.Default) {
                        SmartTextProcessor.process(trimmed, settings, tone, dictionary, snippets)
                    }
                    polished = local.text.ifBlank { trimmed }
                    fillersRemoved = local.fillersRemoved
                    fallbackNote = "LLM unavailable — used instant local cleanup"
                }
            } else {
                val local = withContext(Dispatchers.Default) {
                    SmartTextProcessor.process(trimmed, settings, tone, dictionary, snippets)
                }
                polished = local.text.ifBlank { trimmed }
                fillersRemoved = local.fillersRemoved
            }

            val processingMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)
            val wordCount = SmartTextProcessor.countWords(polished)
            val item = DictationItem(
                id = UUID.randomUUID().toString(),
                rawText = trimmed,
                polishedText = polished,
                tone = tone,
                engineUsed = usedEngine,
                languageCode = settings.languageCode,
                durationMs = 0L,
                processingMs = processingMs,
                wordCount = wordCount,
                wpm = 0,
                fillersRemoved = fillersRemoved,
                timestampMs = System.currentTimeMillis(),
                source = "repolish"
            )

            repository.addDictation(item)
            _uiState.update {
                it.copy(
                    phase = DictationPhase.DONE,
                    lastResult = item,
                    interimText = "",
                    statusNote = fallbackNote,
                    errorMessage = null,
                    liveAmplitude = 0f
                )
            }
            if (settings.hapticFeedback) triggerHaptic(light = false)
            onComplete(item)
        }
    }

    fun clearError() {
        _uiState.update {
            if (it.phase == DictationPhase.ERROR) {
                it.copy(phase = DictationPhase.IDLE, errorMessage = null, statusNote = null)
            } else {
                it.copy(errorMessage = null)
            }
        }
    }

    fun testConnection(onResult: (Result<String>) -> Unit) {
        val settings = repository.settings.value
        val (baseUrl, apiKey) = when (settings.engineType) {
            EngineType.CUSTOM_OPENAI -> settings.customBaseUrl.trim() to settings.customApiKey.trim()
            else -> GroqClient.DEFAULT_GROQ_BASE_URL to settings.groqApiKey.trim()
        }

        if (baseUrl.isBlank()) {
            onResult(Result.failure(IllegalArgumentException("Enter an API base URL first.")))
            return
        }
        if (settings.engineType != EngineType.CUSTOM_OPENAI && apiKey.isBlank()) {
            onResult(Result.failure(IllegalArgumentException("Paste your free Groq API key first.")))
            return
        }

        scope.launch {
            val result = withContext(Dispatchers.IO) {
                GroqClient.testConnection(baseUrl, apiKey)
            }
            onResult(result)
        }
    }

    fun release() {
        cancelInternal(resetState = false)
        speechEngine.release()
        audioRecorder.cancel()
        scope.cancel()
    }

    private fun startOnDeviceSession(token: Long, languageCode: String) {
        speechEngine.start(
            languageCode = languageCode,
            onReady = {
                if (token != sessionToken) return@start
                _uiState.update { it.copy(phase = DictationPhase.LISTENING) }
            },
            onRmsLevel = { level ->
                if (token != sessionToken) return@start
                pushAmplitude(level)
            },
            onPartial = { partial ->
                if (token != sessionToken) return@start
                _uiState.update { it.copy(interimText = partial) }
                onLivePartialCallback?.invoke(partial)
            },
            onFinal = { rawText ->
                if (token != sessionToken) return@start
                stopElapsedTimer()
                val durationMs = (SystemClock.elapsedRealtime() - sessionStartElapsedMs).coerceAtLeast(500L)
                finalizeOnDeviceText(token, rawText, durationMs)
            },
            onError = { msg ->
                if (token != sessionToken) return@start
                handleSessionError(msg)
            }
        )
    }

    private fun finalizeOnDeviceText(token: Long, rawText: String, durationMs: Long) {
        val settings = activeSettings
        val tone = activeTone
        val source = activeSource
        val dictionary = repository.dictionary.value
        val snippets = repository.snippets.value
        val finalCb = onFinalTextCallback
        val existingNote = _uiState.value.statusNote

        processJob = scope.launch {
            val startMs = SystemClock.elapsedRealtime()
            val cleaned = withContext(Dispatchers.Default) {
                SmartTextProcessor.process(rawText, settings, tone, dictionary, snippets)
            }
            if (token != sessionToken) return@launch

            val processingMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)
            val polishedText = cleaned.text.ifBlank { rawText.trim() }
            val wordCount = SmartTextProcessor.countWords(polishedText)
            val wpm = DictationStatsHelper.computeWpm(wordCount, durationMs)

            val item = DictationItem(
                id = UUID.randomUUID().toString(),
                rawText = rawText.trim(),
                polishedText = polishedText,
                tone = tone,
                engineUsed = EngineType.ON_DEVICE,
                languageCode = settings.languageCode,
                durationMs = durationMs,
                processingMs = processingMs,
                wordCount = wordCount,
                wpm = wpm,
                fillersRemoved = cleaned.fillersRemoved,
                timestampMs = System.currentTimeMillis(),
                source = source
            )

            repository.addDictation(item)
            resetWaveform()
            _uiState.update {
                it.copy(
                    phase = DictationPhase.DONE,
                    lastResult = item,
                    interimText = "",
                    liveAmplitude = 0f,
                    waveformHistory = waveformBuffer.toList(),
                    statusNote = existingNote,
                    errorMessage = null
                )
            }
            clearCallbacks()
            if (settings.hapticFeedback) triggerHaptic(light = false)
            finalCb?.invoke(item)
        }
    }

    private fun startCloudAudioSession(token: Long) {
        val started = audioRecorder.start(
            onAmplitude = { rms ->
                if (token != sessionToken) return@start
                scope.launch {
                    if (token == sessionToken && _uiState.value.phase == DictationPhase.LISTENING) {
                        pushAmplitude(rms)
                    }
                }
            },
            onError = { msg ->
                scope.launch {
                    if (token == sessionToken) {
                        handleSessionError(msg)
                    }
                }
            }
        )
        if (!started && token == sessionToken) {
            stopElapsedTimer()
        }
    }

    private fun finishCloudAudioSession(token: Long) {
        val settings = activeSettings
        val engineUsed = activeSessionMode
        val tone = activeTone
        val source = activeSource
        val dictionary = repository.dictionary.value
        val snippets = repository.snippets.value
        val finalCb = onFinalTextCallback
        val errorCb = onErrorCallback

        resetWaveform()
        _uiState.update {
            it.copy(
                phase = DictationPhase.PROCESSING,
                interimText = "Transcribing & polishing...",
                liveAmplitude = 0f,
                waveformHistory = waveformBuffer.toList(),
                errorMessage = null
            )
        }

        processJob = scope.launch {
            try {
                val (wavBytes, durationMs) = withContext(Dispatchers.IO) {
                    audioRecorder.stopAndEncodeWav()
                }
                if (token != sessionToken) return@launch

                if (wavBytes.size < MIN_WAV_BYTES || durationMs < MIN_DURATION_MS) {
                    handleSessionError("Didn't catch any speech. Speak a little longer and tap stop.")
                    return@launch
                }

                val (baseUrl, apiKey, sttModel, llmModel) = resolveCloudConfig(settings)
                val promptGlossary = SmartTextProcessor.buildPromptGlossary(dictionary)
                val processStartMs = SystemClock.elapsedRealtime()

                val sttResult = withContext(Dispatchers.IO) {
                    GroqClient.transcribeAudio(
                        wavBytes = wavBytes,
                        baseUrl = baseUrl,
                        apiKey = apiKey,
                        model = sttModel,
                        languageCode = settings.languageCode,
                        promptGlossary = promptGlossary
                    )
                }
                if (token != sessionToken) return@launch

                val rawText = sttResult.getOrElse { err ->
                    val baseErr = err.message ?: "Cloud transcription failed."
                    val message = if (settings.autoFallbackToLocal) {
                        "$baseErr Check your key/internet or switch to On-Device Free."
                    } else {
                        baseErr
                    }
                    handleSessionError(message, errorCb)
                    return@launch
                }.trim()

                if (rawText.isBlank()) {
                    handleSessionError("No speech detected in audio. Try speaking closer to the mic.", errorCb)
                    return@launch
                }

                var polishedText: String
                var fillersRemoved: Int
                var statusNote: String? = null

                if (llmModel.isNotBlank() && llmModel != "none") {
                    _uiState.update { it.copy(interimText = "Polishing...") }
                    val llmResult = withContext(Dispatchers.IO) {
                        GroqClient.polishText(
                            rawText = rawText,
                            tone = tone,
                            baseUrl = baseUrl,
                            apiKey = apiKey,
                            model = llmModel,
                            languageCode = settings.languageCode,
                            dictionary = dictionary,
                            snippets = snippets,
                            removeFillers = settings.removeFillers,
                            removeHinglishFillers = settings.removeHinglishFillers,
                            resolveSelfCorrections = settings.resolveSelfCorrections
                        )
                    }
                    if (token != sessionToken) return@launch

                    val llmText = llmResult.getOrNull()?.trim().orEmpty()
                    if (llmText.isNotBlank()) {
                        polishedText = llmText
                        fillersRemoved = estimateFillersRemoved(rawText, polishedText)
                    } else {
                        val fallback = withContext(Dispatchers.Default) {
                            SmartTextProcessor.process(rawText, settings, tone, dictionary, snippets)
                        }
                        polishedText = fallback.text.ifBlank { rawText }
                        fillersRemoved = fallback.fillersRemoved
                        statusNote = "LLM unavailable — used instant local cleanup"
                    }
                } else {
                    val local = withContext(Dispatchers.Default) {
                        SmartTextProcessor.process(rawText, settings, tone, dictionary, snippets)
                    }
                    polishedText = local.text.ifBlank { rawText }
                    fillersRemoved = local.fillersRemoved
                }

                if (token != sessionToken) return@launch

                val processingMs = (SystemClock.elapsedRealtime() - processStartMs).coerceAtLeast(1L)
                val wordCount = SmartTextProcessor.countWords(polishedText)
                val wpm = DictationStatsHelper.computeWpm(wordCount, durationMs)

                val item = DictationItem(
                    id = UUID.randomUUID().toString(),
                    rawText = rawText,
                    polishedText = polishedText,
                    tone = tone,
                    engineUsed = engineUsed,
                    languageCode = settings.languageCode,
                    durationMs = durationMs,
                    processingMs = processingMs,
                    wordCount = wordCount,
                    wpm = wpm,
                    fillersRemoved = fillersRemoved,
                    timestampMs = System.currentTimeMillis(),
                    source = source
                )

                repository.addDictation(item)
                _uiState.update {
                    it.copy(
                        phase = DictationPhase.DONE,
                        lastResult = item,
                        interimText = "",
                        liveAmplitude = 0f,
                        statusNote = statusNote,
                        errorMessage = null
                    )
                }
                clearCallbacks()
                if (settings.hapticFeedback) triggerHaptic(light = false)
                finalCb?.invoke(item)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                if (token == sessionToken) {
                    handleSessionError(e.message ?: "Dictation failed unexpectedly.", errorCb)
                }
            }
        }
    }

    private fun handleSessionError(message: String, overrideCallback: ((String) -> Unit)? = null) {
        val cb = overrideCallback ?: onErrorCallback
        stopElapsedTimer()
        resetWaveform()
        clearCallbacks()
        _uiState.update {
            it.copy(
                phase = DictationPhase.ERROR,
                errorMessage = message,
                interimText = "",
                liveAmplitude = 0f,
                waveformHistory = waveformBuffer.toList()
            )
        }
        cb?.invoke(message)
    }

    private fun emitError(message: String, onError: ((String) -> Unit)?) {
        _uiState.update {
            it.copy(
                phase = DictationPhase.ERROR,
                errorMessage = message,
                interimText = "",
                statusNote = null
            )
        }
        onError?.invoke(message)
    }

    private fun cancelInternal(resetState: Boolean) {
        sessionToken++
        stopElapsedTimer()
        processJob?.cancel()
        processJob = null
        audioRecorder.cancel()
        speechEngine.cancel()
        clearCallbacks()
        resetWaveform()
        if (resetState) {
            _uiState.update {
                it.copy(
                    phase = DictationPhase.IDLE,
                    liveAmplitude = 0f,
                    waveformHistory = waveformBuffer.toList(),
                    interimText = "",
                    elapsedMs = 0L,
                    statusNote = null,
                    errorMessage = null
                )
            }
        }
    }

    private fun clearCallbacks() {
        onLivePartialCallback = null
        onFinalTextCallback = null
        onErrorCallback = null
    }

    private fun startElapsedTimer(token: Long) {
        stopElapsedTimer()
        timerJob = scope.launch {
            while (isActive && token == sessionToken && _uiState.value.phase == DictationPhase.LISTENING) {
                val elapsed = (SystemClock.elapsedRealtime() - sessionStartElapsedMs).coerceAtLeast(0L)
                _uiState.update { it.copy(elapsedMs = elapsed) }
                delay(100L)
            }
        }
    }

    private fun stopElapsedTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun pushAmplitude(raw: Float) {
        val clamped = raw.coerceIn(0f, 1f)
        smoothedAmplitude = smoothedAmplitude * 0.35f + clamped * 0.65f
        val barHeight = (IDLE_BAR_LEVEL + smoothedAmplitude * 0.92f).coerceIn(IDLE_BAR_LEVEL, 1f)
        System.arraycopy(waveformBuffer, 1, waveformBuffer, 0, WAVEFORM_BARS - 1)
        waveformBuffer[WAVEFORM_BARS - 1] = barHeight
        _uiState.update {
            it.copy(
                liveAmplitude = smoothedAmplitude,
                waveformHistory = waveformBuffer.toList()
            )
        }
    }

    private fun resetWaveform() {
        smoothedAmplitude = 0f
        waveformBuffer.fill(IDLE_BAR_LEVEL)
    }

    private data class CloudConfig(
        val baseUrl: String,
        val apiKey: String,
        val sttModel: String,
        val llmModel: String
    )

    private fun resolveCloudConfig(settings: AppSettings): CloudConfig =
        if (settings.engineType == EngineType.CUSTOM_OPENAI) {
            CloudConfig(
                baseUrl = settings.customBaseUrl.trim(),
                apiKey = settings.customApiKey.trim(),
                sttModel = settings.customSttModel.trim().ifBlank { "whisper-large-v3-turbo" },
                llmModel = settings.customLlmModel.trim()
            )
        } else {
            CloudConfig(
                baseUrl = GroqClient.DEFAULT_GROQ_BASE_URL,
                apiKey = settings.groqApiKey.trim(),
                sttModel = settings.sttModel.trim().ifBlank { "whisper-large-v3-turbo" },
                llmModel = settings.llmModel.trim()
            )
        }

    private fun computeEngineLabel(settings: AppSettings): String = when (settings.engineType) {
        EngineType.ON_DEVICE -> "On-Device"
        EngineType.GROQ_TURBO -> if (settings.groqApiKey.isBlank()) "On-Device (No Key)" else "Groq Turbo"
        EngineType.CUSTOM_OPENAI -> if (settings.customBaseUrl.isBlank()) "On-Device (No URL)" else "Custom AI"
    }

    private fun estimateFillersRemoved(raw: String, polished: String): Int {
        val rawCount = FILLER_REGEX.findAll(raw).count()
        val polishedCount = FILLER_REGEX.findAll(polished).count()
        return (rawCount - polishedCount).coerceAtLeast(0)
    }

    private fun triggerHaptic(light: Boolean) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (!vibrator.hasVibrator()) return
            val durationMs = if (light) 18L else 30L
            val amplitude = if (light) 90 else 140
            vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
        }
    }

    companion object {
        private const val WAVEFORM_BARS = 28
        private const val IDLE_BAR_LEVEL = 0.08f
        private const val MIN_WAV_BYTES = 2048
        private const val MIN_DURATION_MS = 220L

        private val FILLER_REGEX = Regex(
            "\\b(um+|uh+|erm+|hmm+|ah+|like|you know|basically|literally|i mean|sort of|kind of|matlab|yaar|toh matlab)\\b",
            RegexOption.IGNORE_CASE
        )
    }
}
