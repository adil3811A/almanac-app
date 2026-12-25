package com.adil.almanac

import androidx.compose.ui.window.ComposeUIViewController
import com.adil.almanac.data.SETTINGS_FILE
import com.adil.almanac.data.createRepository
import com.adil.almanac.data.documents
import com.adil.almanac.data.openSettings

private val repository by lazy { createRepository("http://localhost:8000") }
private val settings by lazy { openSettings("$documents/$SETTINGS_FILE") }

fun MainViewController() = ComposeUIViewController { App(repository, settings, addWidget = null) }
