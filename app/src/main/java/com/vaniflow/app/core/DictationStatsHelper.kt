package com.vaniflow.app.core

import com.vaniflow.app.data.DictationItem
import com.vaniflow.app.data.UsageStats
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Pure Kotlin helper for dictation speed, time-saved, and streak calculations.
 *
 * Intentionally has zero `android.*` or `org.json.*` dependencies.
 */
object DictationStatsHelper {

    const val TYPING_WPM_BASELINE = 40
    private const val MIN_EFFECTIVE_DURATION_MS = 500L
    private const val MAX_WPM = 320

    /**
     * Computes speaking words-per-minute safely clamped to [0, 320].
     * Returns 0 for non-positive word count or duration.
     */
    fun computeWpm(wordCount: Int, durationMs: Long): Int {
        if (wordCount <= 0 || durationMs <= 0L) return 0
        val effectiveDurationMs = max(durationMs, MIN_EFFECTIVE_DURATION_MS)
        val minutes = effectiveDurationMs.toDouble() / 60_000.0
        val rawWpm = (wordCount.toDouble() / minutes).roundToInt()
        return rawWpm.coerceIn(0, MAX_WPM)
    }

    /**
     * Aggregates lifetime [UsageStats] from dictation history, computing duration-weighted WPM,
     * estimated time saved versus typing at [TYPING_WPM_BASELINE] WPM, and consecutive calendar-day
     * streaks ending today or yesterday.
     */
    fun computeStats(
        history: List<DictationItem>,
        nowMs: Long = System.currentTimeMillis()
    ): UsageStats {
        if (history.isEmpty()) return UsageStats()

        val totalDictations = history.size
        val totalWords = history.sumOf { it.wordCount.coerceAtLeast(0) }
        val totalFillersRemoved = history.sumOf { it.fillersRemoved.coerceAtLeast(0) }
        val totalDurationMs = history.sumOf { it.durationMs.coerceAtLeast(0L) }
        val totalProcessingMs = history.sumOf { it.processingMs.coerceAtLeast(0L) }

        val avgWpm = computeWpm(totalWords, totalDurationMs)

        val typingSeconds = (totalWords.toDouble() / TYPING_WPM_BASELINE.toDouble()) * 60.0
        val speakingSeconds = totalDurationMs.toDouble() / 1000.0
        val timeSavedSeconds = max(0L, (typingSeconds - speakingSeconds).roundToLong())

        val zone = ZoneId.systemDefault()
        val activeDays = history
            .map { Instant.ofEpochMilli(it.timestampMs).atZone(zone).toLocalDate() }
            .toSet()
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val streakDays = computeStreak(activeDays, today)

        return UsageStats(
            totalDictations = totalDictations,
            totalWords = totalWords,
            totalFillersRemoved = totalFillersRemoved,
            totalDurationMs = totalDurationMs,
            totalProcessingMs = totalProcessingMs,
            avgWpm = avgWpm,
            timeSavedSeconds = timeSavedSeconds,
            streakDays = streakDays
        )
    }

    private fun computeStreak(activeDays: Set<LocalDate>, today: LocalDate): Int {
        var cursor = when {
            today in activeDays -> today
            today.minusDays(1) in activeDays -> today.minusDays(1)
            else -> return 0
        }

        var streak = 0
        while (cursor in activeDays) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }
}
