package com.adil.almanac.audio

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.StateFlow

/** One story to listen to. */
@Immutable
data class Track(val id: Long, val title: String, val source: String, val url: String)

/** @param failed its audio couldn't be loaded. Playing again tries once more. */
@Immutable
data class NowPlaying(val track: Track, val playing: Boolean, val failed: Boolean = false)

/** Reads stories aloud, also while the app is closed. Each platform brings its own player. */
interface Listening {
    /** Null when nothing is on. */
    val now: StateFlow<NowPlaying?>

    /** How much of the story has been heard, from 0 to 1. */
    fun progress(): Float

    /** Plays [tracks] in order, starting from the story [from]. */
    fun play(tracks: List<Track>, from: Long)

    fun toggle()

    /** After the last story, listening ends. */
    fun next()
}
