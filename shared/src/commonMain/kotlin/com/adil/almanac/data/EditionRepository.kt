package com.adil.almanac.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The saved edition is the only thing the screens see. The network just updates it.
 *
 * [sample] gives a saved response for builds that must work without the backend.
 */
class EditionRepository(
    private val api: AlmanacApi,
    private val dao: EditionDao,
    private val articles: ArticleReader,
    private val sample: (suspend () -> String)? = null,
    private val worker: CoroutineDispatcher = Dispatchers.Default,
) {
    private val refreshing = Mutex()

    /** Null until an edition has been saved. */
    val edition: Flow<Edition?> = combine(dao.watchStories(), dao.watchReads()) { rows, reads ->
        val read = reads.toSet()
        rows.firstOrNull()?.let { first -> Edition(first.date, rows.map { it.toStory(it.id in read) }) }
    }.distinctUntilChanged().flowOn(worker)

    /** Returns false if the backend couldn't be reached. The saved edition stays as it was. */
    suspend fun refresh(): Boolean = withContext(worker) {
        refreshing.withLock {
            val reached = attempt {
                val saved = dao.stories()
                val fetched = api.today(if (saved.isEmpty()) null else dao.etag())
                if (fetched != null) save(fetched.edition, fetched.etag, saved)
            }
            if (!reached && sample != null && dao.stories().isEmpty()) {
                attempt { save(AlmanacJson.decodeFromString(sample.invoke()), etag = null, saved = emptyList()) }
            }
            reached
        }
    }

    /**
     * The whole article, or null if it can't be read. Fetched only when the reader opens a story, never
     * ahead of time, and then kept on the phone with the edition.
     */
    suspend fun body(id: Long): List<String>? = withContext(worker) {
        val saved = dao.body(id)?.let { AlmanacJson.decodeFromString<List<String>>(it) }
        if (!saved.isNullOrEmpty()) return@withContext saved
        val read = dao.url(id)?.let { article(it) }
        if (!read.isNullOrEmpty()) dao.saveBody(id, AlmanacJson.encodeToString(read))
        read
    }

    private suspend fun article(url: String): List<String>? {
        var read: List<String>? = null
        attempt { read = articles.read(url) }
        return read
    }

    /**
     * A story asked for from outside the app, with its text. An alert can be newer than the saved edition,
     * or about a story that has left it. Null if it can't be found.
     */
    suspend fun story(id: Long): Pair<Story, List<String>>? = withContext(worker) {
        suspend fun saved() = edition.first()?.stories?.find { it.id == id }
        val story = saved() ?: run {
            refresh()
            saved()
        }
        if (story != null) return@withContext story to body(id).orEmpty()
        var found: Pair<Story, List<String>>? = null
        attempt {
            val dto = api.story(id)
            found = dto.toRow(date = "").toStory(read = false) to emptyList()
        }
        found?.let { (outside, _) -> outside to article(outside.url).orEmpty() }
    }

    suspend fun markRead(id: Long) = dao.markRead(ReadRow(id))

    private suspend fun save(edition: EditionDto, etag: String?, saved: List<StoryRow>) {
        val old = saved.associateBy { it.id }
        val rows = edition.stories.distinctBy { it.id }.map { story ->
            val row = story.toRow(edition.date)
            // Keep the full story unless the backend has rewritten this one.
            val before = old[row.id]
            if (before?.title == row.title && before.summary == row.summary) row.copy(body = before.body) else row
        }
        dao.replaceEdition(rows, etag)
    }

    private fun StoryRow.toStory(read: Boolean) = Story(
        id, rank, title, summary, source, url, publishedAt, topic,
        audioUrl = audioUrl?.takeIf { it.isNotBlank() }?.let(api::address),
        read = read, tags = AlmanacJson.decodeFromString(tags), imageUrl = imageUrl,
    )

    private inline fun attempt(block: () -> Unit): Boolean = try {
        block()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }
}

private fun StoryDto.toRow(date: String) =
    StoryRow(id, date, rank, title, text.ifEmpty { summary }, source, url, publishedAt, topic, audioUrl, tags = AlmanacJson.encodeToString(tags), imageUrl = imageUrl)
