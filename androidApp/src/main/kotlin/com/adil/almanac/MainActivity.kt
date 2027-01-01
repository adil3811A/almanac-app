package com.adil.almanac

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.adil.almanac.alerts.ALERT_STORY
import com.adil.almanac.widget.EXTRA_STORY
import com.adil.almanac.widget.addTodayWidget
import com.adil.almanac.widget.canAddWidget

class MainActivity : ComponentActivity() {
    /** The story tapped on the widget or in an alert, until it is open. */
    private var asked by mutableStateOf<Long?>(null)

    private val pickModel = registerForActivityResult(ActivityResultContracts.OpenDocument()) { file ->
        if (file != null) (application as AlmanacApplication).summaries?.bring(file)
    }

    private val pick: () -> Unit = { runCatching { pickModel.launch(arrayOf("*/*")) } }

    override fun onCreate(savedInstanceState: Bundle?) {
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        super.onCreate(savedInstanceState)
        // Not after a rotation or from the recent apps: the reader may have closed that story since.
        val again = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !again) asked = storyIn(intent)
        val app = application as AlmanacApplication
        val addWidget = if (canAddWidget(this)) ({ addTodayWidget(this) }) else null
        // Model files have no type of their own. What is inside is checked later.
        app.summaries?.picker = pick
        setContent {
            App(
                app.repository, app.settings, addWidget, BuildConfig.VERSION_NAME, onVersion = app.stats::toggle,
                asked = asked, onAsked = { asked = null }, listening = app.listening,
                summaries = app.summaries, voice = app.voice,
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // After a quick return the next screen has already put its own there.
        (application as AlmanacApplication).summaries?.let { if (it.picker === pick) it.picker = null }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        storyIn(intent)?.let { asked = it }
    }

    private fun storyIn(intent: Intent) =
        if (intent.hasExtra(EXTRA_STORY)) intent.getLongExtra(EXTRA_STORY, 0L)
        else intent.getStringExtra(ALERT_STORY)?.toLongOrNull()
}
