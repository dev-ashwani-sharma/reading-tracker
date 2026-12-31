package com.readingtracker.app

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionTest {
    private val s = Session(bookId = 1, startedAt = 0, startPage = 45)

    @Test fun pausedTimeIsExcluded() {
        val done = s.pause(100).resume(160).finish(200, 78)
        assertEquals(140L, done.activeMs(999))
        assertEquals(60L, done.pausedMs)
        assertEquals(33, done.pagesRead)
    }

    @Test fun finishingWhilePaused() = assertEquals(100L, s.pause(100).finish(500, 50).activeMs(999))

    @Test fun repeatedPauseKeepsFirstTime() = assertEquals(10L, s.pause(10).pause(50).activeMs(90))
}
