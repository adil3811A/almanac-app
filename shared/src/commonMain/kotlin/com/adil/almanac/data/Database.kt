package com.adil.almanac.data

import androidx.room3.ColumnInfo
import androidx.room3.ConstructedBy
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.room3.Transaction
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "stories")
data class StoryRow(
    @PrimaryKey val id: Long,
    val date: String,
    val rank: Int,
    val title: String,
    val text: String,
    val source: String,
    val url: String,
    val publishedAt: String,
    val topic: String,
    val audioUrl: String?,
    /** The article's paragraphs as a JSON list. Null until it has been read. */
    val body: String? = null,
    /** A JSON list. */
    @ColumnInfo(defaultValue = "[]") val tags: String = "[]",
    val imageUrl: String? = null,
)

/** Kept apart from the stories, so a rebuilt edition never loses reading progress. */
@Entity(tableName = "reads")
data class ReadRow(@PrimaryKey val storyId: Long)

/** The one saved edition's tag, sent back to ask "anything new?". */
@Entity(tableName = "edition_tag")
data class TagRow(val etag: String?, @PrimaryKey val id: Int = 0)

/** A summary written on this phone, and the model that wrote it. */
@Entity(tableName = "summaries")
data class SummaryRow(@PrimaryKey val storyId: Long, val model: String, val text: String)

@Dao
interface SummaryDao {
    @Query("SELECT * FROM summaries WHERE storyId = :story")
    suspend fun find(story: Long): SummaryRow?

    @Query("SELECT * FROM summaries")
    suspend fun all(): List<SummaryRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(row: SummaryRow)

    @Query("DELETE FROM summaries WHERE storyId != :story AND storyId NOT IN (SELECT id FROM stories)")
    suspend fun forgetOthers(story: Long)

    /** Summaries of stories that have left the edition go. */
    @Transaction
    suspend fun save(row: SummaryRow) {
        insert(row)
        forgetOthers(row.storyId)
    }
}

@Dao
interface EditionDao {
    @Query("SELECT * FROM stories ORDER BY rank")
    fun watchStories(): Flow<List<StoryRow>>

    @Query("SELECT storyId FROM reads")
    fun watchReads(): Flow<List<Long>>

    @Query("SELECT * FROM stories ORDER BY rank")
    suspend fun stories(): List<StoryRow>

    @Query("SELECT etag FROM edition_tag")
    suspend fun etag(): String?

    @Query("SELECT body FROM stories WHERE id = :id")
    suspend fun body(id: Long): String?

    @Query("UPDATE stories SET body = :body WHERE id = :id")
    suspend fun saveBody(id: Long, body: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markRead(row: ReadRow)

    @Query("DELETE FROM stories")
    suspend fun clearStories()

    @Insert
    suspend fun insertStories(rows: List<StoryRow>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveTag(row: TagRow)

    @Transaction
    suspend fun replaceEdition(rows: List<StoryRow>, etag: String?) {
        clearStories()
        insertStories(rows)
        saveTag(TagRow(etag))
    }
}

@Database(entities = [StoryRow::class, ReadRow::class, TagRow::class, SummaryRow::class], version = 6, exportSchema = false)
@ConstructedBy(AlmanacDatabaseConstructor::class)
abstract class AlmanacDatabase : RoomDatabase() {
    abstract fun edition(): EditionDao
    abstract fun summaries(): SummaryDao
}

@Suppress("KotlinNoActualForExpect")
expect object AlmanacDatabaseConstructor : RoomDatabaseConstructor<AlmanacDatabase> {
    override fun initialize(): AlmanacDatabase
}

/** Adds the tags. Reading progress is kept. */
private object AddTags : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) =
        connection.execSQL("ALTER TABLE stories ADD COLUMN tags TEXT NOT NULL DEFAULT '[]'")
}

/**
 * Adds the pictures. Reading progress is kept. The tag is forgotten: with it the backend would answer
 * "nothing new", and the saved edition would never get its pictures.
 */
internal object AddPictures : Migration(2, 3) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE stories ADD COLUMN imageUrl TEXT")
        connection.execSQL("DELETE FROM edition_tag")
    }
}

/** The backend sends one short text for each story now, and no full story. Reading progress is kept. */
internal object OneText : Migration(3, 4) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE stories RENAME COLUMN summary TO text")
        connection.execSQL("ALTER TABLE stories DROP COLUMN body")
    }
}

/** Room compares this with [SummaryRow], so both must say the same. */
internal object AddSummaries : Migration(4, 5) {
    override suspend fun migrate(connection: SQLiteConnection) = connection.execSQL(
        "CREATE TABLE IF NOT EXISTS `summaries` " +
            "(`storyId` INTEGER NOT NULL, `model` TEXT NOT NULL, `text` TEXT NOT NULL, PRIMARY KEY(`storyId`))",
    )
}

/** Articles are kept again, now read by the phone itself. */
internal object AddArticles : Migration(5, 6) {
    override suspend fun migrate(connection: SQLiteConnection) =
        connection.execSQL("ALTER TABLE stories ADD COLUMN body TEXT")
}

const val DATABASE_NAME = "almanac.db"

fun RoomDatabase.Builder<AlmanacDatabase>.open(io: CoroutineDispatcher): AlmanacDatabase =
    setDriver(BundledSQLiteDriver()).addMigrations(AddTags, AddPictures, OneText, AddSummaries, AddArticles).setQueryCoroutineContext(io).build()
