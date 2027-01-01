package com.adil.almanac.audio

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.StateFlow

/**
 * One story to listen to.
 *
 * @param pieces what the voice says, in order.
 * @param whole the whole article, not only the short version.
 */
@Immutable
data class Track(val id: Long, val title: String, val source: String, val pieces: List<Piece>, val whole: Boolean)

/** @param failed the voice couldn't read it. Playing again tries once more. */
@Immutable
data class NowPlaying(val track: Track, val playing: Boolean, val failed: Boolean = false)

/** Milliseconds: how far into the story, and how long it is. [length] is 0 until that is known. */
@Immutable
data class Heard(val at: Long = 0, val length: Long = 0) {
    /** From 0 to 1. */
    val share get() = if (length > 0) (at.toFloat() / length).coerceIn(0f, 1f) else 0f

    /** [to], kept inside the story. Just before the end, so a jump doesn't skip the last words. */
    fun jumpedTo(to: Long) = copy(at = to.coerceIn(0, maxOf(0, length - 500)))
}

/** Reads stories aloud with the phone's own voice, also while the app is closed. Each platform brings its own player. */
interface Listening {
    /** Null when nothing is on. */
    val now: StateFlow<NowPlaying?>

    /** Which of the track's pieces is being said. Apart from [now], so only what follows the voice sees it change. */
    val piece: StateFlow<Int>

    fun heard(): Heard

    /** Goes on from [at], in milliseconds. */
    fun jump(at: Long)

    /** Plays [tracks] in order, starting from the story [from]. */
    fun play(tracks: List<Track>, from: Long)

    fun toggle()

    /** After the last story, listening ends. */
    fun next()
}
