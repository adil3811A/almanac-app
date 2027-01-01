package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.cant_load
import almanac.shared.generated.resources.listen_today
import almanac.shared.generated.resources.pause
import almanac.shared.generated.resources.quiet_for_you
import almanac.shared.generated.resources.quiet_topic
import almanac.shared.generated.resources.read_count
import almanac.shared.generated.resources.resume
import almanac.shared.generated.resources.settings
import almanac.shared.generated.resources.try_again
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import com.adil.almanac.audio.Listening
import com.adil.almanac.audio.NowPlaying
import org.jetbrains.compose.resources.stringResource

private const val NOT_CHOSEN = -1L
private const val NONE = -2L

/** Frames until every row has its new height after a swipe between full stories. */
private const val SETTLE_FRAMES = 4

@Composable
fun TodayScreen(
    state: TodayState,
    stage: StoryStage,
    forYou: Boolean,
    onPrepare: (StoryItem) -> Unit,
    onSettings: () -> Unit,
    onRetry: () -> Unit,
    listening: Listening? = null,
    onListen: (List<StoryItem>) -> Unit = {},
    now: NowPlaying? = null,
    tour: Tour? = null,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(AlmanacColors.Background)
            // Steps back and dims while a story grows over it. Hidden once the story covers it.
            .drawWithContent {
                val p = stage.progress.value
                if (p == 1f && stage.isOpen) return@drawWithContent
                drawContent()
                if (p > 0f) drawRect(AlmanacColors.Background, alpha = 0.6f * p)
            }
            .graphicsLayer {
                scaleX = 1f - 0.04f * stage.progress.value
                scaleY = scaleX
            }
            .onPlaced { stage.list = it }
            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout)),
    ) {
        when (state) {
            TodayState.Loading -> Unit
            TodayState.Unreachable -> Unreachable(onRetry)
            is TodayState.Ready -> Edition(state, stage, forYou, onPrepare, onSettings, listening, onListen, now, tour)
        }
    }
}

