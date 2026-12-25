package com.adil.almanac.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.first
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
)

const val SETTINGS_FILE = "settings.preferences_pb"

/** Everything the reader has chosen. It never leaves the phone. */
class SettingsStore(private val store: DataStore<Preferences>) {
    suspend fun load(): Settings = store.data.first().let {
        Settings(
            count = (it[COUNT] ?: 20).coerceIn(MIN_STORIES, MAX_STORIES),
            interests = it[INTERESTS].orEmpty(),
            alerts = it[ALERTS] ?: false,
            onboarded = it[ONBOARDED] ?: false,
        )
    }

    suspend fun save(settings: Settings) {
        store.edit {
            it[COUNT] = settings.count
            it[INTERESTS] = settings.interests
            it[ALERTS] = settings.alerts
            it[ONBOARDED] = settings.onboarded
        }
    }

    private companion object {
        val COUNT = intPreferencesKey("stories_a_day")
        val INTERESTS = stringSetPreferencesKey("interests")
        val ALERTS = booleanPreferencesKey("alerts")
        val ONBOARDED = booleanPreferencesKey("onboarded")
    }
}

/** Call once per app: two stores on one file are not allowed. */
fun openSettings(path: String) = SettingsStore(PreferenceDataStoreFactory.createWithPath { path.toPath() })
