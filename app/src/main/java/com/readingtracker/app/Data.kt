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
    val currentPage: Int = 0,
    val profileId: Long = 1,
    val coverUrl: String? = null
)

@Entity
data class Profile(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String)

@Dao
interface ReadingDao {
    @Query("SELECT * FROM Profile ORDER BY name") fun profiles(): Flow<List<Profile>>
    @Insert suspend fun addProfile(profile: Profile): Long
    @Query("SELECT * FROM Book WHERE profileId = :p ORDER BY id DESC") fun books(p: Long): Flow<List<Book>>
    @Query("SELECT s.* FROM Session s JOIN Book b ON s.bookId = b.id WHERE b.profileId = :p ORDER BY s.startedAt DESC")
    fun sessions(p: Long): Flow<List<Session>>
    @Query("SELECT s.* FROM Session s JOIN Book b ON s.bookId = b.id WHERE b.profileId = :p AND s.endedAt IS NULL LIMIT 1")
    suspend fun active(p: Long): Session?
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
        if (active(book.profileId) == null) insert(Session(bookId = book.id, startedAt = now, startPage = book.currentPage))
    }

    @Transaction suspend fun finish(session: Session, page: Int, now: Long) {
        update(session.finish(now, page))
        setPage(session.bookId, page)
    }
}

@Database(entities = [Book::class, Session::class, Profile::class], version = 2)
abstract class Db : RoomDatabase() { abstract fun dao(): ReadingDao }

/** Keeps data from earlier versions under a reader called "Me". */
val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `Profile` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL)")
        db.execSQL("ALTER TABLE Book ADD COLUMN profileId INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE Book ADD COLUMN coverUrl TEXT")
        db.execSQL("INSERT INTO Profile (id, name) VALUES (1, 'Me')")
    }
}

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides @Singleton
    fun db(@ApplicationContext context: Context): Db =
        Room.databaseBuilder(context, Db::class.java, "reading.db").addMigrations(MIGRATION_1_2).build()

    @Provides fun dao(db: Db): ReadingDao = db.dao()
}
