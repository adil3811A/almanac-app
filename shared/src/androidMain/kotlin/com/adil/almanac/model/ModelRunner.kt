package com.adil.almanac.model

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** @param refused the model itself said no. Otherwise its process ended, perhaps only for lack of memory. */
internal class ModelStopped(val refused: Boolean = false) : Exception()

/** The app's side of [ModelService]. Use it from the main thread. */
internal class ModelRunner(private val context: Context, private val scope: CoroutineScope) {
    private class Link(val connection: ServiceConnection, val service: CompletableDeferred<Messenger>)

    private val one = Mutex()
    private var link: Link? = null
    private var onDeath: (() -> Unit)? = null
    private var leaving: Job? = null
    private var number = 0

    /** Everything written so far, each time there is more. One question at a time. Fails with [ModelStopped]. */
    fun ask(model: File, cache: File, system: String, question: String, attempt: Int = 0): Flow<String> = flow {
        one.withLock {
            leaving?.cancel()
            try {
                emitAll(answers(model, cache, system, question, attempt))
            } finally {
                // The next story is often summarised right away. After that, the memory goes back.
                leaving = scope.launch {
                    delay(45_000)
                    close()
                }
            }
        }
    }

    private fun answers(model: File, cache: File, system: String, question: String, attempt: Int) = callbackFlow {
        val mine = ++number
        val inbox = Messenger(Handler(Looper.getMainLooper()) { message ->
            if (message.arg1 == mine) when (message.what) {
                TEXT -> trySend(message.data.getString(WORDS).orEmpty())
                DONE -> close()
                FAILED -> close(ModelStopped(refused = true))
            }
            true
        })
        onDeath = { close(ModelStopped()) }
        val service = connect()
        try {
            service.send(Message.obtain(null, ASK, mine, attempt).apply {
                replyTo = inbox
                data = Bundle().apply {
                    putString(PATH, model.path)
                    putString(CACHE, cache.path)
                    putString(SYSTEM_TEXT, system)
                    putString(QUESTION, question)
                }
            })
        } catch (_: RemoteException) {
            close(ModelStopped())
        }
        awaitClose {
            onDeath = null
            runCatching { service.send(Message.obtain(null, STOP, mine, 0)) }
        }
    }

    private suspend fun connect(): Messenger {
        link?.let { return it.service.await() }
        val service = CompletableDeferred<Messenger>()
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, binder: IBinder) {
                service.complete(Messenger(binder))
            }

            // The process has crashed or was ended. The next question starts a new one.
            override fun onServiceDisconnected(name: ComponentName) = lost()
            override fun onBindingDied(name: ComponentName) = lost()
            override fun onNullBinding(name: ComponentName) = lost()

            private fun lost() {
                if (link?.connection !== this) return
                close()
            }
        }
        link = Link(connection, service)
        if (!context.bindService(Intent(context, ModelService::class.java), connection, Context.BIND_AUTO_CREATE)) {
            close()
            throw ModelStopped()
        }
        return service.await()
    }

    /** Ends the process and gives its memory back. */
    fun close() {
        leaving?.cancel()
        val old = link ?: return
        link = null
        runCatching { context.unbindService(old.connection) }
        // Android says nothing after this. Whoever still waits for an answer must hear it from here.
        old.service.completeExceptionally(ModelStopped())
        val waiting = onDeath
        onDeath = null
        waiting?.invoke()
    }
}
