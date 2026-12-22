package com.vaniflow.app

import com.vaniflow.app.core.WavEncoder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class WavEncoderTest {

    @Test
    fun encodeEmptySamplesProducesValid44ByteWavHeader() {
        val wav = WavEncoder.encodePcm16MonoToWav(ShortArray(0), sampleRate = 16000)
        assertEquals(44, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals(36, readIntLE(wav, 4))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(wav, 12, 4, Charsets.US_ASCII))
        assertEquals(16, readIntLE(wav, 16))
        assertEquals(1, readShortLE(wav, 20)) // PCM format
        assertEquals(1, readShortLE(wav, 22)) // Mono
        assertEquals(16000, readIntLE(wav, 24))
        assertEquals(32000, readIntLE(wav, 28)) // byteRate
        assertEquals(2, readShortLE(wav, 32)) // blockAlign
        assertEquals(16, readShortLE(wav, 34)) // bitsPerSample
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))
        assertEquals(0, readIntLE(wav, 40))
    }

    @Test
    fun encodePcm16SamplesWritesExactLittleEndianPayload() {
        val samples = shortArrayOf(0, 1, -1, Short.MAX_VALUE, Short.MIN_VALUE)
        val wav = WavEncoder.encodePcm16MonoToWav(samples, sampleRate = 8000)

        assertEquals(44 + samples.size * 2, wav.size)
        assertEquals(36 + samples.size * 2, readIntLE(wav, 4))
        assertEquals(8000, readIntLE(wav, 24))
        assertEquals(16000, readIntLE(wav, 28))
        assertEquals(samples.size * 2, readIntLE(wav, 40))

        for (i in samples.indices) {
            val decoded = readSignedShortLE(wav, 44 + i * 2)
            assertEquals(samples[i], decoded)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun encodeRejectsNonPositiveSampleRate() {
        WavEncoder.encodePcm16MonoToWav(ShortArray(4), sampleRate = 0)
    }

    @Test
    fun computeRmsNormalizedFollowsPerceptualSpeechCurve() {
        assertEquals(0f, WavEncoder.computeRmsNormalized(ShortArray(0)), 0.0001f)
        assertEquals(0f, WavEncoder.computeRmsNormalized(ShortArray(256) { 0 }), 0.0001f)

        val quietSine = sineWave(amplitude = 1000, length = 1600)
        val quietLevel = WavEncoder.computeRmsNormalized(quietSine)
        assertTrue("Expected quiet speech in 0.25..0.45, got $quietLevel", quietLevel in 0.25f..0.45f)

        val loudSine = sineWave(amplitude = 16000, length = 1600)
        val loudLevel = WavEncoder.computeRmsNormalized(loudSine)
        assertTrue("Expected loud speech in 0.85..1.0, got $loudLevel", loudLevel in 0.85f..1.0f)

        val extreme = ShortArray(128) { Short.MIN_VALUE }
        assertEquals(1.0f, WavEncoder.computeRmsNormalized(extreme), 0.0001f)

        // Respects count parameter smaller than array size
        val mixed = ShortArray(200) { if (it < 100) 0 else 20000 }
        assertEquals(0f, WavEncoder.computeRmsNormalized(mixed, count = 100), 0.0001f)
    }

    @Test
    fun trimSilenceRemovesOuterSilenceAndKeepsPadding() {
        val sampleRate = 1000 // 1 sample per ms for exact assertions
        val input = ShortArray(300) { 0 }
        // Place loud speech burst at indices 120..140
        for (i in 120..140) {
            input[i] = 1200
        }

        val trimmed = WavEncoder.trimSilence(
            samples = input,
            sampleRate = sampleRate,
            threshold = 350,
            padMs = 20
        )

        // Expect range [100..160] inclusive -> 61 samples
        assertEquals(61, trimmed.size)
        assertEquals(0.toShort(), trimmed[0])
        assertEquals(1200.toShort(), trimmed[20])
        assertEquals(1200.toShort(), trimmed[40])
        assertEquals(0.toShort(), trimmed[60])
    }

    @Test
    fun trimSilenceHandlesAllSilentAndEmptyAndMinValueSafely() {
        assertArrayEquals(ShortArray(0), WavEncoder.trimSilence(ShortArray(0)))
        assertArrayEquals(ShortArray(0), WavEncoder.trimSilence(ShortArray(500) { 100 }))

        val minValBuffer = shortArrayOf(0, 0, Short.MIN_VALUE, 0, 0)
        val trimmed = WavEncoder.trimSilence(minValBuffer, sampleRate = 1000, threshold = 350, padMs = 0)
        assertArrayEquals(shortArrayOf(Short.MIN_VALUE), trimmed)
    }

    private fun sineWave(amplitude: Int, length: Int): ShortArray {
        return ShortArray(length) { i ->
            (sin(2.0 * PI * 440.0 * i / WavEncoder.SAMPLE_RATE) * amplitude).toInt().toShort()
        }
    }

    private fun readIntLE(bytes: ByteArray, offset: Int): Int {
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }

    private fun readShortLE(bytes: ByteArray, offset: Int): Int {
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8)
    }

    private fun readSignedShortLE(bytes: ByteArray, offset: Int): Short {
        return readShortLE(bytes, offset).toShort()
    }
}
