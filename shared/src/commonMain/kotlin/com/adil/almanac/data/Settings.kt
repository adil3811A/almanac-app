package com.adil.almanac.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import okio.Path.Companion.toPath

const val MIN_STORIES = 5
const val MAX_STORIES = 50
const val STORIES_STEP = 5

data class Settings(
    /** Stories a day. Limits the whole app. */
    val count: Int = 20,
    val interests: Set<String> = emptySet(),
    val alerts: Boolean = false,
    val onboarded: Boolean = false,
    /** Has been shown around, once. */
    val toured: Boolean = false,
    /** Knows that stories can be swiped. */
    val swiped: Boolean = false,
)

const val SETTINGS_FILE = "settings.preferences_pb"

/** Everything the reader has chosen. It never leaves the phone. */
class SettingsStore(private val store: DataStore<Preferences>) {
    /** Whether the reader wants breaking news. */
    val alerts: Flow<Boolean> = store.data.map { it[ALERTS] ?: false }.distinctUntilChanged()

    /** Stories a day. */
    val count: Flow<Int> = store.data.map { (it[COUNT] ?: 20).coerceIn(MIN_STORIES, MAX_STORIES) }.distinctUntilChanged()

    suspend fun load(): Settings = store.data.first().let {
        Settings(
            count = (it[COUNT] ?: 20).coerceIn(MIN_STORIES, MAX_STORIES),
            interests = it[INTERESTS].orEmpty(),
            alerts = it[ALERTS] ?: false,
            onboarded = it[ONBOARDED] ?: false,
            // Someone who was here before the tour existed already knows the app.
            toured = it[TOURED] ?: it[ONBOARDED] ?: false,
            swiped = it[SWIPED] ?: false,
        )
    }

    suspend fun save(settings: Settings) {
        store.edit {
            it[COUNT] = settings.count
            it[INTERESTS] = settings.interests
            it[ALERTS] = settings.alerts
            it[ONBOARDED] = settings.onboarded
            it[TOURED] = settings.toured
            it[SWIPED] = settings.swiped
        }
    }

    private companion object {
        val COUNT = intPreferencesKey("stories_a_day")
        val INTERESTS = stringSetPreferencesKey("interests")
        val ALERTS = booleanPreferencesKey("alerts")
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val TOURED = booleanPreferencesKey("toured")
        val SWIPED = booleanPreferencesKey("swiped")
    }
}

/** Call once per app: two stores on one file are not allowed. */
fun openSettings(path: String) = SettingsStore(PreferenceDataStoreFactory.createWithPath { path.toPath() })
