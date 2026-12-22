package com.vaniflow.app

import com.vaniflow.app.core.DictationStatsHelper
import com.vaniflow.app.data.DictationItem
import com.vaniflow.app.data.EngineType
import com.vaniflow.app.data.ToneMode
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DictationStatsHelperTest {

    private val zone = ZoneId.systemDefault()

    @Test
    fun computeWpmHandlesNormalZeroNegativeAndExtremeValues() {
        assertEquals(0, DictationStatsHelper.computeWpm(0, 5000L))
        assertEquals(0, DictationStatsHelper.computeWpm(10, 0L))
        assertEquals(0, DictationStatsHelper.computeWpm(-5, 5000L))
        assertEquals(0, DictationStatsHelper.computeWpm(10, -200L))
        assertEquals(40, DictationStatsHelper.computeWpm(40, 60_000L))
        assertEquals(120, DictationStatsHelper.computeWpm(10, 5_000L))
        // Tiny duration floor avoids absurd instant spikes for 1 word
        assertEquals(120, DictationStatsHelper.computeWpm(1, 5L))
        // Clamped at 320 WPM
        assertEquals(320, DictationStatsHelper.computeWpm(500, 1_000L))
    }

    @Test
    fun computeStatsForEmptyHistoryReturnsZeros() {
        val stats = DictationStatsHelper.computeStats(emptyList())
        assertEquals(0, stats.totalDictations)
        assertEquals(0, stats.totalWords)
        assertEquals(0, stats.totalFillersRemoved)
        assertEquals(0L, stats.totalDurationMs)
        assertEquals(0L, stats.totalProcessingMs)
        assertEquals(0, stats.avgWpm)
        assertEquals(0L, stats.timeSavedSeconds)
        assertEquals(0, stats.streakDays)
    }

    @Test
    fun computeStatsAggregatesTotalsWeightedWpmAndTimeSaved() {
        val today = LocalDate.of(2026, 12, 22)
        val nowMs = dayNoonMs(today)
        val items = listOf(
            sampleItem("1", wordCount = 40, durationMs = 20_000L, processingMs = 150L, fillers = 3, timestampMs = nowMs),
            sampleItem("2", wordCount = 80, durationMs = 40_000L, processingMs = 250L, fillers = 2, timestampMs = nowMs - 3_600_000L)
        )
        val stats = DictationStatsHelper.computeStats(items, nowMs = nowMs)

        assertEquals(2, stats.totalDictations)
        assertEquals(120, stats.totalWords)
        assertEquals(5, stats.totalFillersRemoved)
        assertEquals(60_000L, stats.totalDurationMs)
        assertEquals(400L, stats.totalProcessingMs)
        assertEquals(120, stats.avgWpm)
        // Typing 120 words @ 40 WPM = 180s; spoke 60s -> saved 120s
        assertEquals(120L, stats.timeSavedSeconds)
        assertEquals(1, stats.streakDays)
    }

    @Test
    fun computeStatsClampsTimeSavedToZeroWhenSlowerThanTyping() {
        val today = LocalDate.of(2026, 12, 22)
        val nowMs = dayNoonMs(today)
        val slow = listOf(
            sampleItem("1", wordCount = 10, durationMs = 60_000L, processingMs = 100L, fillers = 0, timestampMs = nowMs)
        )
        val stats = DictationStatsHelper.computeStats(slow, nowMs = nowMs)
        assertEquals(0L, stats.timeSavedSeconds)
        assertEquals(10, stats.avgWpm)
    }

    @Test
    fun computeStreakCountsConsecutiveDaysEndingTodayOrYesterday() {
        val today = LocalDate.of(2026, 12, 22)
        val nowMs = dayNoonMs(today)

        val endingToday = listOf(
            sampleItem("1", 10, 5000L, 100L, 0, dayNoonMs(today)),
            sampleItem("2", 10, 5000L, 100L, 0, dayNoonMs(today) - 1000L), // duplicate day
            sampleItem("3", 10, 5000L, 100L, 0, dayNoonMs(today.minusDays(1))),
            sampleItem("4", 10, 5000L, 100L, 0, dayNoonMs(today.minusDays(2))),
            // gap at day -3
            sampleItem("5", 10, 5000L, 100L, 0, dayNoonMs(today.minusDays(4)))
        )
        assertEquals(3, DictationStatsHelper.computeStats(endingToday, nowMs).streakDays)

        val endingYesterday = listOf(
            sampleItem("1", 10, 5000L, 100L, 0, dayNoonMs(today.minusDays(1))),
            sampleItem("2", 10, 5000L, 100L, 0, dayNoonMs(today.minusDays(2)))
        )
        assertEquals(2, DictationStatsHelper.computeStats(endingYesterday, nowMs).streakDays)

        val brokenStreak = listOf(
            sampleItem("1", 10, 5000L, 100L, 0, dayNoonMs(today.minusDays(2))),
            sampleItem("2", 10, 5000L, 100L, 0, dayNoonMs(today.minusDays(3)))
        )
        assertEquals(0, DictationStatsHelper.computeStats(brokenStreak, nowMs).streakDays)
    }

    private fun dayNoonMs(date: LocalDate): Long {
        return date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
    }

    private fun sampleItem(
        id: String,
        wordCount: Int,
        durationMs: Long,
        processingMs: Long,
        fillers: Int,
        timestampMs: Long
    ): DictationItem {
        return DictationItem(
            id = id,
            rawText = "raw text",
            polishedText = "Polished text.",
            tone = ToneMode.NATURAL,
            engineUsed = EngineType.ON_DEVICE,
            languageCode = "en-IN",
            durationMs = durationMs,
            processingMs = processingMs,
            wordCount = wordCount,
            wpm = DictationStatsHelper.computeWpm(wordCount, durationMs),
            fillersRemoved = fillers,
            timestampMs = timestampMs,
            source = "studio"
        )
    }
}
