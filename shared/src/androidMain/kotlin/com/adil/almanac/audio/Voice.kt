package com.adil.almanac.audio

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.FileDataSource
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.ConcatenatingMediaSource2
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.wav.WavExtractor
import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.util.Locale
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.locks.ReentrantLock

/** Whether the phone has a voice. Needs the TTS_SERVICE query in the manifest. */
fun canListen(context: Context) =
    context.packageManager.queryIntentServices(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0).isNotEmpty()

/** The phone's own voice, writing sound files. Works offline. [say] waits, so never call it on the main thread. */
internal class Voice(private val context: Context) {
    private val folder = context.cacheDir.resolve("voice")
    private val one = ReentrantLock()
    private val waiting = ConcurrentHashMap<String, CompletableFuture<Boolean>>()
    private var engine: CompletableFuture<TextToSpeech>? = null
    private var number = 0

    @Volatile private var closed = false

    /** The spoken [text]. Said before, it is there at once. */
    fun say(text: String): File {
        try {
            one.lockInterruptibly()
        } catch (_: InterruptedException) {
            throw InterruptedIOException()
        }
        try {
            folder.mkdirs()
            var file = folder
            val part = folder.resolve("part")
            val id = "${number++}"
            val done = CompletableFuture<Boolean>()
            waiting[id] = done
            try {
                val tts = engine().get(15, TimeUnit.SECONDS)
                // Another voice says it again.
                val voice = runCatching { tts.voice?.name }.getOrNull().orEmpty()
                file = folder.resolve("${text.length}-${"$voice $text".hashCode().toUInt().toString(16)}.wav")
                if (file.exists()) {
                    file.setLastModified(System.currentTimeMillis())
                    return file
                }
                if (tts.synthesizeToFile(text, Bundle(), part, id) != TextToSpeech.SUCCESS) throw IOException("The voice refused")
                if (!done.get(40, TimeUnit.SECONDS) || !part.renameTo(file)) throw IOException("The voice failed")
            } catch (_: InterruptedException) {
                // The listener has moved on.
                engine?.getNowOrNull()?.stop()
                throw InterruptedIOException()
            } catch (e: Exception) {
                // A new try starts with a new connection to the voice.
                shutDown()
                throw if (e is TimeoutException || e is ExecutionException) IOException(e) else e
            } finally {
                waiting.remove(id)
            }
            makeRoom(file)
            return file
        } finally {
            one.unlock()
        }
    }

    private fun engine(): CompletableFuture<TextToSpeech> {
        if (closed) throw IOException("Closed")
        engine?.let { return it }
        val ready = CompletableFuture<Int>()
        // Google's voice sounds the most natural. Many phones start with another one, but a choice that
        // the reader has made in the phone's settings stays.
        val chosen = Settings.Secure.getString(context.contentResolver, Settings.Secure.TTS_DEFAULT_SYNTH)
        val tts = TextToSpeech(context, { ready.complete(it) }, if (chosen.isNullOrEmpty()) GOOGLE else chosen)
        return ready.thenApply { status ->
            if (status != TextToSpeech.SUCCESS) throw IOException("No voice")
            // The reader's own choice of voice, if it speaks English.
            val own = runCatching { tts.defaultVoice?.locale?.language }.getOrNull()
            if (own != Locale.ENGLISH.language && tts.setLanguage(Locale.US) < TextToSpeech.LANG_AVAILABLE) throw IOException("No English voice")
            tts.setOnUtteranceProgressListener(Progress())
            tts
        }.also { engine = it }
    }

    private inner class Progress : UtteranceProgressListener() {
        override fun onStart(id: String) = Unit
        override fun onDone(id: String) = end(id, true)
        @Deprecated("Older phones still call it")
        override fun onError(id: String) = end(id, false)
        override fun onError(id: String, code: Int) = end(id, false)
        override fun onStop(id: String, interrupted: Boolean) = end(id, false)

        private fun end(id: String, good: Boolean) {
            waiting[id]?.complete(good)
        }
    }

    /** A minute of sound is about 3 MB. The oldest goes first. */
    private fun makeRoom(newest: File) {
        val files = folder.listFiles()?.filter { it != newest }?.sortedByDescending { it.lastModified() } ?: return
        var size = newest.length()
        for (file in files) {
            size += file.length()
            if (size > ROOM) file.delete()
        }
    }

    private fun shutDown() {
        engine?.getNowOrNull()?.shutdown()
        engine = null
    }

    private fun CompletableFuture<TextToSpeech>.getNowOrNull() = runCatching { getNow(null) }.getOrNull()

    fun close() {
        closed = true
        engine?.getNowOrNull()?.shutdown()
    }

    private companion object {
        const val ROOM = 120_000_000L

        /** On a phone without it, Android takes the phone's own. */
        const val GOOGLE = "com.google.android.tts"
    }
}

/** What the voice says for each story that is on. The player only gets the story's id. */
internal object Scripts {
    @Volatile var pieces = emptyMap<String, List<String>>()
}

/**
 * One story is many short sound files in a row, joined into one. The player asks for the next piece while
 * the one before is playing, so the voice is always a little ahead and never reads what nobody will hear.
 */
@OptIn(UnstableApi::class)
internal class VoiceSources(private val voice: Voice) : MediaSource.Factory {
    override fun createMediaSource(item: MediaItem): MediaSource {
        val pieces = Scripts.pieces[item.mediaId].orEmpty().ifEmpty { listOf("Almanac") }
        val sounds = ProgressiveMediaSource.Factory({ Spoken(voice, pieces) }, ExtractorsFactory { arrayOf(WavExtractor()) })
        val story = ConcatenatingMediaSource2.Builder().setMediaItem(item)
        pieces.forEachIndexed { i, piece ->
            // The length is a guess until the piece has been spoken.
            story.add(sounds.createMediaSource(MediaItem.fromUri("voice:$i")), piece.length * 65L + 400)
        }
        return story.build()
    }

    override fun getSupportedTypes() = intArrayOf(C.CONTENT_TYPE_OTHER)
    override fun setDrmSessionManagerProvider(provider: DrmSessionManagerProvider) = this
    override fun setLoadErrorHandlingPolicy(policy: LoadErrorHandlingPolicy) = this
}

@OptIn(UnstableApi::class)
private class Spoken(private val voice: Voice, private val pieces: List<String>) : BaseDataSource(false) {
    private val file = FileDataSource()

    override fun open(spec: DataSpec): Long {
        val sound = voice.say(pieces[spec.uri.schemeSpecificPart.toInt()])
        return file.open(spec.withUri(Uri.fromFile(sound)))
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int) = file.read(buffer, offset, length)
    override fun getUri(): Uri? = file.uri
    override fun close() = file.close()
}
