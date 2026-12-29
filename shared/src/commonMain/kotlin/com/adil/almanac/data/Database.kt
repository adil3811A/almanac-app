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
    val summary: String,
    val source: String,
    val url: String,
    val publishedAt: String,
    val topic: String,
    val audioUrl: String?,
    /** The article's paragraphs as a JSON list. Null until it has been opened. */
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

    @Query("SELECT url FROM stories WHERE id = :id")
    suspend fun url(id: Long): String?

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

@Database(entities = [StoryRow::class, ReadRow::class, TagRow::class], version = 3, exportSchema = false)
@ConstructedBy(AlmanacDatabaseConstructor::class)
abstract class AlmanacDatabase : RoomDatabase() {
    abstract fun edition(): EditionDao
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

const val DATABASE_NAME = "almanac.db"

fun RoomDatabase.Builder<AlmanacDatabase>.open(io: CoroutineDispatcher): AlmanacDatabase =
    setDriver(BundledSQLiteDriver()).addMigrations(AddTags, AddPictures).setQueryCoroutineContext(io).build()
