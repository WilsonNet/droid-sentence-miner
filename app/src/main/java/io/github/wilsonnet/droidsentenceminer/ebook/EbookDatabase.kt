package io.github.wilsonnet.droidsentenceminer.ebook

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/**
 * One imported ebook. Positions count characters the way the reader does (letters and digits,
 * furigana left out), so they survive font and layout changes.
 *
 * @property id auto-generated book ID.
 * @property title the book's title.
 * @property author the book's first author, may be empty.
 * @property language the book's `dc:language`, may be empty.
 * @property dirPath folder the archive was extracted into.
 * @property coverPath cover thumbnail JPEG, null when the book has none.
 * @property spineJson JSON array of the content documents' archive paths, in reading order.
 * @property tocJson JSON array of [TocEntry].
 * @property isRightToLeft whether the book declares right-to-left page progression (tategaki).
 * @property totalChars characters in the whole book, 0 until the reader has counted them.
 * @property positionChars characters before the reading position.
 * @property bookmarkChars the bookmark's position, -1 when there is none.
 * @property readMs time spent reading this book.
 * @property charsRead characters read forward in this book (rereads and skips left out).
 * @property addedAt epoch ms of the import.
 * @property lastReadAt epoch ms of the last reading session or import.
 * @property sourceKey the Public Library source key (`gutenberg:1342`) of a downloaded book, null for imports.
 */
@Entity(tableName = "ebooks")
data class EbookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val author: String,
    val language: String,
    val dirPath: String,
    val coverPath: String?,
    val spineJson: String,
    val tocJson: String,
    val isRightToLeft: Boolean,
    val totalChars: Int = 0,
    val positionChars: Int = 0,
    val bookmarkChars: Int = -1,
    val readMs: Long = 0,
    val charsRead: Int = 0,
    val addedAt: Long,
    val lastReadAt: Long,
    val sourceKey: String? = null,
)

/**
 * Reading time and characters per book and day, for the reading speed and daily totals.
 *
 * @property day local date, `yyyy-MM-dd`.
 * @property bookId the book read.
 * @property ms time read that day.
 * @property chars characters read that day.
 */
@Entity(tableName = "ebook_reading_days", primaryKeys = ["day", "bookId"])
data class ReadingDayEntity(val day: String, val bookId: Long, val ms: Long, val chars: Int)

/** A day's reading across all books. */
data class ReadingDayTotal(
    /** Total time read. */
    val ms: Long,
    /** Total characters read. */
    val chars: Int,
)

/** Library rows, progress and reading statistics. */
@Dao
interface EbookDao {
    /** All books, most recently read first. */
    @Query("SELECT * FROM ebooks ORDER BY lastReadAt DESC, addedAt DESC")
    fun observeBooks(): Flow<List<EbookEntity>>

    /** One book, or null. */
    @Query("SELECT * FROM ebooks WHERE id = :id")
    suspend fun book(id: Long): EbookEntity?

    /** Adds a book and returns its ID. */
    @Insert
    suspend fun insert(book: EbookEntity): Long

    /** Saves the reading position. */
    @Query("UPDATE ebooks SET positionChars = :position, lastReadAt = :readAt WHERE id = :id")
    suspend fun updatePosition(id: Long, position: Int, readAt: Long)

    /** Saves the character count the reader measured. */
    @Query("UPDATE ebooks SET totalChars = :total WHERE id = :id")
    suspend fun updateTotal(id: Long, total: Int)

    /** Sets the bookmark (-1 removes it). */
    @Query("UPDATE ebooks SET bookmarkChars = :position WHERE id = :id")
    suspend fun updateBookmark(id: Long, position: Int)

    /** Adds a stretch of reading to the book's totals. */
    @Query("UPDATE ebooks SET readMs = readMs + :ms, charsRead = charsRead + :chars WHERE id = :id")
    suspend fun addReading(id: Long, ms: Long, chars: Int)

    /** Removes a book. */
    @Query("DELETE FROM ebooks WHERE id = :id")
    suspend fun delete(id: Long)
}

/** Reading statistics per day and book. */
@Dao
interface ReadingDayDao {
    /** Creates the day row if needed (SQLite on API 26 has no upsert). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDay(day: ReadingDayEntity)

    /** Adds a stretch of reading to a day row. */
    @Query("UPDATE ebook_reading_days SET ms = ms + :ms, chars = chars + :chars WHERE day = :day AND bookId = :bookId")
    suspend fun addToDay(day: String, bookId: Long, ms: Long, chars: Int)

    /** A day's totals across books. */
    @Query("SELECT COALESCE(SUM(ms), 0) AS ms, COALESCE(SUM(chars), 0) AS chars FROM ebook_reading_days WHERE day = :day")
    fun observeDay(day: String): Flow<ReadingDayTotal>

    /** Removes a book's statistics. */
    @Query("DELETE FROM ebook_reading_days WHERE bookId = :id")
    suspend fun deleteDays(id: Long)
}

/** `ebooks.db`, separate from `dict.db` (destructive migrations) like the manga library. */
@Database(entities = [EbookEntity::class, ReadingDayEntity::class], version = 2, exportSchema = false)
abstract class EbookDatabase : RoomDatabase() {
    /** The library DAO. */
    abstract fun dao(): EbookDao

    /** The reading statistics DAO. */
    abstract fun days(): ReadingDayDao

    /** Opens the database. */
    companion object {
        // 2: books downloaded from the Public Library remember their source key.
        private val ADD_SOURCE_KEY =
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE ebooks ADD COLUMN sourceKey TEXT")
                }
            }

        /** Opens or creates `ebooks.db`. */
        fun build(context: Context): EbookDatabase {
            val builder = Room.databaseBuilder(context.applicationContext, EbookDatabase::class.java, "ebooks.db")
            return builder.addMigrations(ADD_SOURCE_KEY).build()
        }
    }
}
