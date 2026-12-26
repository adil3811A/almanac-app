package com.adil.almanac

import android.app.Application
import com.adil.almanac.alerts.followAlerts
import com.adil.almanac.audio.AndroidListening
import com.adil.almanac.data.EditionRepository
import com.adil.almanac.data.RepositorySource
import com.adil.almanac.data.SETTINGS_FILE
import com.adil.almanac.data.createRepository
import com.adil.almanac.data.openSettings
import com.adil.almanac.stats.StatsSession
import com.adil.almanac.widget.keepWidgetsFresh

class AlmanacApplication : Application(), RepositorySource {
    lateinit var stats: StatsSession
        private set

    override val repository: EditionRepository by lazy {
        createRepository(this, BuildConfig.BASE_URL, sample = if (BuildConfig.BUILD_TYPE == "release") null else ::sample)
    }

    val listening by lazy { AndroidListening(this) }

    val settings by lazy { openSettings(filesDir.resolve(SETTINGS_FILE).path) }

    override val storiesADay get() = settings.count

    override fun onCreate() {
        super.onCreate()
        stats = StatsSession(this)
        keepWidgetsFresh(this)
        followAlerts(this, settings.alerts, if (BuildConfig.BUILD_TYPE == "release") "breaking" else "breaking-test")
    }

    private suspend fun sample() = assets.open("sample-edition.json").bufferedReader().use { it.readText() }
}
