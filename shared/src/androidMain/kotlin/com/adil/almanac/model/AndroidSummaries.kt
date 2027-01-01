package com.adil.almanac.model

import android.app.ActivityManager
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.OpenableColumns
import com.adil.almanac.data.SummaryDao
import com.adil.almanac.data.SummaryRow
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlin.math.ceil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/** Where reports about summaries go. While it is empty, the Report button is hidden. */
private const val REPORTS = ""

private const val ENDING = ".litertlm"

/** The first bytes of every LiteRT-LM file. */
private val Signature = "LITERTLM".encodeToByteArray()

private class NotAdded(val problem: Problem) : Exception()

/** Only 64-bit phones can run a model. */
fun canSummarise() = Build.SUPPORTED_64_BIT_ABIS.any { it == "arm64-v8a" || it == "x86_64" }

/**
 * Keeps the models in the app's own folder, one file each, named after its id. A model counts as being
 * on the phone only once it has been tried out: then its name is written down too. Use it from the main thread.
 */
class AndroidSummaries(
    private val context: Context,
    private val saved: SummaryDao,
    /** The article's paragraphs. Empty if its site doesn't let apps read it, null if it can't be reached. */
    private val read: suspend (id: Long, url: String) -> List<String>?,
) : Summaries {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val downloads = context.getSystemService(DownloadManager::class.java)
    private val notes = context.getSharedPreferences("models", Context.MODE_PRIVATE)
    private val runner = ModelRunner(context, scope)

    override val state = MutableStateFlow(ModelState())
    override val arrived = MutableStateFlow(0L)
    override val canReport = REPORTS.isNotEmpty()

    /** Opens the phone's file picker. Set by the screen, which then calls [bring]. */
    var picker: (() -> Unit)? = null

    private var offers = emptyList<Offer>()
    private lateinit var folder: File
    private var adding: Job? = null
    private var writing: Job? = null
    private val stories = mutableMapOf<Long, MutableStateFlow<Summary>>()

    private val ready = scope.launch {
        withContext(Dispatchers.IO) {
            folder = (context.getExternalFilesDir("models") ?: context.filesDir.resolve("models")).apply { mkdirs() }
            offers = loadOffers()
            // Left behind by an import or a removal that was cut short.
            val coming = notes.getString(COMING, null)
            folder.listFiles()?.forEach {
                val id = it.name.substringBeforeLast('.')
                if (id != coming && nameOf(id) == null) it.delete()
            }
        }
        refresh()
        goOn()
    }

    private fun fileOf(id: String) = folder.resolve(id + ENDING)
    private fun cacheOf(id: String) = context.cacheDir.resolve("model-$id")
    private fun nameOf(id: String) = notes.getString(NAME + id, null)

    private val memoryGb by lazy {
        val memory = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
        // An 8 GB phone reports a little less than 8.
        ceil(memory.totalMem / (1024.0 * 1024 * 1024)).toInt()
    }

    private suspend fun refresh() {
        val here = withContext(Dispatchers.IO) {
            notes.all.keys.filter { it.startsWith(NAME) }.map { it.removePrefix(NAME) }
                .filter { fileOf(it).exists() }.associateWith { fileOf(it).length() }
        }
        val best = bestOf(offers, memoryGb)?.id
        val offered = offers.map { Model(it.id, it.name, it.note, it.bytes, it.id == best, it.id in here) }
        // The reader's own, and those that are no longer offered.
        val others = here.filterKeys { id -> offers.none { it.id == id } }.map { (id, bytes) ->
            Model(id, nameOf(id).orEmpty(), "", bytes, here = true)
        }
        val models = offered + others
        val wish = notes.getString(IN_USE, null)
        val inUse = models.find { it.here && it.id == wish } ?: models.find { it.here }
        state.update { it.copy(models = models, inUse = inUse) }
    }

    // Adding a model

    override fun download(model: Model) = add(model) {
        val offer = offers.first { it.id == model.id }
        val part = folder.resolve(model.id + PART)
        withContext(Dispatchers.IO) {
            part.delete()
            checkSpace(offer.bytes)
        }
        val request = DownloadManager.Request(Uri.parse(offer.url))
            .setTitle("Almanac: ${offer.name}")
            .setDestinationUri(Uri.fromFile(part))
            .setAllowedOverMetered(false)
        // Together, or a Cancel in between would leave a download that nobody knows.
        val id = withContext(NonCancellable + Dispatchers.IO) {
            downloads.enqueue(request).also { notes.edit().putString(COMING, model.id).putLong(DOWNLOAD, it).apply() }
        }
        follow(offer, id)
    }

    /** A download goes on while the app is closed. This picks it up again. */
    private fun goOn() {
        val coming = notes.getString(COMING, null) ?: return
        val offer = offers.find { it.id == coming }
        if (offer == null) {
            // An update of the app has taken it off the list.
            scope.launch { forget(coming) }
            return
        }
        val model = state.value.models.first { it.id == offer.id }
        add(model) {
            if (withContext(Dispatchers.IO) { fileOf(offer.id).exists() }) tryOut(offer.id, offer.name)
            else follow(offer, notes.getLong(DOWNLOAD, -1))
        }
    }

    private suspend fun follow(offer: Offer, id: Long) {
        val start = SystemClock.elapsedRealtime()
        while (true) {
            var status = DownloadManager.STATUS_FAILED
            var reason = 0
            withContext(Dispatchers.IO) {
                downloads.query(DownloadManager.Query().setFilterById(id))?.use {
                    // No row: it was cancelled in the phone's own list of downloads.
                    if (it.moveToFirst()) {
                        status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                        reason = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                        arrived.value = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                            .coerceIn(0, offer.bytes)
                    }
                }
            }
            when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> break
                DownloadManager.STATUS_FAILED ->
                    throw NotAdded(if (reason == DownloadManager.ERROR_INSUFFICIENT_SPACE) Problem.NoSpace else Problem.Stopped)
            }
            val waiting = when (status) {
                DownloadManager.STATUS_PAUSED ->
                    reason == DownloadManager.PAUSED_QUEUED_FOR_WIFI || reason == DownloadManager.PAUSED_WAITING_FOR_NETWORK
                // Without Wi-Fi newer phones don't even start it.
                DownloadManager.STATUS_PENDING -> SystemClock.elapsedRealtime() - start > 4000
                else -> false
            }
            state.update { it.copy(waiting = waiting) }
            // Often while someone is watching, rarely otherwise.
            delay(if (arrived.subscriptionCount.value > 0) 300 else 2000)
        }
        arrived.value = offer.bytes
        state.update { it.copy(waiting = false, checking = true) }
        withContext(Dispatchers.IO) {
            val part = folder.resolve(offer.id + PART)
            if (part.length() != offer.bytes || sha256(part) != offer.sha256) throw NotAdded(Problem.Stopped)
            if (!part.renameTo(fileOf(offer.id))) throw IOException()
        }
        // Forgets the download. Its file has another name by now, so it stays.
        withContext(Dispatchers.IO) { runCatching { downloads.remove(id) } }
        notes.edit().remove(DOWNLOAD).apply()
        tryOut(offer.id, offer.name)
    }

    override fun import() {
        picker?.invoke()
    }

    /** Copies the reader's own model file into the app's folder. */
    fun bring(uri: Uri) {
        scope.launch {
            ready.join()
            val id = IMPORTED + System.currentTimeMillis()
            val (name, bytes) = withContext(Dispatchers.IO) { runCatching { describe(uri) }.getOrDefault("" to 0L) }
            add(Model(id, name.removeSuffix(ENDING).ifBlank { "Imported" }, "", bytes)) {
                withContext(Dispatchers.IO) {
                    checkSpace(bytes)
                    copy(uri, fileOf(id))
                }
                state.update { it.copy(checking = true) }
                tryOut(id, name.removeSuffix(ENDING).ifBlank { "Imported" })
            }
        }
    }

    private fun describe(uri: Uri): Pair<String, Long> {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
            if (it.moveToFirst()) return it.getString(0).orEmpty() to if (it.isNull(1)) 0L else it.getLong(1)
        }
        return "" to 0L
    }

    private suspend fun copy(uri: Uri, to: File) {
        val input = context.contentResolver.openInputStream(uri) ?: throw NotAdded(Problem.WrongFile)
        input.use {
            val start = ByteArray(Signature.size)
            var read = 0
            while (read < start.size) {
                val n = input.read(start, read, start.size - read)
                if (n < 0) break
                read += n
            }
            // What is inside counts, not the name.
            if (!start.contentEquals(Signature)) throw NotAdded(Problem.WrongFile)
            to.outputStream().use { output ->
                output.write(start)
                val buffer = ByteArray(1 shl 20)
                var done = start.size.toLong()
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = input.read(buffer)
                    if (n < 0) break
                    output.write(buffer, 0, n)
                    done += n
                    arrived.value = done
                }
            }
        }
    }

    /** One at a time. If it doesn't work out, nothing of it stays and [ModelState.problem] says why. */
    private fun add(model: Model, work: suspend () -> Unit) {
        if (state.value.coming != null) return
        arrived.value = 0
        state.update { it.copy(coming = model, waiting = false, checking = false, problem = null) }
        adding = scope.launch {
            try {
                ready.join()
                work()
                refresh()
                state.update { it.copy(coming = null, checking = false) }
            } catch (e: Exception) {
                val problem = when (e) {
                    is CancellationException -> null
                    is NotAdded -> e.problem
                    is ModelStopped -> Problem.DoesNotWork
                    else -> Problem.Stopped
                }
                withContext(NonCancellable) {
                    forget(model.id)
                    state.update { it.copy(coming = null, waiting = false, checking = false, problem = problem) }
                    arrived.value = 0
                }
                if (e is CancellationException) throw e
            }
        }
    }

    /** Loads the model and lets it write a word. Only then it counts. */
    private suspend fun tryOut(id: String, name: String) {
        state.update { it.copy(checking = true) }
        // A summary that is being written may finish first.
        writing?.join()
        var ended = 0
        while (true) {
            // In the background Android may end the model at any time. That says nothing about the model.
            while (!inFront()) delay(1000)
            try {
                withTimeout(180_000) {
                    runner.ask(fileOf(id), cache(id), SYSTEM, "Say hello in one short sentence.").first { it.isNotBlank() }
                }
                break
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                val refused = e is NoSuchElementException || e is ModelStopped && e.refused
                if (refused || inFront() && ++ended == 2) throw ModelStopped(refused = true)
                runner.close()
            }
        }
        notes.edit().putString(NAME + id, name).putString(IN_USE, id).remove(COMING).remove(DOWNLOAD).apply()
    }

    private suspend fun cache(id: String) = withContext(Dispatchers.IO) { cacheOf(id).apply { mkdirs() } }

    /** A model also needs room for what it prepares on its first run. */
    private fun checkSpace(bytes: Long) {
        if (folder.usableSpace < bytes + bytes / 2) throw NotAdded(Problem.NoSpace)
    }

    override fun cancel() {
        adding?.cancel()
        // Only the try-out is ended with it, not a summary that another model is writing.
        if (state.value.checking) runner.close()
    }

    override fun use(model: Model) {
        notes.edit().putString(IN_USE, model.id).apply()
        state.update { it.copy(problem = null) }
        scope.launch { refresh() }
    }

    override fun remove(model: Model) {
        scope.launch {
            if (state.value.inUse?.id == model.id) {
                writing?.cancelAndJoin()
                runner.close()
            }
            notes.edit().remove(NAME + model.id).apply()
            delete(model.id)
            refresh()
        }
    }

    /** Nothing stays of a model that didn't make it. */
    private suspend fun forget(id: String) {
        val download = notes.getLong(DOWNLOAD, -1)
        withContext(Dispatchers.IO) { if (download >= 0) runCatching { downloads.remove(download) } }
        notes.edit().remove(COMING).remove(DOWNLOAD).apply()
        delete(id)
    }

    private suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        fileOf(id).delete()
        folder.resolve(id + PART).delete()
        cacheOf(id).deleteRecursively()
        Unit
    }

    // Writing summaries

    override fun of(story: Long): MutableStateFlow<Summary> = stories.getOrPut(story) {
        MutableStateFlow<Summary>(Summary.None).also { flow ->
            scope.launch {
                val row = runCatching { saved.find(story) }.getOrNull() ?: return@launch
                flow.compareAndSet(Summary.None, Summary.Written(row.text))
            }
        }
    }

    /** Goes on when the story is closed, so it is there on the way back. A new story takes over. */
    override fun summarise(article: Article) {
        val summary = of(article.id)
        val model = state.value.inUse ?: return
        if (summary.value != Summary.None && summary.value !is Summary.Failed) return
        summary.value = Summary.Reading
        val before = writing
        writing = scope.launch {
            var finished = false
            try {
                before?.cancelAndJoin()
                val paragraphs = read(article.id, article.url)
                val page = withContext(Dispatchers.Default) { paragraphs?.let(::plainText) }
                summary.value = when {
                    paragraphs == null -> Summary.Failed(Trouble.Offline)
                    page == null -> Summary.Blocked
                    else -> {
                        val file = fileOf(model.id)
                        val cache = cache(model.id)
                        val question = question(article, page)
                        val text = withTimeout(180_000) {
                            write(
                                article, page,
                                ask = { attempt -> runner.ask(file, cache, SYSTEM, question, attempt) },
                                show = { summary.value = Summary.Written(it) },
                            )
                        }
                        if (text == null) Summary.Failed(Trouble.NotSure) else {
                            runCatching { saved.save(SummaryRow(article.id, model.id, text)) }
                            Summary.Written(text)
                        }
                    }
                }
                finished = true
            } catch (_: TimeoutCancellationException) {
                summary.value = Summary.Failed(Trouble.ModelStopped)
                finished = true
            } catch (_: ModelStopped) {
                summary.value = Summary.Failed(Trouble.ModelStopped)
                finished = true
            } finally {
                if (!finished) summary.value = Summary.None
            }
        }
    }

    override suspend fun written(): Map<Long, String> =
        if (state.value.inUse == null) emptyMap() else saved.all().associate { it.storyId to it.text }

    override fun report(story: Long) {
        val text = (of(story).value as? Summary.Written)?.text ?: return
        val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$REPORTS"))
            .putExtra(Intent.EXTRA_SUBJECT, "Almanac summary $story")
            .putExtra(Intent.EXTRA_TEXT, text)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        // A phone without a mail app must not crash the app.
        runCatching { context.startActivity(mail) }
    }

    private companion object {
        const val PART = ".part"
        const val NAME = "name-"
        const val IN_USE = "in_use"
        const val COMING = "coming"
        const val DOWNLOAD = "download"
    }
}

/** Whether the app is on the screen. */
internal fun inFront() = ActivityManager.RunningAppProcessInfo().also(ActivityManager::getMyMemoryState).importance <=
    ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND

internal suspend fun sha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(1 shl 20)
        while (true) {
            currentCoroutineContext().ensureActive()
            val n = input.read(buffer)
            if (n < 0) break
            digest.update(buffer, 0, n)
        }
    }
    return digest.digest().joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
}
