package com.vaniflow.app.core

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Pure Kotlin PCM-16 mono WAV encoding, level metering, and silence trimming utilities.
 *
 * Intentionally has zero `android.*` or `org.json.*` dependencies.
 */
object WavEncoder {

    const val SAMPLE_RATE = 16000
    private const val HEADER_SIZE = 44
    private const val CHANNELS = 1
    private const val BITS_PER_SAMPLE = 16
    private const val MIN_DB = -48.0
    private const val MAX_DB = -6.0

    /**
     * Encodes 16-bit signed mono PCM samples into a RIFF/WAVE byte array with an exact 44-byte header.
     */
    fun encodePcm16MonoToWav(samples: ShortArray, sampleRate: Int = SAMPLE_RATE): ByteArray {
        require(sampleRate > 0) { "sampleRate must be positive, got $sampleRate" }

        val dataSize = samples.size * 2
        val totalSize = HEADER_SIZE + dataSize
        val byteRate = sampleRate * CHANNELS * (BITS_PER_SAMPLE / 8)
        val blockAlign = CHANNELS * (BITS_PER_SAMPLE / 8)
        val out = ByteArray(totalSize)

        // RIFF chunk descriptor
        out[0] = 'R'.code.toByte()
        out[1] = 'I'.code.toByte()
        out[2] = 'F'.code.toByte()
        out[3] = 'F'.code.toByte()
        writeIntLE(out, 4, 36 + dataSize)
        out[8] = 'W'.code.toByte()
        out[9] = 'A'.code.toByte()
        out[10] = 'V'.code.toByte()
        out[11] = 'E'.code.toByte()

        // fmt sub-chunk
        out[12] = 'f'.code.toByte()
        out[13] = 'm'.code.toByte()
        out[14] = 't'.code.toByte()
        out[15] = ' '.code.toByte()
        writeIntLE(out, 16, 16) // PCM sub-chunk size
        writeShortLE(out, 20, 1) // AudioFormat = 1 (PCM)
        writeShortLE(out, 22, CHANNELS)
        writeIntLE(out, 24, sampleRate)
        writeIntLE(out, 28, byteRate)
        writeShortLE(out, 32, blockAlign)
        writeShortLE(out, 34, BITS_PER_SAMPLE)

        // data sub-chunk
        out[36] = 'd'.code.toByte()
        out[37] = 'a'.code.toByte()
        out[38] = 't'.code.toByte()
        out[39] = 'a'.code.toByte()
        writeIntLE(out, 40, dataSize)

        var offset = HEADER_SIZE
        for (sample in samples) {
            val v = sample.toInt()
            out[offset] = (v and 0xFF).toByte()
            out[offset + 1] = ((v ushr 8) and 0xFF).toByte()
            offset += 2
        }

        return out
    }

    /**
     * Computes a perceptual audio level in [0f, 1f] mapped from dBFS so quiet speech
     * reads ~0.25-0.45 and loud speech reads ~0.85-1.0.
     */
    fun computeRmsNormalized(samples: ShortArray, count: Int = samples.size): Float {
        val effectiveCount = count.coerceIn(0, samples.size)
        if (effectiveCount == 0) return 0f

        var sumSquares = 0.0
        for (i in 0 until effectiveCount) {
            val v = samples[i].toDouble()
            sumSquares += v * v
        }

        val rms = sqrt(sumSquares / effectiveCount) / 32768.0
        if (rms <= 1e-6) return 0f

        val db = 20.0 * log10(rms)
        val normalized = (db - MIN_DB) / (MAX_DB - MIN_DB)
        return normalized.toFloat().coerceIn(0f, 1f)
    }

    /**
     * Trims leading and trailing silence below [threshold], keeping [padMs] of context on both ends.
     * Returns an empty [ShortArray] if the entire buffer is silent.
     */
    fun trimSilence(
        samples: ShortArray,
        sampleRate: Int = SAMPLE_RATE,
        threshold: Int = 350,
        padMs: Int = 180
    ): ShortArray {
        if (samples.isEmpty()) return samples
        val absThreshold = threshold.coerceAtLeast(0)

        var firstActive = -1
        for (i in samples.indices) {
            if (abs(samples[i].toInt()) >= absThreshold) {
                firstActive = i
                break
            }
        }
        if (firstActive == -1) return ShortArray(0)

        var lastActive = firstActive
        for (i in samples.lastIndex downTo firstActive) {
            if (abs(samples[i].toInt()) >= absThreshold) {
                lastActive = i
                break
            }
        }

        val padSamples = if (sampleRate > 0 && padMs > 0) {
            ((sampleRate.toLong() * padMs.toLong()) / 1000L).toInt()
        } else {
            0
        }

        val start = (firstActive - padSamples).coerceAtLeast(0)
        val endExclusive = (lastActive + padSamples + 1).coerceAtMost(samples.size)
        return samples.copyOfRange(start, endExclusive)
    }

    private fun writeIntLE(dst: ByteArray, offset: Int, value: Int) {
        dst[offset] = (value and 0xFF).toByte()
        dst[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        dst[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        dst[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }

    private fun writeShortLE(dst: ByteArray, offset: Int, value: Int) {
        dst[offset] = (value and 0xFF).toByte()
        dst[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    }
}
