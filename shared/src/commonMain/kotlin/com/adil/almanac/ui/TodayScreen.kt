package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.cant_load
import almanac.shared.generated.resources.quiet_topic
import almanac.shared.generated.resources.read_count
import almanac.shared.generated.resources.try_again
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private const val NOT_CHOSEN = -1L
private const val NONE = -2L
private const val TOPICS_INDEX = 1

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
        item(key = "header", contentType = "header") { Header(state.date, read) }
        stickyHeader(key = "topics", contentType = "topics") {
            TopicBar(topic, onSelect = { picked ->
                if (picked != topic) {
                    topic = picked
                    openId = NOT_CHOSEN
                    glide = true
                    change++
                    // Further down the list, start the new topic from its first story.
                    if (list.firstVisibleItemIndex >= TOPICS_INDEX) list.requestScrollToItem(TOPICS_INDEX)
                }
            })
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

@Composable
private fun Header(date: String, read: List<Boolean>) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 10.dp)) {
        BasicText(date, Modifier.semantics { heading() }, style = type.date)
        ProgressLines(read, Modifier.padding(top = 24.dp))
        BasicText(
            stringResource(Res.string.read_count, read.count { it }, read.size),
            Modifier.padding(top = 10.dp),
            style = type.label,
            color = { AlmanacColors.Small },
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
