package com.adil.almanac.model

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.StateFlow

enum class ModelKind { Small, Better, Imported }

/**
 * An AI model that writes summaries on this phone.
 *
 * @param best the one that suits this phone.
 */
@Immutable
data class Model(val id: String, val kind: ModelKind, val bytes: Long, val best: Boolean = false)

/**
 * @param installed the model in use. It stays until another one works.
 * @param coming the model being downloaded or imported.
 * @param checking [coming] has arrived and is being tried out.
 */
@Immutable
data class ModelState(val installed: Model? = null, val coming: Model? = null, val checking: Boolean = false)

sealed interface Summary {
    data object None : Summary

    /** The article is being read. */
    data object Reading : Summary

    /** Grows while it is being written. */
    data class Written(val text: String) : Summary

    /** The article's site doesn't let apps read it. */
    data object Blocked : Summary
}

/** Summaries written on the phone. Optional: the app works fully without them. The screens only know this. */
interface Summaries {
    /** The models to choose from. */
    val models: List<Model>

    val state: StateFlow<ModelState>

    /** How much of the coming model has arrived, in bytes. Apart from [state], as it changes all the time. */
    val arrived: StateFlow<Long>

    fun download(model: Model)

    /** Lets the reader pick a model file. */
    fun import()

    /** Stops the coming model. The installed one stays. */
    fun cancel()

    /** Deletes the installed model. */
    fun remove()

    /** Always the same flow for the same story. */
    fun of(story: Long): StateFlow<Summary>

    fun summarise(story: Long)

    /** The reader says that this summary is wrong or harmful. */
    fun report(story: Long)
}
