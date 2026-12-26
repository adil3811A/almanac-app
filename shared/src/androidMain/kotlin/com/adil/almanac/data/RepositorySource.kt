package com.adil.almanac.data

import kotlinx.coroutines.flow.Flow

/** Implemented by the application, for the widget and the player. Android starts those without the app's screens. */
interface RepositorySource {
    val repository: EditionRepository

    /** How many stories the reader wants. It limits the widgets too. */
    val storiesADay: Flow<Int>
}
