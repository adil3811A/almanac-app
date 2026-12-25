package com.adil.almanac

import android.app.Application
import com.adil.almanac.data.EditionRepository
import com.adil.almanac.data.SETTINGS_FILE
import com.adil.almanac.data.createRepository
import com.adil.almanac.data.openSettings

class AlmanacApplication : Application() {
    val repository: EditionRepository by lazy {
        createRepository(this, BuildConfig.BASE_URL, sample = if (BuildConfig.BUILD_TYPE == "release") null else ::sample)
    }

    val settings by lazy { openSettings(filesDir.resolve(SETTINGS_FILE).path) }

    private suspend fun sample() = assets.open("sample-edition.json").bufferedReader().use { it.readText() }
}
