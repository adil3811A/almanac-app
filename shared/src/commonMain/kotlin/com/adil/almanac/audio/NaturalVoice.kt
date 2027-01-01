package com.adil.almanac.audio

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.StateFlow

enum class VoiceStep { None, Download, Check, Ready }

/** Why the voice couldn't be added. */
enum class VoiceProblem { NoSpace, Stopped, DoesNotWork, TooSlow }

/**
 * @param waiting the download goes on once there is Wi-Fi.
 * @param problem what went wrong the last time.
 */
@Immutable
data class VoiceState(
    val step: VoiceStep = VoiceStep.None,
    val waiting: Boolean = false,
    val problem: VoiceProblem? = null,
)

/** An AI voice for listening that runs on this phone. Optional: without it the phone's own voice reads. */
interface NaturalVoice {
    val state: StateFlow<VoiceState>

    /** How much has arrived, in bytes. Apart from [state], as it changes all the time. */
    val arrived: StateFlow<Long>

    /** The size of the whole voice. */
    val bytes: Long

    fun download()

    /** Stops the download or the check. Nothing of it stays. */
    fun cancel()

    fun remove()
}
