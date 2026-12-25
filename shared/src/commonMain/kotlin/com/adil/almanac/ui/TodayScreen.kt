package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.cant_load
import almanac.shared.generated.resources.quiet_topic
import almanac.shared.generated.resources.read_count
import almanac.shared.generated.resources.try_again
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private const val NOT_CHOSEN = -1L
private const val NONE = -2L

@Composable
fun TodayScreen(state: TodayState, onRetry: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(AlmanacColors.Background)
            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout)),
    ) {
        when (state) {
            TodayState.Loading -> Unit
            TodayState.Unreachable -> Unreachable(onRetry)
            is TodayState.Ready -> Edition(state)
        }
    }
}

@Composable
private fun Edition(state: TodayState.Ready) {
    var topic by rememberSaveable { mutableStateOf(Topic.All) }
    var openId by rememberSaveable { mutableLongStateOf(NOT_CHOSEN) }
    // Counts topic changes. While one is running, rows glide to their new places.
    var change by remember { mutableStateOf(0) }
    var glide by remember { mutableStateOf(false) }
    val list = rememberLazyListState()

    val shown = remember(state.stories, topic) { state.stories.filter(topic::has) }
    val read = remember(state.stories) { state.stories.map { it.read } }
    // Until the reader chooses, the first story is open.
    val open = if (openId == NOT_CHOSEN) shown.firstOrNull()?.id else openId

    val scope = rememberCoroutineScope()
    val scrubber = remember(list) { Scrubber(list, scope) }
    // The line of each shown story.
    val lines = remember(state.stories, topic) { state.stories.indices.filter { topic.has(state.stories[it]) } }

    // A finger on the list always wins over the slider.
    LaunchedEffect(list, scrubber) {
        list.interactionSource.interactions.collect { if (it is DragInteraction.Start) scrubber.letGo() }
    }

    LaunchedEffect(change) {
        if (change > 0) {
            delay(AlmanacMs + 60L)
            glide = false
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        list,
        contentPadding = PaddingValues(
            bottom = 32.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        ),
    ) {
        item(key = "date", contentType = "date") {
            BasicText(
                state.date,
                Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp).semantics { heading() },
                style = type.date,
            )
        }
        // Stays at the top, so the lines never slide away from under the finger.
        stickyHeader(key = "pinned", contentType = "pinned") {
            Column(Modifier.background(AlmanacColors.Background)) {
                ProgressLines(
                    read = read,
                    lines = lines,
                    scrubber = scrubber,
                    onLand = { place -> shown.getOrNull(place)?.let { openId = it.id } },
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Caption(read, shown, scrubber)
                TopicBar(topic, onSelect = { picked ->
                    if (picked != topic) {
                        scrubber.letGo()
                        topic = picked
                        openId = NOT_CHOSEN
                        glide = true
                        change++
                        // Further down the list, start the new topic from its first story.
                        if (list.firstVisibleItemIndex >= PINNED_INDEX) list.requestScrollToItem(PINNED_INDEX)
                    }
                })
            }
        }
        items(shown, key = { it.id }, contentType = { "story" }) { story ->
            StoryRow(
                story = story,
                open = story.id == open,
                glide = glide,
                onToggle = { openId = if (story.id == open) NONE else story.id },
                modifier = Modifier.animateItem(
                    fadeInSpec = if (glide) almanacTween() else null,
                    placementSpec = if (glide) almanacTween() else null,
                    fadeOutSpec = if (glide) almanacTween(140) else null,
                ),
            )
        }
        if (shown.isEmpty()) {
            item(key = "quiet", contentType = "quiet") {
                BasicText(
                    stringResource(Res.string.quiet_topic),
                    Modifier.animateItem(almanacTween(), null, null).padding(horizontal = 20.dp, vertical = 28.dp),
                    style = type.headline,
                    color = { AlmanacColors.Summary },
                )
            }
        }
    }
}

/** How much has been read. While the lines are dragged, the story under the finger instead. */
@Composable
private fun Caption(read: List<Boolean>, shown: List<StoryItem>, scrubber: Scrubber) {
    val story by remember(shown, scrubber) {
        derivedStateOf { shown.getOrNull(scrubber.mark.roundToInt().coerceAtMost(shown.lastIndex)) }
    }
    Box(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 10.dp)) {
        BasicText(
            stringResource(Res.string.read_count, read.count { it }, read.size),
            Modifier.graphicsLayer { alpha = 1f - scrubber.lift.value },
            style = type.label,
            color = { AlmanacColors.Small },
        )
        BasicText(
            story?.let { "${it.rank}  ${it.title}" }.orEmpty(),
            Modifier
                .graphicsLayer {
                    alpha = scrubber.lift.value
                    translationY = (1f - scrubber.lift.value) * 6.dp.toPx()
                }
                .clearAndSetSemantics {},
            style = type.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Unreachable(onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), Arrangement.Center) {
        BasicText(stringResource(Res.string.cant_load), style = type.headline)
        Box(
            Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onRetry),
            Alignment.CenterStart,
        ) {
            BasicText(stringResource(Res.string.try_again), style = type.topic, color = { AlmanacColors.Gold })
        }
    }
}
