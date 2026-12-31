package com.readingtracker.app

import java.time.*

data class Summary(val minutes: Long, val pages: Int, val sessions: Int, val days: Int)

fun Session.day(zone: ZoneId): LocalDate = Instant.ofEpochMilli(endedAt ?: startedAt).atZone(zone).toLocalDate()

/** Finished sessions between two dates, inclusive. */
fun summary(all: List<Session>, from: LocalDate, to: LocalDate, zone: ZoneId): Summary {
    val s = all.filter { it.endedAt != null && it.day(zone) in from..to }
    return Summary(
        s.sumOf { it.activeMs(0) } / 60000, s.sumOf { it.pagesRead },
        s.size, s.map { it.day(zone) }.distinct().size
    )
}

/** Current streak (still alive if the last read day was yesterday) and longest streak. */
fun streaks(days: Set<LocalDate>, today: LocalDate): Pair<Int, Int> {
    var longest = 0
    var run = 0
    var previous: LocalDate? = null
    for (d in days.sorted()) {
        run = if (previous?.plusDays(1) == d) run + 1 else 1
        longest = maxOf(longest, run)
        previous = d
    }
    val alive = previous != null && previous >= today.minusDays(1)
    return (if (alive) run else 0) to longest
}
