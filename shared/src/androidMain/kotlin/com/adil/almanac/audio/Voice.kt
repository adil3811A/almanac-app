package com.adil.almanac.audio

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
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

/** Writes sound files, with the natural voice if the reader has added it, or else with the phone's own. Works offline. [say] waits, so never call it on the main thread. */
internal class Voice(private val context: Context) {
    private val folder = context.cacheDir.resolve("voice")
    private val one = ReentrantLock()
    private val waiting = ConcurrentHashMap<String, CompletableFuture<Boolean>>()
    private var engine: CompletableFuture<TextToSpeech>? = null
    private var number = 0
    private val natural = NaturalSpeaker(context)
    private val naturalFolder by lazy { voiceFolder(context) }
    private var failures = 0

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
            naturally(text)?.let { return it }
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

    /** Null if the phone's own voice has to do it. */
    private fun naturally(text: String): File? {
        if (failures == 2 || !readyMark(naturalFolder).exists()) return null
        val file = folder.resolve("${text.length}-${"$NATURAL $text".hashCode().toUInt().toString(16)}.wav")
        if (file.exists()) {
            file.setLastModified(System.currentTimeMillis())
            return file
        }
        val part = folder.resolve("natural")
        try {
            natural.say(text, naturalFolder, part)
            if (!part.renameTo(file)) throw IOException("No room")
        } catch (e: InterruptedIOException) {
            throw e
        } catch (e: IOException) {
            // Better another voice than silence.
            Log.w("AlmanacVoice", "The phone's own voice takes over", e)
            failures++
            return null
        }
        failures = 0
        makeRoom(file)
        return file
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
            choose(tts)
            tts.setOnUtteranceProgressListener(Progress())
            tts
        }.also { engine = it }
    }

    /**
     * The phone's language decides the voice, and for some countries that is only a small, unnatural one. So
     * the app takes an American or British voice that is on the phone, unless the reader has chosen a language
     * for the voice in the phone's settings.
     */
    private fun choose(tts: TextToSpeech) {
        val english = Locale.ENGLISH.language
        val own = runCatching { tts.defaultVoice?.locale?.language }.getOrNull()
        val chosen = Settings.Secure.getString(context.contentResolver, "tts_default_locale")
        if (own == english && !chosen.isNullOrEmpty()) return
        val voices = runCatching { tts.voices }.getOrNull().orEmpty().filter {
            it.locale.language == english && !it.isNetworkConnectionRequired &&
                TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()
        }
        Log.i("AlmanacVoice", voices.joinToString { "${it.name} ${it.quality}" })
        val best = bestVoice(voices.map { Spoke(it.name, it.locale.country, it.quality) })
        if (best != null && tts.setVoice(voices.first { it.name == best }) == TextToSpeech.SUCCESS) return
        if (own != english && tts.setLanguage(Locale.US) < TextToSpeech.LANG_AVAILABLE) throw IOException("No English voice")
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
        natural.close()
        engine?.getNowOrNull()?.shutdown()
    }

    private companion object {
        const val ROOM = 120_000_000L

        /** Another voice or setting needs another name here, or old sounds are heard again. */
        const val NATURAL = "supertonic-3-0"

        /** On a phone without it, Android takes the phone's own. */
        const val GOOGLE = "com.google.android.tts"
    }
}

internal class Spoke(val name: String, val country: String, val quality: Int)

/** The best American voice, or else the best British one. Null leaves the phone's own. */
internal fun bestVoice(voices: List<Spoke>): String? = listOf("US", "GB").firstNotNullOfOrNull { country ->
    voices.filter { it.country == country }
        // A name that ends in "language" stands for whatever the engine likes, often the smallest one.
        .maxWithOrNull(compareBy({ it.quality }, { !it.name.endsWith("-language") }, { it.name }))?.name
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
