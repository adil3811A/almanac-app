package com.adil.almanac.data

/** Implemented by the application, for the widget and the player. Android starts those without the app's screens. */
interface RepositorySource {
    val repository: EditionRepository
}
