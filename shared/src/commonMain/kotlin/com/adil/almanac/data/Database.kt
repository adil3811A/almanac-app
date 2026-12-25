package com.adil.almanac.data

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
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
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
    /** Paragraphs as a JSON list. Null until the full story has been fetched. */
    val body: String? = null,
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

@Database(entities = [StoryRow::class, ReadRow::class, TagRow::class], version = 1, exportSchema = false)
@ConstructedBy(AlmanacDatabaseConstructor::class)
abstract class AlmanacDatabase : RoomDatabase() {
    abstract fun edition(): EditionDao
}

@Suppress("KotlinNoActualForExpect")
expect object AlmanacDatabaseConstructor : RoomDatabaseConstructor<AlmanacDatabase> {
    override fun initialize(): AlmanacDatabase
}

const val DATABASE_NAME = "almanac.db"

fun RoomDatabase.Builder<AlmanacDatabase>.open(io: CoroutineDispatcher): AlmanacDatabase =
    setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(io).build()
