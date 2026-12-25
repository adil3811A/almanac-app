package com.adil.almanac.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adil.almanac.data.Settings
import com.adil.almanac.data.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Choices show at once and are saved behind the scenes. */
class SettingsViewModel(private val store: SettingsStore) : ViewModel() {
    private val current = MutableStateFlow<Settings?>(null)

    /** Null for the first moment, until the saved choices have been read. */
    val settings: StateFlow<Settings?> = current

    init {
        viewModelScope.launch {
            val saved = store.load()
            current.value = saved
            current.filterNotNull().collect { if (it !== saved) store.save(it) }
        }
    }

    fun change(by: (Settings) -> Settings) = current.update { it?.let(by) }

    fun toggle(interest: String) = change {
        it.copy(interests = if (interest in it.interests) it.interests - interest else it.interests + interest)
    }
}
