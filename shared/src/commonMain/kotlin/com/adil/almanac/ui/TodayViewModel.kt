package com.adil.almanac.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adil.almanac.audio.Track
import com.adil.almanac.data.Edition
import com.adil.almanac.data.EditionRepository
import com.adil.almanac.data.Settings
import com.adil.almanac.data.Story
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
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** After this, the reader is already doing something else. */
private const val FINDING_MS = 5_000L

@Immutable
data class StoryItem(
    val id: Long,
    val rank: Int,
    val title: String,
    /** Source and age: "Northwind blog, 2h ago". */
    val meta: String,
    val source: String,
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
    story.audioUrl?.let { Track(story.id, story.title, story.source, it) }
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

    /** A story that isn't on the screen: past the reader's number of stories, newer or older. */
    suspend fun find(id: Long): StoryItem? = withTimeoutOrNull(FINDING_MS) {
        repository.story(id)?.let { (story, body) ->
            if (body.isNotEmpty()) bodies[id] = body
            story.toItem(Clock.System.now(), interests = emptySet())
        }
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
    stories = stories.take(settings.count).map { it.toItem(now, settings.interests) },
)

private fun Story.toItem(now: Instant, interests: Set<String>) = StoryItem(
    id = id,
    rank = rank,
    title = title,
    meta = listOf(source, timeAgo(publishedAt, now)).filter { it.isNotEmpty() }.joinToString(", "),
    source = source,
    summary = summary,
    topic = topic,
    read = read,
    url = url,
    forYou = tags.any { it in interests },
    imageUrl = imageUrl.orEmpty(),
    audioUrl = audioUrl,
)
