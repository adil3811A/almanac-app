package com.adil.almanac

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        super.onCreate(savedInstanceState)
        val app = application as AlmanacApplication
        // TODO task 8: ask Android to pin the real widget. Until then the step is only a preview, never in release.
        val addWidget: (() -> Unit)? = if (BuildConfig.BUILD_TYPE == "release") null else ({})
        setContent { App(app.repository, app.settings, addWidget, BuildConfig.VERSION_NAME, onVersion = app.stats::toggle) }
    }
}
