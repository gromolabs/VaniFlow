package com.vaniflow.app.engine

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Process
import androidx.core.content.ContextCompat
import com.vaniflow.app.core.WavEncoder
import java.util.concurrent.atomic.AtomicBoolean

class AudioWavRecorder(context: Context) {

    companion object {
        const val SAMPLE_RATE = WavEncoder.SAMPLE_RATE
        private const val MAX_DURATION_SECONDS = 180
        private const val MAX_SAMPLES = SAMPLE_RATE * MAX_DURATION_SECONDS
        // 40 ms chunks at 16 kHz -> ~25 Hz amplitude callbacks
        private const val CHUNK_SAMPLES = 640
    }

    private val appContext = context.applicationContext
    private val bufferLock = Any()
    private val chunks = ArrayList<ShortArray>()
    private var totalSamples = 0

    private val isRecording = AtomicBoolean(false)
    @Volatile private var audioRecord: AudioRecord? = null
    @Volatile private var captureThread: Thread? = null

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    fun isActive(): Boolean = isRecording.get()

    fun start(
        onAmplitude: (Float) -> Unit,
        onError: ((String) -> Unit)? = null
    ): Boolean {
        if (!hasMicPermission()) {
            onError?.invoke("Microphone permission is required.")
            return false
        }
        cancel()
        return startInternal(onAmplitude, onError)
    }

    @SuppressLint("MissingPermission")
    private fun startInternal(
        onAmplitude: (Float) -> Unit,
        onError: ((String) -> Unit)?
    ): Boolean {
        val minBufBytes = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufBytes == AudioRecord.ERROR || minBufBytes == AudioRecord.ERROR_BAD_VALUE) {
            onError?.invoke("Audio recorder is unavailable on this device.")
            return false
        }

        val bufferSizeBytes = maxOf(minBufBytes * 2, (SAMPLE_RATE / 5) * 2)
        val recorder = createRecorderWithFallback(MediaRecorder.AudioSource.VOICE_RECOGNITION, bufferSizeBytes)
            ?: createRecorderWithFallback(MediaRecorder.AudioSource.MIC, bufferSizeBytes)

        if (recorder == null) {
            onError?.invoke("Could not initialize microphone hardware.")
            return false
        }

        synchronized(bufferLock) {
            chunks.clear()
            totalSamples = 0
        }

        val started = runCatching {
            recorder.startRecording()
            recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING
        }.getOrDefault(false)

        if (!started) {
            runCatching { recorder.release() }
            onError?.invoke("Microphone could not start. Close other recording apps and retry.")
            return false
        }

        audioRecord = recorder
        isRecording.set(true)

        val thread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val readBuffer = ShortArray(CHUNK_SAMPLES)
            var consecutiveErrors = 0

            while (isRecording.get()) {
                val readCount = runCatching {
                    recorder.read(readBuffer, 0, readBuffer.size)
                }.getOrDefault(AudioRecord.ERROR_INVALID_OPERATION)

                if (readCount > 0) {
                    consecutiveErrors = 0
                    val accepted = synchronized(bufferLock) {
                        val remaining = MAX_SAMPLES - totalSamples
                        if (remaining <= 0) {
                            false
                        } else {
                            val toCopy = minOf(readCount, remaining)
                            val copy = readBuffer.copyOf(toCopy)
                            chunks.add(copy)
                            totalSamples += toCopy
                            toCopy == readCount && totalSamples < MAX_SAMPLES
                        }
                    }

                    val rms = WavEncoder.computeRmsNormalized(readBuffer, readCount)
                    onAmplitude(rms)

                    if (!accepted) {
                        // Safety cap reached (~180s) to prevent OOM
                        isRecording.set(false)
                        break
                    }
                } else if (readCount < 0) {
                    consecutiveErrors++
                    if (consecutiveErrors >= 5) {
                        isRecording.set(false)
                        onError?.invoke("Microphone stream interrupted.")
                        break
                    }
                }
            }
        }, "vaniflow-audio-rec")

        captureThread = thread
        thread.start()
        return true
    }

    @SuppressLint("MissingPermission")
    private fun createRecorderWithFallback(audioSource: Int, bufferSizeBytes: Int): AudioRecord? {
        return runCatching {
            val candidate = AudioRecord(
                audioSource,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSizeBytes
            )
            if (candidate.state == AudioRecord.STATE_INITIALIZED) {
                candidate
            } else {
                candidate.release()
                null
            }
        }.getOrNull()
    }

    fun stopAndEncodeWav(): Pair<ByteArray, Long> {
        isRecording.set(false)
        val recorder = audioRecord
        audioRecord = null

        if (recorder != null) {
            runCatching {
                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    recorder.stop()
                }
            }
        }

        val thread = captureThread
        captureThread = null
        if (thread != null && thread !== Thread.currentThread()) {
            runCatching { thread.join(600L) }
        }

        if (recorder != null) {
            runCatching { recorder.release() }
        }

        val rawSamples = synchronized(bufferLock) {
            if (totalSamples <= 0 || chunks.isEmpty()) {
                chunks.clear()
                totalSamples = 0
                ShortArray(0)
            } else {
                val merged = ShortArray(totalSamples)
                var offset = 0
                for (chunk in chunks) {
                    System.arraycopy(chunk, 0, merged, offset, chunk.size)
                    offset += chunk.size
                }
                chunks.clear()
                totalSamples = 0
                merged
            }
        }

        if (rawSamples.isEmpty()) {
            return ByteArray(0) to 0L
        }

        val durationMs = (rawSamples.size * 1000L) / SAMPLE_RATE
        val trimmed = WavEncoder.trimSilence(
            samples = rawSamples,
            sampleRate = SAMPLE_RATE,
            threshold = 280,
            padMs = 140
        )
        val samplesToEncode = if (trimmed.isNotEmpty()) trimmed else rawSamples
        val wavBytes = WavEncoder.encodePcm16MonoToWav(samplesToEncode, SAMPLE_RATE)
        return wavBytes to durationMs
    }

    fun cancel() {
        isRecording.set(false)
        val recorder = audioRecord
        audioRecord = null
        if (recorder != null) {
            runCatching {
                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    recorder.stop()
                }
            }
        }

        val thread = captureThread
        captureThread = null
        if (thread != null && thread !== Thread.currentThread()) {
            runCatching { thread.join(400L) }
        }

        if (recorder != null) {
            runCatching { recorder.release() }
        }

        synchronized(bufferLock) {
            chunks.clear()
            totalSamples = 0
        }
    }
}
