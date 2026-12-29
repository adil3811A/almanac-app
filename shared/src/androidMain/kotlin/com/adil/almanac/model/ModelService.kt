package com.adil.almanac.model

import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.Process
import android.os.RemoteException
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import java.util.concurrent.Executors
import kotlinx.coroutines.runBlocking

internal const val ASK = 1
internal const val STOP = 2
internal const val TEXT = 3
internal const val DONE = 4
internal const val FAILED = 5

internal const val PATH = "path"
internal const val CACHE = "cache"
internal const val SYSTEM_TEXT = "system"
internal const val QUESTION = "question"
internal const val WORDS = "words"

/**
 * Runs the model in a process of its own, see the manifest. A broken model file or too little memory can
 * then only end this process, never the app. Its end also gives all the memory back.
 */
class ModelService : Service() {
    private val worker = Executors.newSingleThreadExecutor()
    private var engine: Engine? = null
    private var loaded: String? = null

    /** The question that may still be answered. arg1 of a message is its number, arg2 the try. */
    @Volatile private var current = 0
    @Volatile private var conversation: Conversation? = null

    private val inbox by lazy {
        Messenger(Handler(Looper.getMainLooper()) { message ->
            when (message.what) {
                ASK -> {
                    val number = message.arg1
                    val attempt = message.arg2
                    val data = message.data
                    val answer = message.replyTo
                    current = number
                    worker.execute { answer(number, attempt, data, answer) }
                }
                STOP -> if (message.arg1 == current) {
                    current = 0
                    runCatching { conversation?.cancelProcess() }
                }
            }
            true
        })
    }

    override fun onBind(intent: Intent?): IBinder = inbox.binder

    override fun onDestroy() {
        super.onDestroy()
        Process.killProcess(Process.myPid())
    }

    private fun answer(number: Int, attempt: Int, data: Bundle, to: Messenger) {
        fun send(what: Int, words: String = "") = try {
            to.send(Message.obtain(null, what, number, 0).apply { this.data = Bundle().apply { putString(WORDS, words) } })
        } catch (_: RemoteException) {
            current = 0
        }
        if (current != number) return
        try {
            val engine = load(data.getString(PATH)!!, data.getString(CACHE)!!)
            // Loading takes a while. The reader may have gone on to another story.
            if (current != number) return
            val config = ConversationConfig(
                systemInstruction = Contents.of(data.getString(SYSTEM_TEXT)!!),
                // The same answer every time. Only a second try may choose other words.
                samplerConfig = if (attempt == 0) SamplerConfig(1, 1.0, 0.0, 0) else SamplerConfig(40, 0.95, 0.4, attempt),
                maxOutputToken = 130,
                thinkingConfig = ThinkingConfig(false),
            )
            engine.createConversation(config).use { talk ->
                conversation = talk
                if (current != number) return
                val words = StringBuilder()
                runBlocking {
                    talk.sendMessageStream(data.getString(QUESTION)!!).collect { part ->
                        for (content in part.contents.contents) if (content is Content.Text) words.append(content.text)
                        if (current == number) send(TEXT, words.toString())
                    }
                }
            }
            send(DONE)
        } catch (_: Throwable) {
            send(FAILED)
        } finally {
            conversation = null
        }
    }

    private fun load(path: String, cache: String): Engine {
        engine?.takeIf { loaded == path }?.let { return it }
        engine?.close()
        engine = null
        val fresh = Engine(EngineConfig(modelPath = path, backend = Backend.CPU(), maxNumTokens = 4096, cacheDir = cache))
        fresh.initialize()
        engine = fresh
        loaded = path
        return fresh
    }
}
