package com.adil.almanac

import android.app.Application
import com.adil.almanac.data.EditionRepository
import com.adil.almanac.data.createRepository

class AlmanacApplication : Application() {
    val repository: EditionRepository by lazy {
        createRepository(this, BuildConfig.BASE_URL, sample = if (BuildConfig.BUILD_TYPE == "release") null else ::sample)
    }

    private suspend fun sample() = assets.open("sample-edition.json").bufferedReader().use { it.readText() }
}
