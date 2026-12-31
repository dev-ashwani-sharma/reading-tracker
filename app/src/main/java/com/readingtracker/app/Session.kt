package com.readingtracker.app

import androidx.room.*

@Entity(
    foreignKeys = [ForeignKey(Book::class, ["id"], ["bookId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("bookId"), Index("endedAt")]
)
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val startedAt: Long,
    val startPage: Int,
    val endedAt: Long? = null,
    val endPage: Int? = null,
    val pausedAt: Long? = null,
    val pausedMs: Long = 0
) {
    /** Derived from timestamps, so it survives process death and reboot. */
    fun activeMs(now: Long): Long =
        ((endedAt ?: pausedAt ?: now) - startedAt - pausedMs).coerceAtLeast(0)

    val pagesRead: Int get() = endPage?.minus(startPage) ?: 0

    fun pause(now: Long) = if (pausedAt == null) copy(pausedAt = now) else this

    fun resume(now: Long) =
        pausedAt?.let { copy(pausedAt = null, pausedMs = pausedMs + now - it) } ?: this

    fun finish(now: Long, page: Int) = resume(now).copy(
        // Time spent paused just before finishing is counted as paused.
        endedAt = now, endPage = page
    )
}
