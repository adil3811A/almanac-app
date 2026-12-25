package com.adil.almanac.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adil.almanac.data.Edition
import com.adil.almanac.data.EditionRepository
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** "Stories a day" will come from settings. It limits the whole app. */
const val MAX_STORIES = 50

@Immutable
data class StoryItem(
    val id: Long,
    val rank: Int,
    val title: String,
    /** Source and age: "Northwind blog, 2h ago". */
    val meta: String,
    val summary: String,
    val topic: String,
    val read: Boolean,
)

sealed interface TodayState {
    data object Loading : TodayState
    data object Unreachable : TodayState

    @Immutable
    data class Ready(val date: String, val stories: List<StoryItem>) : TodayState
}

class TodayViewModel(private val repository: EditionRepository) : ViewModel() {
    private val now = MutableStateFlow(Clock.System.now())
    private val unreachable = MutableStateFlow(false)
    private var refreshing: Job? = null

    val state: StateFlow<TodayState> =
        combine(repository.edition, now, unreachable) { edition, now, unreachable ->
            when {
                edition != null -> edition.toReady(now)
                unreachable -> TodayState.Unreachable
                else -> TodayState.Loading
            }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayState.Loading)

    /** Called whenever the app comes to the front. Quiet: the saved edition stays on screen. */
    fun refresh() {
        now.value = Clock.System.now()
        if (refreshing?.isActive == true) return
        refreshing = viewModelScope.launch {
            val reached = repository.refresh()
            unreachable.value = !reached
            if (reached) repository.fetchBodies()
        }
    }
}

private fun Edition.toReady(now: Instant) = TodayState.Ready(
    date = dayAndMonth(date),
    stories = stories.take(MAX_STORIES).map { story ->
        StoryItem(
            id = story.id,
            rank = story.rank,
            title = story.title,
            meta = listOf(story.source, timeAgo(story.publishedAt, now)).filter { it.isNotEmpty() }.joinToString(", "),
            summary = story.summary,
            topic = story.topic,
            read = story.read,
        )
    },
)
