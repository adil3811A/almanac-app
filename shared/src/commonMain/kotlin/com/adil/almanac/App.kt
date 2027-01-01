package com.adil.almanac

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.back
import almanac.shared.generated.resources.done
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.adil.almanac.audio.Listening
import com.adil.almanac.audio.NaturalVoice
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import com.adil.almanac.ui.StoryItem
import com.adil.almanac.audio.inShort
import com.adil.almanac.audio.inFull
import com.adil.almanac.audio.Track
import com.adil.almanac.data.EditionRepository
import com.adil.almanac.data.Settings
import com.adil.almanac.data.SettingsStore
import com.adil.almanac.model.Summaries
import com.adil.almanac.ui.AlmanacColors
import com.adil.almanac.ui.AlmanacTheme
import com.adil.almanac.ui.Glyph
import com.adil.almanac.ui.GlyphButton
import com.adil.almanac.ui.HowItWorks
import com.adil.almanac.ui.ModelScreen
import com.adil.almanac.ui.VoiceScreen
import com.adil.almanac.ui.Onboarding
import com.adil.almanac.ui.Picker
import com.adil.almanac.ui.PlayerBar
import com.adil.almanac.ui.SettingsScreen
import com.adil.almanac.ui.SettingsViewModel
import com.adil.almanac.ui.SlideOver
import com.adil.almanac.ui.StoryOverlay
import com.adil.almanac.ui.StoryStage
import com.adil.almanac.ui.TodayScreen
import com.adil.almanac.ui.TodayState
import com.adil.almanac.ui.TodayViewModel
import com.adil.almanac.ui.Tour
import com.adil.almanac.ui.TourOverlay
import com.adil.almanac.ui.almanacTween
import org.jetbrains.compose.resources.stringResource

private const val NO_STORY = -1L

/**
 * @param addWidget null where the home screen can't add one.
 * @param onVersion a tap on the version name in Settings. Null where it does nothing.
 * @param listening null where stories can't be listened to yet.
 * @param summaries null where they can't be written. Everything about them is then hidden.
 * @param voice the natural voice, null where it can't be had.
 * @param asked the story tapped on the widget or in an alert, null when there is none.
 * @param onAsked called once that story has been dealt with.
 */
@Composable
fun App(
    repository: EditionRepository,
    store: SettingsStore,
    addWidget: (() -> Unit)?,
    version: String,
    onVersion: (() -> Unit)?,
    asked: Long? = null,
    onAsked: () -> Unit = {},
    listening: Listening? = null,
    summaries: Summaries? = null,
    voice: NaturalVoice? = null,
) = AlmanacTheme {
    val choices = viewModel { SettingsViewModel(store) }
    val today = viewModel { TodayViewModel(repository, choices.settings) }
    val state by today.state.collectAsStateWithLifecycle()
    val settings by choices.settings.collectAsStateWithLifecycle()
    LifecycleResumeEffect(today) {
        today.refresh()
        onPauseOrDispose { }
    }
    Box(Modifier.fillMaxSize().background(AlmanacColors.Background)) {
        settings?.let { Screens(it, state, choices, today, addWidget, version, onVersion, asked, onAsked, listening, summaries, voice) }
    }
}

@Composable
private fun Screens(
    settings: Settings,
    state: TodayState,
    choices: SettingsViewModel,
    today: TodayViewModel,
    addWidget: (() -> Unit)?,
    version: String,
    onVersion: (() -> Unit)?,
    asked: Long?,
    onAsked: () -> Unit,
    listening: Listening?,
    summaries: Summaries?,
    voice: NaturalVoice?,
) {
    // The app rises over the last onboarding step. A returning reader sees it at once.
    val entrance = remember { Animatable(if (settings.onboarded) 1f else 0f) }
    val entered by remember { derivedStateOf { entrance.value == 1f } }
    LaunchedEffect(settings.onboarded) { if (settings.onboarded) entrance.animateTo(1f, almanacTween(500)) }

    if (!entered) {
        Onboarding(
            settings = settings,
            today = state as? TodayState.Ready,
            addWidget = addWidget,
            onCount = { count -> choices.change { it.copy(count = count) } },
            onFinish = { alerts -> choices.change { it.copy(alerts = alerts, onboarded = true) } },
        )
    }
    if (settings.onboarded) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = entrance.value
                translationY = (1f - entrance.value) * 32.dp.toPx()
            },
        ) { Reader(settings, state, choices, today, entered, version, onVersion, asked, onAsked, listening, summaries, voice) }
    }
}

