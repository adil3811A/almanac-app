package com.adil.almanac.audio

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
import android.util.Log
import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** How long it took to make a sound of this length, in milliseconds. */
internal class Said(val took: Long, val length: Long)

/** The app's side of [NaturalService]. [say] waits, so never call it on the main thread. One piece at a time. */
internal class NaturalSpeaker(private val context: Context) {
    private class Link(val connection: ServiceConnection, val service: CompletableFuture<Messenger>)

    private val main = Handler(Looper.getMainLooper())
    private val rest = Runnable { close() }
    private var link: Link? = null
    private var number = 0

    @Volatile private var waiting: CompletableFuture<Said>? = null

    /** Speaks [text] into the file [to]. Fails with an [IOException]. */
    fun say(text: String, folder: File, to: File): Said {
        main.removeCallbacks(rest)
        val mine = ++number
        val answer = CompletableFuture<Said>()
        waiting = answer
        var service: Messenger? = null
        try {
            service = connect().get(15, TimeUnit.SECONDS)
            service.send(Message.obtain(null, SAY, mine, 0).apply {
                replyTo = Messenger(Handler(Looper.getMainLooper()) { message ->
                    if (message.what == SAID) answer.complete(Said(message.data.getLong(TOOK), message.data.getLong(LENGTH)))
                    else answer.completeExceptionally(IOException("Not said"))
                    true
                })
                data = Bundle().apply {
                    putString(FOLDER, folder.path)
                    putString(WORDS, text)
                    putString(TO, to.path)
                }
            })
            return answer.get(60, TimeUnit.SECONDS).also { Log.i("AlmanacVoice", "${it.length} ms of speech in ${it.took} ms") }
        } catch (_: InterruptedException) {
            // The listener has moved on.
            runCatching { service?.send(Message.obtain(null, DROP, mine, 0)) }
            throw InterruptedIOException()
        } catch (e: Exception) {
            close()
            throw if (e is TimeoutException || e is ExecutionException || e is RemoteException) IOException(e) else e
        } finally {
            waiting = null
            // Pausing for long gives the memory back. Loading it again takes a moment.
            main.postDelayed(rest, 60_000)
        }
    }

    @Synchronized
    private fun connect(): CompletableFuture<Messenger> {
        link?.let { return it.service }
        val service = CompletableFuture<Messenger>()
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, binder: IBinder) {
                service.complete(Messenger(binder))
            }

            // The process has crashed or was ended. The next piece starts a new one.
            override fun onServiceDisconnected(name: ComponentName) = lost()
            override fun onBindingDied(name: ComponentName) = lost()
            override fun onNullBinding(name: ComponentName) = lost()

            private fun lost() {
                if (link?.connection === this) close()
            }
        }
        link = Link(connection, service)
        if (!context.bindService(Intent(context, NaturalService::class.java), connection, Context.BIND_AUTO_CREATE)) {
            close()
            throw IOException("No natural voice")
        }
        return service
    }

    /** Ends the process. Whoever still waits hears of it. */
    @Synchronized
    fun close() {
        main.removeCallbacks(rest)
        val old = link ?: return
        link = null
        runCatching { context.unbindService(old.connection) }
        old.service.completeExceptionally(IOException("Closed"))
        waiting?.completeExceptionally(IOException("Closed"))
    }
}
