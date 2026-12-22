package com.vaniflow.app.engine

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.vaniflow.app.data.SupportedLanguages

class OnDeviceSpeechEngine(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var recognizer: SpeechRecognizer? = null
    private var latestPartial: String = ""
    private var smoothedLevel: Float = 0f
    private var sessionToken: Long = 0L
    private var stopRequested: Boolean = false
    private var terminalDelivered: Boolean = false

    private var stopFallbackRunnable: Runnable? = null

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

    fun start(
        languageCode: String,
        onReady: () -> Unit = {},
        onRmsLevel: (Float) -> Unit,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        runOnMain {
            if (ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.RECORD_AUDIO
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                onError("Microphone permission is required.")
                return@runOnMain
            }

            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                onError("On-device speech service isn't available. Enable Google Speech Services or switch to Groq Turbo AI.")
                return@runOnMain
            }

            destroyInternal()
            val token = ++sessionToken
            latestPartial = ""
            smoothedLevel = 0f
            stopRequested = false
            terminalDelivered = false

            val instance = runCatching {
                SpeechRecognizer.createSpeechRecognizer(appContext)
            }.getOrElse {
                onError("Could not start speech recognizer on this device.")
                return@runOnMain
            }
            recognizer = instance

            instance.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (isStale(token)) return
                    onReady()
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) {
                    if (isStale(token)) return
                    val normalized = ((rmsdB + 2f) / 11f).coerceIn(0f, 1f)
                    smoothedLevel = smoothedLevel * 0.45f + normalized * 0.55f
                    onRmsLevel(smoothedLevel)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() = Unit

                override fun onError(error: Int) {
                    if (isStale(token)) return
                    clearStopFallback()

                    // When user manually stopped and recognizer delivered partial words, commit cleanly
                    if ((error == SpeechRecognizer.ERROR_NO_MATCH ||
                            error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                            (error == SpeechRecognizer.ERROR_CLIENT && stopRequested)) &&
                        latestPartial.isNotBlank()
                    ) {
                        val fallbackText = latestPartial.trim()
                        deliverFinal(token, fallbackText, onFinal)
                        return
                    }

                    // Ignore benign client cancellation triggered by our own stop/cancel
                    if (error == SpeechRecognizer.ERROR_CLIENT && stopRequested) {
                        terminalDelivered = true
                        destroyInternal()
                        onError("No speech detected. Tap the mic and try again.")
                        return
                    }

                    val message = mapErrorCode(error)
                    terminalDelivered = true
                    destroyInternal()
                    onError(message)
                }

                override fun onResults(results: Bundle?) {
                    if (isStale(token)) return
                    clearStopFallback()
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull { !it.isNullOrBlank() }?.trim()
                        ?: latestPartial.trim()

                    if (text.isNotBlank()) {
                        deliverFinal(token, text, onFinal)
                    } else {
                        terminalDelivered = true
                        destroyInternal()
                        onError("No speech detected. Tap the mic and try again.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (isStale(token)) return
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty()
                    if (text.isNotBlank()) {
                        latestPartial = text
                        onPartial(text)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val locale = SupportedLanguages.byCode(languageCode).androidLocale
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, locale)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            }

            val startOk = runCatching { instance.startListening(intent) }.isSuccess
            if (!startOk) {
                terminalDelivered = true
                destroyInternal()
                onError("Unable to start listening. Try again or switch to Groq Turbo AI.")
            } else {
                // Keep a reference to onFinal/onError safely for stop fallback timeout
                stopFallbackRunnable = null
                lastOnFinal = onFinal
                lastOnError = onError
            }
        }
    }

    private var lastOnFinal: ((String) -> Unit)? = null
    private var lastOnError: ((String) -> Unit)? = null

    fun stop() {
        runOnMain {
            val current = recognizer ?: return@runOnMain
            if (terminalDelivered) return@runOnMain
            stopRequested = true
            val token = sessionToken
            runCatching { current.stopListening() }

            clearStopFallback()
            val fallback = Runnable {
                if (isStale(token)) return@Runnable
                val partial = latestPartial.trim()
                val finalCb = lastOnFinal
                val errorCb = lastOnError
                if (partial.isNotBlank() && finalCb != null) {
                    deliverFinal(token, partial, finalCb)
                } else {
                    terminalDelivered = true
                    destroyInternal()
                    errorCb?.invoke("No speech detected. Tap the mic and try again.")
                }
            }
            stopFallbackRunnable = fallback
            mainHandler.postDelayed(fallback, 1800L)
        }
    }

    fun cancel() {
        runOnMain {
            sessionToken++
            terminalDelivered = true
            stopRequested = false
            latestPartial = ""
            clearStopFallback()
            destroyInternal()
        }
    }

    fun release() {
        cancel()
    }

    private fun deliverFinal(token: Long, text: String, onFinal: (String) -> Unit) {
        if (isStale(token)) return
        terminalDelivered = true
        clearStopFallback()
        destroyInternal()
        onFinal(text)
    }

    private fun isStale(token: Long): Boolean = token != sessionToken || terminalDelivered

    private fun clearStopFallback() {
        stopFallbackRunnable?.let { mainHandler.removeCallbacks(it) }
        stopFallbackRunnable = null
    }

    private fun destroyInternal() {
        clearStopFallback()
        lastOnFinal = null
        lastOnError = null
        val old = recognizer
        recognizer = null
        if (old != null) {
            runCatching { old.cancel() }
            runCatching { old.destroy() }
        }
    }

    private fun mapErrorCode(code: Int): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (code == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                code == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
            ) {
                return "Selected language isn't available offline yet. Try English or Groq Turbo AI."
            }
        }
        return when (code) {
            SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Speak clearly and try again."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out. Tap the mic to speak again."
            SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error. Close other recording apps and retry."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech service needs internet or an offline voice pack."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Wait a second and retry."
            SpeechRecognizer.ERROR_SERVER -> "Speech server error. Please try again."
            SpeechRecognizer.ERROR_CLIENT -> "Speech listening was interrupted."
            else -> "Speech recognition error ($code)."
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }
}
