package com.adil.almanac

import androidx.compose.ui.window.ComposeUIViewController
import com.adil.almanac.data.SETTINGS_FILE
import com.adil.almanac.data.createRepository
import com.adil.almanac.data.documents
import com.adil.almanac.data.openSettings
import platform.Foundation.NSBundle

// Firebase Hosting, the same as in the Android app. The backend uploads each edition there.
private val repository by lazy { createRepository("https://almanac-ai-news.web.app") }
private val settings by lazy { openSettings("$documents/$SETTINGS_FILE") }

private val version = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: ""

fun MainViewController() = ComposeUIViewController {
    App(repository, settings, addWidget = null, version = version, onVersion = null)
}
