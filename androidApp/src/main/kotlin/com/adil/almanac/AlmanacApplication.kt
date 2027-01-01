package com.adil.almanac

import android.app.Application
import android.os.Build
import com.adil.almanac.alerts.followAlerts
import com.adil.almanac.audio.AndroidListening
import com.adil.almanac.audio.AndroidNaturalVoice
import com.adil.almanac.audio.canListen
import com.adil.almanac.audio.canSpeakNaturally
import com.adil.almanac.data.EditionRepository
import com.adil.almanac.data.RepositorySource
import com.adil.almanac.data.SETTINGS_FILE
import com.adil.almanac.data.Storage
import com.adil.almanac.data.openSettings
import com.adil.almanac.model.canSummarise
import com.adil.almanac.stats.StatsSession
import com.adil.almanac.widget.keepWidgetsFresh
import java.io.File

class AlmanacApplication : Application(), RepositorySource {
    lateinit var stats: StatsSession
        private set

    private val storage by lazy { Storage(this, BuildConfig.BASE_URL) }

    override val repository: EditionRepository by lazy { storage.repository }

    /** Null on a phone without a voice. */
    val listening by lazy { if (canListen(this)) AndroidListening(this) else null }

    /** Not in the store version until Adil says so. Null hides everything about summaries. */
    val summaries by lazy {
        if (BuildConfig.BUILD_TYPE != "release" && canSummarise()) storage.summaries else null
    }

    /** The natural voice for listening. Not in the store version either, until Adil says so. */
    val voice by lazy {
        if (BuildConfig.BUILD_TYPE != "release" && canSpeakNaturally() && listening != null) AndroidNaturalVoice(this) else null
    }

    val settings by lazy { openSettings(filesDir.resolve(SETTINGS_FILE).path) }

    override val storiesADay get() = settings.count

    override fun onCreate() {
        super.onCreate()
        // The model and the voice run in processes of their own and need nothing of this.
        if (inOwnProcess()) return
        stats = StatsSession(this)
        keepWidgetsFresh(this)
        followAlerts(this, settings.alerts, if (BuildConfig.BUILD_TYPE == "release") "breaking" else "breaking-test")
    }

    private fun inOwnProcess(): Boolean {
        val name = if (Build.VERSION.SDK_INT >= 28) getProcessName() else {
            runCatching { File("/proc/self/cmdline").readText().trim('\u0000', ' ') }.getOrDefault("")
        }
        return name.endsWith(":model") || name.endsWith(":voice")
    }
}
