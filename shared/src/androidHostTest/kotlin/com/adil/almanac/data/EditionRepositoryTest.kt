package com.adil.almanac.data

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.io.File
import java.io.IOException
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

private val sampleJson = File("../androidApp/src/sample/assets/sample-edition.json").readText()

private fun edition(vararg titles: Pair<Long, String>) = titles.toList()
    .mapIndexed { i, (id, title) -> """{"id":$id,"title":"$title","rank":${i + 1}}""" }
    .joinToString(",", """{"date":"2026-12-26","stories":[""", "]}")

class EditionRepositoryTest {
    private val dao = FakeDao()

    private fun repository(sample: String? = null, handler: MockRequestHandler) = EditionRepository(
        AlmanacApi(HttpClient(MockEngine(handler)), "http://test"),
        dao,
        sample?.let { { it } },
    )

    private val audio = """{"date":"2026-12-26","stories":[
        {"id":1,"title":"A","audio_url":"/audio/1.mp3"},
        {"id":2,"title":"B","audio_url":"https://cdn.test/2.mp3"},
        {"id":3,"title":"C","audio_url":null},{"id":4,"title":"D","audio_url":""},{"id":5,"title":"E"}]}"""

    @Test
    fun findsTheAudioAndLeavesOutStoriesWithoutAny() = runTest {
        val repository = repository { respond(audio) }
        repository.refresh()
        assertEquals(
            listOf("http://test/audio/1.mp3", "https://cdn.test/2.mp3", null, null, null),
            repository.edition.first()!!.stories.map { it.audioUrl },
        )
    }

    @Test
    fun findsAStoryThatHasLeftTheEdition() = runTest {
        val repository = repository { request ->
            when (request.url.encodedPath) {
                "/v1/edition/today" -> respond(edition(1L to "A"))
                "/v1/stories/7" -> respond("""{"id":7,"title":"Old","text":"One.","audio_url":"/audio/7.mp3"}""")
                else -> respond("", HttpStatusCode.NotFound)
            }
        }
        val story = repository.story(7)!!
        assertEquals("Old", story.title)
        assertEquals("http://test/audio/7.mp3", story.audioUrl)
        assertEquals("One.", story.text)
        assertNull(repository.story(8))
        // It doesn't slip into today's list.
        assertEquals(listOf(1L), repository.edition.first()!!.stories.map { it.id })
    }

    @Test
    fun savesARealResponse() = runTest {
        val repository = repository { respond(sampleJson) }
        assertNull(repository.edition.first())
        assertTrue(repository.refresh())
        val edition = repository.edition.first()!!
        assertEquals("2026-12-25", edition.date)
        assertEquals((1..50).toList(), edition.stories.map { it.rank })
        assertTrue(edition.stories.none { it.read || it.title.isBlank() || it.publishedAt.isBlank() })
    }

    @Test
    fun survivesUnknownMissingAndNullFields() = runTest {
        val json = """{"date":"2026-12-26","new":{"a":1},"stories":[{"id":1,"title":"T","text":null,"summary":null,"tags":["x"]}]}"""
        assertTrue(repository { respond(json) }.refresh())
        assertEquals("", dao.stories().single().text)
    }

    @Test
    fun sendsTheTagBackAndKeepsTheEditionWhenUnchanged() = runTest {
        val tags = mutableListOf<String?>()
        val repository = repository { request ->
            tags += request.headers[HttpHeaders.IfNoneMatch]
            if (tags.size == 1) respond(edition(1L to "A"), headers = headersOf(HttpHeaders.ETag, "W/\"x\""))
            else respond("", HttpStatusCode.NotModified)
        }
        assertTrue(repository.refresh())
        assertTrue(repository.refresh())
        assertEquals(listOf(null, "W/\"x\""), tags)
        assertEquals("A", dao.stories().single().title)
    }

    @Test
    fun keepsTheSavedEditionWhenTheBackendFails() = runTest {
        var answer: () -> String = { edition(1L to "A") }
        val repository = repository(sample = sampleJson) { respond(answer()) }
        assertTrue(repository.refresh())
        answer = { throw IOException("offline") }
        assertFalse(repository.refresh())
        answer = { "<html>not json</html>" }
        assertFalse(repository.refresh())
        assertEquals("A", dao.stories().single().title)
    }

