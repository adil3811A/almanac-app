package com.adil.almanac.model

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.StateFlow

/**
 * An AI model that writes summaries on this phone.
 *
 * @param best the one that suits this phone.
 * @param here it is on this phone, downloaded or imported.
 */
@Immutable
data class Model(
    val id: String,
    val name: String,
    val note: String,
    val bytes: Long,
    val best: Boolean = false,
    val here: Boolean = false,
) {
    val imported get() = id.startsWith(IMPORTED)
}

/** Why a model couldn't be added. */
enum class Problem { NoSpace, Stopped, WrongFile, DoesNotWork }

/**
 * @param models the ones the app offers and the ones on this phone.
 * @param inUse the model that writes. Null if there is none.
 * @param coming the model being downloaded or imported.
 * @param waiting the download goes on once there is Wi-Fi.
 * @param checking [coming] has arrived and is being tried out.
 * @param problem what went wrong the last time.
 */
@Immutable
data class ModelState(
    val models: List<Model> = emptyList(),
    val inUse: Model? = null,
    val coming: Model? = null,
    val waiting: Boolean = false,
    val checking: Boolean = false,
    val problem: Problem? = null,
)

/** Why there is no summary, although it can be tried again. */
enum class Trouble { Offline, NotSure, ModelStopped }

sealed interface Summary {
    data object None : Summary

    /** The article is being read. */
    data object Reading : Summary

    /** Grows by whole sentences while it is being written. */
    data class Written(val text: String) : Summary

    /** The article's site doesn't let apps read it. */
    data object Blocked : Summary

    data class Failed(val trouble: Trouble) : Summary
}

/** The story to summarise. */
@Immutable
data class Article(val id: Long, val title: String, val source: String, val url: String)

/** Summaries written on the phone. Optional: the app works fully without them. The screens only know this. */
interface Summaries {
    val state: StateFlow<ModelState>

    /** How much of the coming model has arrived, in bytes. Apart from [state], as it changes all the time. */
    val arrived: StateFlow<Long>

    /** False until there is an address to send reports to. */
    val canReport: Boolean

    fun download(model: Model)

    /** Lets the reader pick a model file. */
    fun import()

    /** Stops the coming model. The ones on the phone stay. */
    fun cancel()

    /** Writes with [model] from now on. It must be on the phone. */
    fun use(model: Model)

    /** Deletes [model] from the phone, downloaded or imported. */
    fun remove(model: Model)

    /** Always the same flow for the same story. */
    fun of(story: Long): StateFlow<Summary>

    fun summarise(article: Article)

    /** The summaries there are, by story. Empty without a model, as stories don't show them then either. */
    suspend fun written(): Map<Long, String>

    /** The reader says that this summary is wrong or harmful. */
    fun report(story: Long)
}