@Composable
private fun Reader(
    settings: Settings,
    state: TodayState,
    choices: SettingsViewModel,
    today: TodayViewModel,
    entered: Boolean,
    version: String,
    onVersion: (() -> Unit)?,
    asked: Long?,
    onAsked: () -> Unit,
    listening: Listening?,
    summaries: Summaries?,
    voice: NaturalVoice?,
) {
    val scope = rememberCoroutineScope()
    val now = listening?.now?.collectAsStateWithLifecycle()?.value
    val stage = remember { StoryStage(scope, today::markRead) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    var howOpen by rememberSaveable { mutableStateOf(false) }
    var modelsOpen by rememberSaveable { mutableStateOf(false) }
    var voiceOpen by rememberSaveable { mutableStateOf(false) }
    val spoken = voice?.state?.collectAsStateWithLifecycle()?.value
    val models = summaries?.state?.collectAsStateWithLifecycle()?.value

    // A story stays open through a rotation, or when Android has closed the app in the background.
    var reading by rememberSaveable { mutableLongStateOf(NO_STORY) }
    var visit by rememberSaveable { mutableIntStateOf(0) }
    var restored by remember { mutableStateOf(reading == NO_STORY) }
    if (!restored && state is TodayState.Ready) {
        LaunchedEffect(Unit) {
            // A story tapped on the widget comes instead of the one that was open.
            val tapped = state.stories.any { it.id == asked }
            state.stories.find { it.id == reading && !tapped }?.let {
                today.prepare(it)
                stage.restore(it, visit)
            }
            restored = true
        }
    }
    if (restored) {
        val open = if (stage.isOpen) stage.story?.id ?: NO_STORY else NO_STORY
        LaunchedEffect(open, stage.visit) {
            reading = open
            visit = stage.visit
        }
    }

    if (restored && asked != null && state is TodayState.Ready) {
        LaunchedEffect(asked) {
            // If the story can't be found, the app just stays on today.
            (state.stories.find { it.id == asked } ?: today.find(asked))?.let {
                pickerOpen = false
                howOpen = false
                modelsOpen = false
                voiceOpen = false
                settingsOpen = false
                today.prepare(it)
                stage.show(it)
            }
            onAsked()
        }
    }

    // Once, right after the welcome. Never over a story that was asked for.
    val tour = remember(settings.toured) { if (settings.toured) null else Tour() }
    val touring = tour != null && entered && asked == null && !stage.isOpen &&
        state is TodayState.Ready && state.stories.isNotEmpty()

    // Getting the words takes a moment. A second tap takes the place of the first.
    var asking by remember { mutableStateOf<Job?>(null) }
    fun read(tracks: suspend () -> List<Track>) {
        asking?.cancel()
        asking = scope.launch {
            val words = withContext(Dispatchers.Default) { tracks() }.filter { it.pieces.isNotEmpty() }
            if (words.isNotEmpty()) listening?.play(words, words.first().id)
        }
    }

    // TalkBack must not reach the screens underneath.
    fun hiddenWhen(covered: Boolean) = if (covered) Modifier.clearAndSetSemantics {} else Modifier

    Box(hiddenWhen(stage.isOpen || settingsOpen || touring)) {
        TodayScreen(
            state = state,
            stage = stage,
            forYou = settings.interests.isNotEmpty(),
            onPrepare = today::prepare,
            onSettings = { settingsOpen = true },
            onRetry = today::refresh,
            listening = listening,
            onListen = { stories ->
                read {
                    val written = summaries?.written().orEmpty()
                    stories.map { it.short(written[it.id]) }
                }
            },
            now = now,
            tour = tour,
        )
    }
    StoryOverlay(
        stage, today::body, today::prepare, listening,
        onListen = { story -> read { listOf(story.whole(today.article(story))) } }, now, summaries,
        onSwiped = if (settings.swiped) null else ({ choices.change { it.copy(swiped = true) } }),
    )
    if (listening != null) {
        Box(hiddenWhen(settingsOpen || stage.pictures.isOpen).fillMaxSize(), Alignment.BottomCenter) {
            PlayerBar(listening, now, covered = { stage.pictures.progress.value })
        }
    }
    SlideOver(settingsOpen, onBack = { settingsOpen = false }, covered = pickerOpen || howOpen || modelsOpen || voiceOpen) {
        Box(hiddenWhen(pickerOpen || howOpen || modelsOpen || voiceOpen)) {
            SettingsScreen(
                settings = settings,
                version = version,
                onVersion = onVersion,
                onAlerts = { on -> choices.change { it.copy(alerts = on) } },
                onCount = { count -> choices.change { it.copy(count = count) } },
                onInterests = { pickerOpen = true },
                models = models,
                onModels = { modelsOpen = true },
                voice = spoken,
                onVoice = { voiceOpen = true },
                onHow = { howOpen = true },
                onBack = { settingsOpen = false },
            )
        }
    }
    SlideOver(pickerOpen, onBack = { pickerOpen = false }) {
        Box(Modifier.statusBarsPadding()) {
            Picker(
                settings.interests, choices::toggle, stringResource(Res.string.done), { pickerOpen = false },
                Modifier.padding(top = 68.dp),
            )
            GlyphButton(
                Glyph.Back, stringResource(Res.string.back), { pickerOpen = false },
                Modifier.padding(start = 12.dp, top = 8.dp),
            )
        }
    }
    SlideOver(howOpen, onBack = { howOpen = false }) {
        HowItWorks(summaries = summaries != null, voice = voice != null) { howOpen = false }
    }
    if (summaries != null && models != null) {
        SlideOver(modelsOpen, onBack = { modelsOpen = false }) { ModelScreen(summaries, models) { modelsOpen = false } }
    }
    if (voice != null && spoken != null) {
        SlideOver(voiceOpen, onBack = { voiceOpen = false }) { VoiceScreen(voice, spoken) { voiceOpen = false } }
    }
    if (tour != null && touring) TourOverlay(tour) { choices.change { it.copy(toured = true) } }
}

/** With the AI's summary, if there is one, instead of the publisher's short text. */
private fun StoryItem.short(summary: String?) = Track(id, title, source, inShort(title, summary ?: text), whole = false)

private fun StoryItem.whole(article: List<String>) = Track(id, title, source, inFull(title, text, article), whole = true)
