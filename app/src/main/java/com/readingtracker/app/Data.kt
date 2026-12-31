package com.readingtracker.app

import android.content.Context
import androidx.room.*
import dagger.*
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import javax.inject.Singleton

@Entity
data class Book(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val author: String,
    val totalPages: Int,
    val currentPage: Int = 0
)

@Dao
interface ReadingDao {
    @Query("SELECT * FROM Book ORDER BY id DESC") fun books(): Flow<List<Book>>
    @Query("SELECT * FROM Session ORDER BY startedAt DESC") fun sessions(): Flow<List<Session>>
    @Query("SELECT * FROM Session WHERE endedAt IS NULL LIMIT 1") suspend fun active(): Session?
    @Insert suspend fun addBook(book: Book)
    @Insert suspend fun insert(session: Session)
    @Update suspend fun update(session: Session)
    @Query("UPDATE Book SET currentPage = :page WHERE id = :id") suspend fun setPage(id: Long, page: Int)

    @Delete suspend fun delete(session: Session)
    @Query("SELECT endPage FROM Session WHERE bookId = :id AND endedAt IS NOT NULL ORDER BY endedAt DESC LIMIT 1")
    suspend fun lastPage(id: Long): Int?
    @Query("SELECT currentPage FROM Book WHERE id = :id") suspend fun page(id: Long): Int

    @Transaction suspend fun save(session: Session) {
        if (session.id == 0L) {
            insert(session)
            val last = lastPage(session.bookId) ?: return
            if (last > page(session.bookId)) setPage(session.bookId, last)
        } else {
            update(session)
            lastPage(session.bookId)?.let { setPage(session.bookId, it) }
        }
    }

    @Transaction suspend fun remove(session: Session) {
        delete(session)
        setPage(session.bookId, lastPage(session.bookId) ?: session.startPage)
    }

    /** Transaction prevents two active sessions from a double tap. */
    @Transaction suspend fun start(book: Book, now: Long) {
        if (active() == null) insert(Session(bookId = book.id, startedAt = now, startPage = book.currentPage))
    }

    @Transaction suspend fun finish(session: Session, page: Int, now: Long) {
        update(session.finish(now, page))
        setPage(session.bookId, page)
    }
}

@Database(entities = [Book::class, Session::class], version = 1)
abstract class Db : RoomDatabase() { abstract fun dao(): ReadingDao }

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides @Singleton
    fun db(@ApplicationContext context: Context): Db =
        Room.databaseBuilder(context, Db::class.java, "reading.db").build()

    @Provides fun dao(db: Db): ReadingDao = db.dao()
}
