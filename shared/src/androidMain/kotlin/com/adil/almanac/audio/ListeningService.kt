package com.adil.almanac.audio

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.adil.almanac.data.RepositorySource
import com.adil.almanac.shared.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

// Outlives the service, so the last story is still saved as heard while the service stops.
private val saving = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/** Keeps playing with the screen off. Android shows its controls on the lock screen by itself. */
@OptIn(UnstableApi::class)
class ListeningService : MediaSessionService() {
    private var session: MediaSession? = null
    private var voice: Voice? = null

    override fun onCreate() {
        super.onCreate()
        val speech = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()
        val voice = Voice(applicationContext).also { voice = it }
        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(VoiceSources(voice))
            // Pauses for calls and other apps, and when headphones are pulled out.
            .setAudioAttributes(speech, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player.addListener(Heard(player))
        val open = checkNotNull(packageManager.getLaunchIntentForPackage(packageName))
        session = MediaSession.Builder(this, player)
            .setSessionActivity(PendingIntent.getActivity(this, 1, open, PendingIntent.FLAG_IMMUTABLE))
            .build()
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .setChannelName(R.string.listening_channel)
                .build()
                .apply { setSmallIcon(R.drawable.listening_small) },
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /** Swiped away from the recent apps: carry on if it is playing, otherwise stop. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.isPlaying) pauseAllPlayersAndStopSelf()
    }

    override fun onDestroy() {
        session?.run {
            player.release()
            release()
        }
        session = null
        voice?.close()
        super.onDestroy()
    }

    /** A story heard to its end counts as read. A skipped one doesn't. */
    private inner class Heard(private val player: Player) : Player.Listener {
        override fun onPositionDiscontinuity(old: Player.PositionInfo, new: Player.PositionInfo, reason: Int) {
            // A story is many pieces. Only the step to the next story counts.
            if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION && old.mediaItemIndex != new.mediaItemIndex) save(old.mediaItem?.mediaId)
        }

        override fun onPlaybackStateChanged(state: Int) {
            if (state != Player.STATE_ENDED) return
            save(player.currentMediaItem?.mediaId)
            player.stop()
            player.clearMediaItems()
        }

        private fun save(id: String?) {
            val story = id?.toLongOrNull() ?: return
            val source = applicationContext as? RepositorySource ?: return
            saving.launch { source.repository.markRead(story) }
        }
    }
}
