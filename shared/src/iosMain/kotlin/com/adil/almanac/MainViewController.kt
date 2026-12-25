package com.adil.almanac

import androidx.compose.ui.window.ComposeUIViewController
import com.adil.almanac.data.SETTINGS_FILE
import com.adil.almanac.data.createRepository
import com.adil.almanac.data.documents
import com.adil.almanac.data.openSettings
import platform.Foundation.NSBundle

private val repository by lazy { createRepository("http://localhost:8000") }
private val settings by lazy { openSettings("$documents/$SETTINGS_FILE") }

private val version = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: ""

fun MainViewController() = ComposeUIViewController {
    App(repository, settings, addWidget = null, version = version, onVersion = null)
}
