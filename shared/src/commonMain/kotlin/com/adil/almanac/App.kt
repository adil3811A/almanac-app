package com.adil.almanac

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.adil.almanac.data.EditionRepository
import com.adil.almanac.ui.AlmanacTheme
import com.adil.almanac.ui.TodayScreen
import com.adil.almanac.ui.TodayViewModel

@Composable
fun App(repository: EditionRepository) = AlmanacTheme {
    val today = viewModel { TodayViewModel(repository) }
    val state by today.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(today) {
        today.refresh()
        onPauseOrDispose { }
    }
    TodayScreen(state, onRetry = today::refresh)
}
