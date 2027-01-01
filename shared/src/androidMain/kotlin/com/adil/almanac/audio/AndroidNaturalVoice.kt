package com.adil.almanac.audio

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import com.adil.almanac.model.inFront
import com.adil.almanac.model.sha256
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

private class NotAdded(val problem: VoiceProblem) : Exception()

/** Downloads the natural voice into the app's own folder and tries it out. [Voice] then uses it. Use it from the main thread. */
class AndroidNaturalVoice(private val context: Context) : NaturalVoice {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val downloads = context.getSystemService(DownloadManager::class.java)
    private val notes = context.getSharedPreferences("voice", Context.MODE_PRIVATE)
    private val folder by lazy { voiceFolder(context) }

    /** Files are on Android's own list of downloads while they are here, and go if someone clears that list. */
    private val coming by lazy { folder.resolveSibling("voice-coming") }
    private var adding: Job? = null

    override val state = MutableStateFlow(VoiceState())
    override val arrived = MutableStateFlow(0L)
    override val bytes = VoiceFiles.sumOf { it.bytes }

    private val ready = scope.launch {
        val known = withContext(Dispatchers.IO) {
            if (readyMark(folder).exists()) {
                state.value = VoiceState(VoiceStep.Ready)
                return@withContext null
            }
            val ids = notes.getString(DOWNLOADS, null)?.split(',')?.mapNotNull(String::toLongOrNull)
            // Left behind by something that was cut short.
            folder.deleteRecursively()
            if (ids == null) coming.deleteRecursively()
            ids
        }
        // A download goes on while the app is closed.
        if (known != null) add(known)
    }

    override fun download() {
        scope.launch {
            ready.join()
            if (state.value.step == VoiceStep.None) add(null)
        }
    }

    private fun add(known: List<Long>?) {
        if (adding?.isActive == true) return
        arrived.value = 0
        state.value = VoiceState(VoiceStep.Download)
        adding = scope.launch {
            try {
                follow(known ?: begin())
                state.value = VoiceState(VoiceStep.Check)
                withContext(Dispatchers.IO) {
                    for (file in VoiceFiles) {
                        val here = coming.resolve(file.name)
                        if (here.length() != file.bytes || sha256(here) != file.sha256) throw NotAdded(VoiceProblem.Stopped)
                    }
                }
                tryOut()
                withContext(NonCancellable + Dispatchers.IO) {
                    folder.deleteRecursively()
                    if (!coming.renameTo(folder) || !readyMark(folder).createNewFile()) throw NotAdded(VoiceProblem.Stopped)
                    forgetDownloads()
                }
                state.value = VoiceState(VoiceStep.Ready)
            } catch (e: Exception) {
                val problem = when (e) {
                    is CancellationException -> null
                    is NotAdded -> e.problem
                    else -> VoiceProblem.Stopped
                }
                withContext(NonCancellable) {
                    clear()
                    arrived.value = 0
                    state.value = VoiceState(problem = problem)
                }
                if (e is CancellationException) throw e
            }
        }
    }

    private suspend fun begin(): List<Long> = withContext(NonCancellable + Dispatchers.IO) {
        coming.deleteRecursively()
        coming.mkdirs()
        if (coming.usableSpace < bytes * 3 / 2) throw NotAdded(VoiceProblem.NoSpace)
        val ids = VoiceFiles.map { file ->
            downloads.enqueue(
                DownloadManager.Request(Uri.parse(VOICE_URL + file.name))
                    .setTitle("Almanac: natural voice")
                    .setDestinationUri(Uri.fromFile(coming.resolve(file.name)))
                    .setAllowedOverMetered(false),
            )
        }
        notes.edit().putString(DOWNLOADS, ids.joinToString(",")).apply()
        ids
    }

    private suspend fun follow(ids: List<Long>) {
        val start = SystemClock.elapsedRealtime()
        while (true) {
            var done = 0
            var sum = 0L
            var held = false
            var pending = false
            withContext(Dispatchers.IO) {
                downloads.query(DownloadManager.Query().setFilterById(*ids.toLongArray()))?.use {
                    // A missing row: it was cancelled in the phone's own list of downloads.
                    if (it.count < ids.size) throw NotAdded(VoiceProblem.Stopped)
                    while (it.moveToNext()) {
                        val reason = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                        sum += it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)).coerceAtLeast(0)
                        when (it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                            DownloadManager.STATUS_SUCCESSFUL -> done++
                            DownloadManager.STATUS_FAILED -> throw NotAdded(
                                if (reason == DownloadManager.ERROR_INSUFFICIENT_SPACE) VoiceProblem.NoSpace else VoiceProblem.Stopped,
                            )
                            DownloadManager.STATUS_PAUSED -> if (
                                reason == DownloadManager.PAUSED_QUEUED_FOR_WIFI || reason == DownloadManager.PAUSED_WAITING_FOR_NETWORK
                            ) held = true
                            DownloadManager.STATUS_PENDING -> pending = true
                            else -> Unit
                        }
                    }
                } ?: throw NotAdded(VoiceProblem.Stopped)
            }
            val before = arrived.value
            arrived.value = sum.coerceIn(0, bytes)
            if (done == ids.size) return
            // Without Wi-Fi newer phones don't even start it.
            val still = pending && sum == before && SystemClock.elapsedRealtime() - start > 4000
            state.update { it.copy(waiting = held || still) }
            delay(if (arrived.subscriptionCount.value > 0) 300 else 2000)
        }
    }

    /** Lets it speak. A phone that can't keep up would leave a hole after every sentence. */
    private suspend fun tryOut() {
        val speaker = NaturalSpeaker(context)
        val sound = context.cacheDir.resolve("voice-check.wav")
        try {
            var tries = 0
            while (true) {
                // In the background Android slows the app down or ends the voice. That says nothing about it.
                while (!inFront()) delay(1000)
                val said = try {
                    runInterruptible(Dispatchers.IO) {
                        // The first one warms it up.
                        speaker.say("Hello.", coming, sound)
                        speaker.say("This is the voice that will read the news to you from now on.", coming, sound)
                    }
                } catch (e: IOException) {
                    Log.w("AlmanacVoice", "Check failed", e)
                    null
                }
                if (!inFront()) continue
                if (said != null && said.took < said.length) return
                if (++tries == 2) throw NotAdded(if (said == null) VoiceProblem.DoesNotWork else VoiceProblem.TooSlow)
            }
        } finally {
            speaker.close()
            sound.delete()
        }
    }

    override fun cancel() {
        adding?.cancel()
    }

    override fun remove() {
        if (state.value.step != VoiceStep.Ready) return
        state.value = VoiceState()
        arrived.value = 0
        scope.launch { clear() }
    }

    private suspend fun clear() = withContext(NonCancellable + Dispatchers.IO) {
        // The mark first, so nobody starts with half a voice.
        readyMark(folder).delete()
        forgetDownloads()
        folder.deleteRecursively()
        coming.deleteRecursively()
        Unit
    }

    /** Their files go with them, unless they have been moved. */
    private fun forgetDownloads() {
        val ids = notes.getString(DOWNLOADS, null)?.split(',')?.mapNotNull(String::toLongOrNull).orEmpty()
        if (ids.isNotEmpty()) runCatching { downloads.remove(*ids.toLongArray()) }
        notes.edit().remove(DOWNLOADS).apply()
    }

    private companion object {
        const val DOWNLOADS = "downloads"
    }
}
