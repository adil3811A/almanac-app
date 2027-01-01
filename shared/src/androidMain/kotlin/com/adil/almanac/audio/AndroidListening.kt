package com.adil.almanac.audio

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.adil.almanac.shared.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The app's remote control for [ListeningService]. Use it from the main thread. */
class AndroidListening(private val context: Context) : Listening {
    private val state = MutableStateFlow<NowPlaying?>(null)
    override val now: StateFlow<NowPlaying?> = state
    override val piece = MutableStateFlow(0)

    private var controller: MediaController? = null
    private var connecting = false
    private var tracks = emptyMap<String, Track>()

    // What the reader asked for last, while the service is still starting.
    private var waiting: ((MediaController) -> Unit)? = null

    override fun heard(): Heard {
        val player = controller ?: return Heard()
        val length = player.duration
        if (length == C.TIME_UNSET || length <= 0) return Heard()
        return Heard(player.currentPosition.coerceIn(0, length), length)
    }

    // Only while something is on, so it never starts the service.
    override fun jump(at: Long) {
        controller?.seekTo(at)
    }

    override fun play(tracks: List<Track>, from: Long) {
        val start = tracks.indexOfFirst { it.id == from }
        if (start < 0) return
        this.tracks = tracks.associateBy { it.id.toString() }
        Scripts.pieces = tracks.associate { it.id.toString() to it.pieces.map(Piece::words) }
        // The bar comes up at once, before the first sound has loaded.
        piece.value = 0
        state.value = NowPlaying(tracks[start], playing = true)
        val items = tracks.mapIndexed { i, track -> item(track, i + 1, tracks.size) }
        connected {
            it.setMediaItems(items, start, 0L)
            it.prepare()
            it.play()
        }
    }

    override fun toggle() = connected {
        if (it.playWhenReady && it.playerError == null) it.pause() else {
            // After an error the player has to load again.
            if (it.playbackState == Player.STATE_IDLE) it.prepare()
            it.play()
        }
    }

    override fun next() = connected {
        if (it.hasNextMediaItem()) {
            it.seekToNextMediaItem()
            if (it.playbackState == Player.STATE_IDLE) it.prepare()
        } else {
            it.stop()
            it.clearMediaItems()
        }
    }

    private fun item(track: Track, place: Int, count: Int) = MediaItem.Builder()
        .setMediaId(track.id.toString())
        .setUri("voice:${track.id}")
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(if (count == 1) track.source else context.getString(R.string.listening_place, place, count))
                .build(),
        )
        .build()

    private fun connected(action: (MediaController) -> Unit) {
        controller?.let { return action(it) }
        waiting = action
        if (connecting) return
        connecting = true
        val service = SessionToken(context, ComponentName(context, ListeningService::class.java))
        val future = MediaController.Builder(context, service).setListener(Closed()).buildAsync()
        future.addListener({
            connecting = false
            val ready = runCatching { future.get() }.getOrNull()
            controller = ready
            if (ready == null) {
                waiting = null
                state.value = null
            } else {
                ready.addListener(Changes(ready))
                waiting?.invoke(ready)
                waiting = null
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private inner class Changes(private val player: Player) : Player.Listener {
        private val window = Timeline.Window()

        override fun onEvents(player: Player, events: Player.Events) {
            val track = this.player.currentMediaItem?.let { tracks[it.mediaId] }
            // Each piece is a period of its own within the story.
            val line = player.currentTimeline
            piece.value = if (line.isEmpty) 0 else {
                (player.currentPeriodIndex - line.getWindow(player.currentMediaItemIndex, window).firstPeriodIndex).coerceAtLeast(0)
            }
            state.value = track?.let {
                val failed = player.playerError != null
                NowPlaying(it, playing = player.playWhenReady && !failed, failed = failed)
            }
        }
    }

    /** Android has stopped the service. The next tap starts it again. */
    private inner class Closed : MediaController.Listener {
        override fun onDisconnected(controller: MediaController) {
            this@AndroidListening.controller = null
            state.value = null
        }
    }
}
