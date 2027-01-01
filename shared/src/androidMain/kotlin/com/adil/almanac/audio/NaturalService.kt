package com.adil.almanac.audio

import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.Process
import android.os.SystemClock
import android.util.Log
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsSupertonicModelConfig
import java.io.File
import java.util.concurrent.Executors

internal const val SAY = 1
internal const val DROP = 2
internal const val SAID = 3
internal const val NOT_SAID = 4

internal const val FOLDER = "folder"
internal const val WORDS = "words"
internal const val TO = "to"
internal const val TOOK = "took"
internal const val LENGTH = "length"

/** Runs the natural voice in a process of its own, see the manifest: it can't crash the app, and its end frees all its memory. */
class NaturalService : Service() {
    private val worker = Executors.newSingleThreadExecutor()
    private var engine: OfflineTts? = null

    /** The piece that someone still waits for. */
    @Volatile private var current = 0

    private val inbox by lazy {
        Messenger(Handler(Looper.getMainLooper()) { message ->
            when (message.what) {
                SAY -> {
                    val number = message.arg1
                    val data = message.data
                    val answer = message.replyTo
                    current = number
                    worker.execute { say(number, data, answer) }
                }
                DROP -> if (message.arg1 == current) current = 0
            }
            true
        })
    }

    override fun onBind(intent: Intent?): IBinder = inbox.binder

    override fun onDestroy() {
        super.onDestroy()
        Process.killProcess(Process.myPid())
    }

    private fun say(number: Int, data: Bundle, to: Messenger) {
        if (current != number) return
        val answer = Message.obtain(null, NOT_SAID, number, 0)
        try {
            val engine = engine ?: load(File(data.getString(FOLDER)!!)).also { engine = it }
            val start = SystemClock.elapsedRealtime()
            val sound = engine.generateWithConfig(data.getString(WORDS)!!, GenerationConfig(sid = 0, speed = 1f, numSteps = 8, extra = mapOf("lang" to "en")))
            if (current != number) return
            check(sound.samples.isNotEmpty())
            val length = writeSound(sound.samples, sound.sampleRate, File(data.getString(TO)!!))
            answer.what = SAID
            answer.data = Bundle().apply {
                putLong(TOOK, SystemClock.elapsedRealtime() - start)
                putLong(LENGTH, length)
            }
        } catch (e: Throwable) {
            Log.w("AlmanacVoice", "The natural voice failed", e)
        }
        runCatching { to.send(answer) }
    }

    private fun load(folder: File): OfflineTts {
        // The screens go first. The library's own threads take this over. One step more and Android would
        // move them to the slow cores, where the voice can't keep up.
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND + Process.THREAD_PRIORITY_MORE_FAVORABLE)
        fun path(name: String) = folder.resolve(name).path
        val start = SystemClock.elapsedRealtime()
        val files = OfflineTtsSupertonicModelConfig(
            durationPredictor = path("duration_predictor.int8.onnx"),
            textEncoder = path("text_encoder.int8.onnx"),
            vectorEstimator = path("vector_estimator.int8.onnx"),
            vocoder = path("vocoder.int8.onnx"),
            ttsJson = path("tts.json"),
            unicodeIndexer = path("unicode_indexer.bin"),
            voiceStyle = path("voice.bin"),
        )
        // Two threads are as fast as four on Adil's phone, and leave the other cores to the screens.
        val engine = OfflineTts(config = OfflineTtsConfig(model = OfflineTtsModelConfig(supertonic = files, numThreads = 2)))
        Log.i("AlmanacVoice", "Loaded in ${SystemClock.elapsedRealtime() - start} ms")
        return engine
    }
}
