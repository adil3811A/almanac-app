package com.adil.almanac

import android.app.Application
import com.adil.almanac.data.EditionRepository
import com.adil.almanac.data.SETTINGS_FILE
import com.adil.almanac.data.createRepository
import com.adil.almanac.data.openSettings
import com.adil.almanac.stats.StatsSession
import com.adil.almanac.widget.WidgetSource
import com.adil.almanac.widget.keepWidgetsFresh

class AlmanacApplication : Application(), WidgetSource {
    lateinit var stats: StatsSession
        private set

    override val repository: EditionRepository by lazy {
        createRepository(this, BuildConfig.BASE_URL, sample = if (BuildConfig.BUILD_TYPE == "release") null else ::sample)
    }

    val settings by lazy { openSettings(filesDir.resolve(SETTINGS_FILE).path) }

    override fun onCreate() {
        super.onCreate()
        stats = StatsSession(this)
        keepWidgetsFresh(this)
    }

    private suspend fun sample() = assets.open("sample-edition.json").bufferedReader().use { it.readText() }
}