@Composable
private fun Edition(
    state: TodayState.Ready,
    stage: StoryStage,
    forYou: Boolean,
    onPrepare: (StoryItem) -> Unit,
    onSettings: () -> Unit,
    listening: Listening?,
    onListen: (List<StoryItem>) -> Unit,
    now: NowPlaying?,
    tour: Tour?,
) {
    var picked by rememberSaveable { mutableStateOf(Topic.All) }
    // Without interests there is no For you.
    val topic = if (picked == Topic.ForYou && !forYou) Topic.All else picked
    val topics = remember(forYou) { Topic.entries.filter { it != Topic.ForYou || forYou } }
    var openId by rememberSaveable { mutableLongStateOf(NOT_CHOSEN) }
    // Counts topic changes. While one is running, rows glide to their new places.
    var change by remember { mutableStateOf(0) }
    var glide by remember { mutableStateOf(false) }
    val list = rememberLazyListState()

    val shown = remember(state.stories, topic) { state.stories.filter(topic::has) }
    val read = remember(state.stories) { state.stories.map { it.read } }
    // Until the reader chooses, the first story is open.
    val open = if (openId == NOT_CHOSEN) shown.firstOrNull()?.id else openId

    LaunchedEffect(open) { shown.find { it.id == open }?.let(onPrepare) }

    val scope = rememberCoroutineScope()
    val scrubber = remember(list) { Scrubber(list, scope) }
    // The line of each shown story.
    val lines = remember(state.stories, topic) { state.stories.indices.filter { topic.has(state.stories[it]) } }

    // A finger on the list always wins over the slider.
    LaunchedEffect(list, scrubber) {
        list.interactionSource.interactions.collect { if (it is DragInteraction.Start) scrubber.letGo() }
    }

    SideEffect { stage.shown = shown }
    // The list follows a swipe between full stories, unseen, so closing one lands on its own card.
    val turned = stage.turned
    LaunchedEffect(turned) {
        val place = shown.indexOfFirst { it.id == turned }
        if (place < 0) return@LaunchedEffect
        scrubber.letGo()
        openId = shown[place].id
        // Rows take their new heights at once, but only over the next frames. The story above folds up
        // then and would pull this one behind the pinned lines, so its place is asked for again.
        glide = true
        change++
        repeat(SETTLE_FRAMES) {
            list.showStory(if (place == 0) -1f else place.toFloat())
            withFrameNanos {}
        }
    }

    // The list glides along when the voice goes on to the next story. Not if the reader has scrolled away.
    val heard = now?.track?.takeIf { !it.whole }?.id ?: NONE
    var followed by rememberSaveable { mutableLongStateOf(NONE) }
    LaunchedEffect(heard) {
        val before = followed
        if (heard == before) return@LaunchedEffect
        followed = heard
        val place = shown.indexOfFirst { it.id == heard }
        if (place < 0 || stage.isOpen || scrubber.held || list.isScrollInProgress) return@LaunchedEffect
        if (before != NONE && list.layoutInfo.visibleItemsInfo.none { it.key == before }) return@LaunchedEffect
        scrubber.moveTo(place.toFloat())
        openId = shown[scrubber.release()].id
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
            bottom = 32.dp + (if (now != null) PlayerBarSpace else 0.dp) + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        ),
    ) {
        item(key = "date", contentType = "date") {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DateOrName(state.date, shown, scrubber, Modifier.weight(1f))
                GlyphButton(
                    Glyph.Settings, stringResource(Res.string.settings), onSettings, color = AlmanacColors.Soft,
                )
                if (listening != null && (now != null || shown.isNotEmpty())) {
                    PlayToday(now, Modifier.padding(start = 4.dp, end = 8.dp).spot(tour, Spot.Play)) {
                        if (now != null) listening.toggle() else onListen(shown)
                    }
                }
            }
        }
        // Stays at the top, so the lines never slide away from under the finger.
        stickyHeader(key = "pinned", contentType = "pinned") {
            Column(Modifier.onPlaced { stage.pinned = it }.background(AlmanacColors.Background)) {
                Column(Modifier.spot(tour, Spot.Lines)) {
                    ProgressLines(
                        read = read,
                        lines = lines,
                        scrubber = scrubber,
                        onLand = { place -> shown.getOrNull(place)?.let { openId = it.id } },
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                    Caption(read, shown, scrubber)
                }
                TopicBar(topics, topic, onSelect = { chosen ->
                    if (chosen != topic) {
                        scrubber.letGo()
                        picked = chosen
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
                playing = story.id == now?.track?.id,
                glide = glide,
                onToggle = { openId = if (story.id == open) NONE else story.id },
                onOpen = { stage.open(story) },
                onCard = { stage.placed(story.id, it) },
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
                    stringResource(if (topic == Topic.ForYou) Res.string.quiet_for_you else Res.string.quiet_topic),
                    Modifier.animateItem(almanacTween(), null, null).padding(horizontal = 20.dp, vertical = 28.dp),
                    style = type.headline,
                    color = { AlmanacColors.Summary },
                )
            }
        }
        if (topic == Topic.All && read.isNotEmpty() && read.all { it }) {
            item(key = "end", contentType = "end") {
                AllCaughtUp(read.size, Modifier.animateItem(almanacTween(), null, null))
            }
        }
    }
}

/** Plays the chosen topic from the top. While something is on, it pauses and resumes that. */
@Composable
private fun PlayToday(now: NowPlaying?, modifier: Modifier, onClick: () -> Unit) {
    val label = when {
        now == null -> Res.string.listen_today
        now.playing -> Res.string.pause
        else -> Res.string.resume
    }
    PlayPauseButton(
        now?.playing == true, stringResource(label), onClick, modifier,
        size = 20.dp, color = AlmanacColors.Background, fill = AlmanacColors.Gold,
    )
}

/** The date. While the lines are dragged, the name of the story under the finger instead. */
@Composable
private fun DateOrName(date: String, shown: List<StoryItem>, scrubber: Scrubber, modifier: Modifier) {
    val story by rememberMarkedStory(shown, scrubber)
    val name = { if (scrubber.nameInDate) scrubber.lift.value else 0f }
    Box(modifier) {
        BasicText(
            date,
            Modifier.semantics { heading() }.graphicsLayer { alpha = 1f - name() },
            style = type.date,
        )
        // Takes the date's height and may only grow upwards, so the lines never move under the finger.
        BasicText(
            story?.title.orEmpty(),
            Modifier
                .matchParentSize()
                .wrapContentHeight(Alignment.Bottom, unbounded = true)
                .graphicsLayer {
                    alpha = name()
                    translationY = (1f - name()) * 8.dp.toPx()
                }
                .clearAndSetSemantics {},
            style = type.headline,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** How much has been read. If the date is off screen, the story's name shows here during a drag. */
@Composable
private fun Caption(read: List<Boolean>, shown: List<StoryItem>, scrubber: Scrubber) {
    val story by rememberMarkedStory(shown, scrubber)
    val name = { if (scrubber.nameInDate) 0f else scrubber.lift.value }
    Box(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 10.dp)) {
        BasicText(
            stringResource(Res.string.read_count, read.count { it }, read.size),
            Modifier.graphicsLayer { alpha = 1f - name() },
            style = type.label,
            color = { AlmanacColors.Small },
        )
        BasicText(
            story?.let { "${it.rank}  ${it.title}" }.orEmpty(),
            Modifier
                .graphicsLayer {
                    alpha = name()
                    translationY = (1f - name()) * 6.dp.toPx()
                }
                .clearAndSetSemantics {},
            style = type.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun rememberMarkedStory(shown: List<StoryItem>, scrubber: Scrubber) = remember(shown, scrubber) {
    derivedStateOf { shown.getOrNull(scrubber.mark.roundToInt().coerceAtMost(shown.lastIndex)) }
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
