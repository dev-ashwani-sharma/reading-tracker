package com.readingtracker.app

import java.time.*
import org.junit.Assert.assertEquals
import org.junit.Test

class StatsTest {
    private val today = LocalDate.of(2026, 1, 2)

    @Test fun streakCrossesYearAndSurvivesUntilMidnight() {
        val days = setOf(LocalDate.of(2025, 12, 31), LocalDate.of(2026, 1, 1))
        assertEquals(2 to 2, streaks(days, today))
        assertEquals(0 to 2, streaks(days, today.plusDays(1)))
    }

    @Test fun sessionCrossingMidnightCountsOnEndDay() {
        val end = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() + 600_000
        val s = Session(bookId = 1, startedAt = end - 1_200_000, startPage = 1, endedAt = end, endPage = 11)
        assertEquals(Summary(20, 10, 1, 1), summary(listOf(s), today, today, ZoneOffset.UTC))
    }
}