    @Test
    fun usesTheSampleOnlyWhenNothingIsSaved() = runTest {
        val repository = repository(sample = sampleJson) { throw IOException("offline") }
        assertFalse(repository.refresh())
        assertEquals(50, dao.stories().size)
    }

    @Test
    fun readingProgressSurvivesANewEdition() = runTest {
        var titles = arrayOf(1L to "A", 2L to "B")
        val repository = repository { respond(edition(*titles)) }
        repository.refresh()
        repository.markRead(1)
        titles = arrayOf(3L to "C", 1L to "A", 2L to "B rewritten")
        repository.refresh()
        assertEquals(listOf(false, true, false), repository.edition.first()!!.stories.map { it.read })
    }

    @Test
    fun readsTheTextOfBothBackends() = runTest {
        val json = """{"date":"2026-12-29","stories":[{"id":1,"title":"A","rank":1,"text":"New.","summary":"Old."},
            {"id":2,"title":"B","rank":2,"summary":"Old."},{"id":3,"title":"C","rank":3,"text":"New."},
            {"id":4,"title":"D","rank":4,"text":"","summary":""}]}"""
        val repository = repository { respond(json) }
        repository.refresh()
        assertEquals(listOf("New.", "Old.", "New.", ""), repository.edition.first()!!.stories.map { it.text })
    }

    @Test
    fun picturesAreOptional() = runTest {
        val json = """{"date":"2026-12-26","stories":[{"id":1,"title":"A","rank":1,"image_url":"https://a.com/p.jpg"},
            {"id":2,"title":"B","rank":2,"image_url":null},{"id":3,"title":"C","rank":3}]}"""
        val repository = repository { respond(json) }
        assertTrue(repository.refresh())
        assertEquals(listOf("https://a.com/p.jpg", null, null), repository.edition.first()!!.stories.map { it.imageUrl })
    }

    /** Runs on the commands only: the phone's own SQLite isn't available in this test. */
    @Test
    fun theUpdatesKeepReadingProgress() = runTest {
        assertEquals(listOf("ALTER TABLE stories ADD COLUMN imageUrl TEXT", "DELETE FROM edition_tag"), commandsOf(AddPictures))
        assertEquals(
            listOf("ALTER TABLE stories RENAME COLUMN summary TO text", "ALTER TABLE stories DROP COLUMN body"),
            commandsOf(OneText),
        )
        // The same words as Room's own, or the app would close on its first start after the update.
        assertEquals(
            listOf("CREATE TABLE IF NOT EXISTS `summaries` (`storyId` INTEGER NOT NULL, `model` TEXT NOT NULL, `text` TEXT NOT NULL, PRIMARY KEY(`storyId`))"),
            commandsOf(AddSummaries),
        )
    }

    private suspend fun commandsOf(update: Migration): List<String> {
        val commands = mutableListOf<String>()
        update.migrate(object : SQLiteConnection {
            override fun prepare(sql: String): SQLiteStatement {
                commands += sql
                return Proxy.newProxyInstance(javaClass.classLoader, arrayOf(SQLiteStatement::class.java)) { _, method, _ ->
                    if (method.returnType == Boolean::class.java) false else null
                } as SQLiteStatement
            }
            override fun close() = Unit
        })
        return commands
    }

    @Test
    fun aStoryThatCannotBeFetchedIsNull() = runTest {
        assertNull(repository { respond("", HttpStatusCode.NotFound) }.story(9))
    }
}

private class FakeDao : EditionDao {
    private val rows = MutableStateFlow(emptyList<StoryRow>())
    private val reads = MutableStateFlow(emptyList<Long>())
    private var tag: String? = null

    override fun watchStories(): Flow<List<StoryRow>> = rows
    override fun watchReads(): Flow<List<Long>> = reads
    override suspend fun stories() = rows.value
    override suspend fun etag() = tag
    override suspend fun markRead(row: ReadRow) { reads.value += row.storyId }
    override suspend fun clearStories() { rows.value = emptyList() }
    override suspend fun insertStories(rows: List<StoryRow>) { this.rows.value = rows.sortedBy { it.rank } }
    override suspend fun saveTag(row: TagRow) { tag = row.etag }
}
