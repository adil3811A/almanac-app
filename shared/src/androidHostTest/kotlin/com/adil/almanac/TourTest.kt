package com.adil.almanac

import androidx.compose.ui.geometry.Rect
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import com.adil.almanac.data.Settings
import com.adil.almanac.data.SettingsStore
import com.adil.almanac.ui.beside
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest

private class Saved(start: Preferences) : DataStore<Preferences> {
    override val data = MutableStateFlow(start)
    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) =
        transform(data.value).also { data.value = it }
}

class TourTest {
    @Test
    fun aNewReaderIsShownAroundOnce() = runTest {
        val store = SettingsStore(Saved(emptyPreferences()))
        assertFalse(store.load().toured)
        store.save(Settings(onboarded = true))
        assertFalse(store.load().toured)
        store.save(store.load().copy(toured = true))
        assertTrue(store.load().toured)
    }

    @Test
    fun theSwipeHintIsRememberedAndShownToEveryoneOnce() = runTest {
        val store = SettingsStore(Saved(preferencesOf(booleanPreferencesKey("onboarded") to true)))
        assertFalse(store.load().swiped)
        store.save(store.load().copy(swiped = true))
        assertTrue(store.load().swiped)
    }

    @Test
    fun someoneWhoAlreadyUsesTheAppIsNot() = runTest {
        val before = preferencesOf(booleanPreferencesKey("onboarded") to true)
        assertTrue(SettingsStore(Saved(before)).load().toured)
    }

    @Test
    fun theWordsNeverCoverTheWindowWhenThereIsRoom() {
        fun at(top: Float, bottom: Float) = beside(Rect(0f, top, 400f, bottom), height = 150, top = 40, bottom = 860, gap = 16)
        assertEquals(480, at(258f, 464f))
        assertEquals(534, at(700f, 800f))
        assertEquals(710, at(50f, 850f))
    }
}
