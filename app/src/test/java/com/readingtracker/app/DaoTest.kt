package com.readingtracker.app

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class DaoTest {
    private fun open() = Room.databaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(), Db::class.java, "test.db"
    ).build()

    private val book = Book(id = 1, title = "T", author = "A", totalPages = 100, currentPage = 10)

    @Test fun activeSessionSurvivesReopenAndIsNotDuplicated() = runBlocking {
        var db = open()
        db.dao().addBook(book)
        db.dao().start(book, 1000)
        db.dao().start(book, 2000)
        db.close()
        db = open()
        assertEquals(1, db.dao().sessions(1).first().size)
        assertEquals(1000L, db.dao().active(1)!!.startedAt)
        db.close()
    }

    @Test fun finishMovesPageAndDeleteRestoresIt() = runBlocking {
        val db = open()
        val dao = db.dao()
        dao.addBook(book)
        dao.start(book, 1000)
        dao.finish(dao.active(1)!!, 25, 5000)
        assertEquals(25, dao.page(1))
        dao.remove(dao.sessions(1).first().single())
        assertEquals(10, dao.page(1))
        db.close()
    }
}
