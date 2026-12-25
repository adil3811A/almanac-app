package com.adil.almanac

import androidx.compose.ui.window.ComposeUIViewController
import com.adil.almanac.data.createRepository

private val repository by lazy { createRepository("http://localhost:8000") }

fun MainViewController() = ComposeUIViewController { App(repository) }
