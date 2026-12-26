package com.adil.almanac

import android.app.Application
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
        val release = BuildConfig.BUILD_TYPE == "release"
        createRepository(
            this, BuildConfig.BASE_URL,
            sample = if (release) null else ::sample,
            // Until the backend makes audio, test builds read out one sample recording.
            sampleAudio = if (release) null else "asset:///sample-audio.mp3",
        )
    }

    val listening by lazy { AndroidListening(this) }

    val settings by lazy { openSettings(filesDir.resolve(SETTINGS_FILE).path) }

    override fun onCreate() {
        super.onCreate()
        stats = StatsSession(this)
        keepWidgetsFresh(this)
    }

    private suspend fun sample() = assets.open("sample-edition.json").bufferedReader().use { it.readText() }
}
