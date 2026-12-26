package com.adil.almanac.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adil.almanac.audio.Track
import com.adil.almanac.data.Edition
import com.adil.almanac.data.EditionRepository
import com.adil.almanac.data.Settings
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** After this, the reader is already doing something else. */
private const val ARRIVING_MS = 5_000L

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
    val url: String,
    /** Carries one of the chosen interests. */
    val forYou: Boolean,
    /** Empty if there is none. */
    val imageUrl: String = "",
    /** Null when it can't be listened to. */
    val audioUrl: String? = null,
)

/** The stories that can be listened to, in the same order. */
fun List<StoryItem>.tracks(): List<Track> = mapNotNull { story ->
    story.audioUrl?.let { Track(story.id, story.title, story.meta, it) }
}

sealed interface TodayState {
    data object Loading : TodayState
    data object Unreachable : TodayState

    @Immutable
    data class Ready(val date: String, val stories: List<StoryItem>) : TodayState
}

class TodayViewModel(private val repository: EditionRepository, settings: Flow<Settings?>) : ViewModel() {
    private val now = MutableStateFlow(Clock.System.now())
    private val unreachable = MutableStateFlow(false)
    private var refreshing: Job? = null

    val state: StateFlow<TodayState> =
        combine(repository.edition, now, unreachable, settings.filterNotNull()) { edition, now, unreachable, settings ->
            when {
                edition != null -> edition.toReady(now, settings)
                unreachable -> TodayState.Unreachable
                else -> TodayState.Loading
            }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayState.Loading)

    /** Full stories, ready before they are opened. An empty one couldn't be fetched. */
    private val bodies = mutableStateMapOf<Long, List<String>>()
    private val fetching = mutableSetOf<Long>()

    fun body(id: Long): List<String>? = bodies[id]

    /** Called when a summary opens, so the full story is there by the time it is wanted. */
    fun prepare(id: Long) {
        if (!bodies[id].isNullOrEmpty() || !fetching.add(id)) return
        viewModelScope.launch {
            bodies[id] = repository.body(id).orEmpty()
            fetching -= id
        }
    }

    fun markRead(id: Long) {
        viewModelScope.launch { repository.markRead(id) }
    }

    /** A story that isn't in the saved edition may be in the one being fetched right now. */
    suspend fun arriving(id: Long): StoryItem? = withTimeoutOrNull(ARRIVING_MS) {
        state.mapNotNull { state -> (state as? TodayState.Ready)?.stories?.find { it.id == id } }.first()
    }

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

private fun Edition.toReady(now: Instant, settings: Settings) = TodayState.Ready(
    date = dayAndMonth(date),
    stories = stories.take(settings.count).map { story ->
        StoryItem(
            id = story.id,
            rank = story.rank,
            title = story.title,
            meta = listOf(story.source, timeAgo(story.publishedAt, now)).filter { it.isNotEmpty() }.joinToString(", "),
            summary = story.summary,
            topic = story.topic,
            read = story.read,
            url = story.url,
            forYou = story.tags.any { it in settings.interests },
            imageUrl = story.imageUrl.orEmpty(),
            audioUrl = story.audioUrl,
        )
    },
)
