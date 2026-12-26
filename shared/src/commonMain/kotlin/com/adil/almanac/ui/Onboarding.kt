package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.add_widget
import almanac.shared.generated.resources.alert_now
import almanac.shared.generated.resources.ask_no
import almanac.shared.generated.resources.ask_text
import almanac.shared.generated.resources.ask_title
import almanac.shared.generated.resources.ask_yes
import almanac.shared.generated.resources.back
import almanac.shared.generated.resources.continue_on
import almanac.shared.generated.resources.count_text
import almanac.shared.generated.resources.count_title
import almanac.shared.generated.resources.make_tab
import almanac.shared.generated.resources.minutes
import almanac.shared.generated.resources.not_now
import almanac.shared.generated.resources.skip
import almanac.shared.generated.resources.step_of
import almanac.shared.generated.resources.widget_text
import almanac.shared.generated.resources.widget_title
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.adil.almanac.data.Settings
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private enum class Step { Count, Interests, Widget, Alerts }

/** @param addWidget null where the home screen can't add one. That step is then left out. */
@Composable
fun Onboarding(
    settings: Settings,
    today: TodayState.Ready?,
    addWidget: (() -> Unit)?,
    onCount: (Int) -> Unit,
    onToggle: (String) -> Unit,
    onFinish: (alerts: Boolean) -> Unit,
) {
    val steps = remember(addWidget != null) { Step.entries.filter { it != Step.Widget || addWidget != null } }
    var step by rememberSaveable { mutableIntStateOf(0) }
    var ready by remember { mutableIntStateOf(step) }
    // One number places every step: 1.5 is halfway between the second and the third.
    val position = remember { Animatable(step.toFloat()) }
    val scope = rememberCoroutineScope()
    val next = { step = (step + 1).coerceAtMost(steps.lastIndex) }
    val back = { step = (step - 1).coerceAtLeast(0) }

    LaunchedEffect(step) {
        position.animateTo(step.toFloat(), almanacTween())
        // Built while nothing moves, so the next step only has to be shown.
        ready = maxOf(ready, step + 1)
    }

    Box(Modifier.fillMaxSize().background(AlmanacColors.Background)) {
        steps.forEachIndexed { i, kind ->
            if (i > maxOf(ready, step)) return@forEachIndexed
            key(kind) {
                val current = i == step
                Box(
                    Modifier
                        .fillMaxSize()
                        .zIndex(if (current) 1f else 0f)
                        .graphicsLayer {
                            alpha = (1f - abs(i - position.value)).coerceIn(0f, 1f)
                            translationX = (i - position.value) * 48.dp.toPx()
                        }
                        .pointerInput(Unit) {}
                        .then(if (current) Modifier else Modifier.clearAndSetSemantics {})
                        .statusBarsPadding()
                        .padding(top = 68.dp),
                ) {
                    when (kind) {
                        Step.Count -> CountStep(settings.count, onCount, next)
                        Step.Interests -> Picker(
                            settings.interests,
                            onToggle,
                            stringResource(if (settings.interests.isEmpty()) Res.string.skip else Res.string.make_tab),
                            next,
                        )
                        Step.Widget -> WidgetStep(today, addWidget ?: {}, next)
                        Step.Alerts -> AlertsStep(current, today, onFinish)
                    }
                }
            }
        }
        Box(Modifier.zIndex(2f).fillMaxWidth().statusBarsPadding().padding(start = 12.dp, end = 12.dp, top = 8.dp)) {
            val place = stringResource(Res.string.step_of, step + 1, steps.size)
            Canvas(
                Modifier
                    .align(Alignment.Center)
                    .size((11 * steps.size - 8).dp, 20.dp)
                    // TalkBack reads it, and again on every new step.
                    .semantics {
                        contentDescription = place
                        liveRegion = LiveRegionMode.Polite
                    },
            ) {
                val width = 3.dp.toPx()
                steps.indices.forEach { i ->
                    val height = (12f + 8f * (1f - abs(i - position.value)).coerceIn(0f, 1f)).dp.toPx()
                    drawRoundRect(
                        lerp(AlmanacColors.UnreadLine, AlmanacColors.Gold, (position.value - i + 1f).coerceIn(0f, 1f)),
                        Offset(i * 11.dp.toPx(), size.height - height),
                        Size(width, height),
                        CornerRadius(width / 2),
                    )
                }
            }
            Box(Modifier.height(48.dp)) {
                if (step > 0) GlyphButton(Glyph.Back, stringResource(Res.string.back), back)
            }
        }
    }

    BackSwipe(
        enabled = step > 0,
        onProgress = {
            scope.launch(start = CoroutineStart.UNDISPATCHED) { position.snapTo(step - SWIPE_PULL * it) }
        },
        onCancel = { scope.launch { position.animateTo(step.toFloat(), almanacTween()) } },
        onBack = back,
    )
}

/** A picture on top, words in the middle, buttons at the bottom. The picture gives way on small phones. */
@Composable
private fun StepPage(
    title: String,
    text: String,
    buttons: @Composable ColumnScope.() -> Unit,
    picture: @Composable () -> Unit,
) = Column(Modifier.fillMaxSize().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 16.dp)) {
    Box(Modifier.weight(1f).fillMaxWidth()) { picture() }
    BasicText(title, Modifier.padding(top = 20.dp).semantics { heading() }, style = type.title)
    BasicText(text, Modifier.padding(top = 12.dp, bottom = 28.dp), style = type.text, color = { AlmanacColors.Soft })
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), content = buttons)
}

@Composable
private fun CountStep(saved: Int, onCount: (Int) -> Unit, onNext: () -> Unit) {
    var count by remember(saved) { mutableIntStateOf(saved) }
    StepPage(
        stringResource(Res.string.count_title),
        stringResource(Res.string.count_text),
        buttons = {
            GoldButton(stringResource(Res.string.continue_on), onNext)
            Spacer(Modifier.height(48.dp))
        },
    ) {
        BoxWithConstraints {
            val number = ((maxHeight - 210.dp) / 1.2f).coerceIn(56.dp, 168.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RollingNumber(count, number, Modifier.padding(top = if (number == 168.dp) 40.dp else 0.dp))
                BasicText(
                    stringResource(Res.string.minutes, (count / 3f).roundToInt().coerceAtLeast(2)),
                    Modifier.padding(top = 12.dp),
                    style = type.text,
                    color = { AlmanacColors.Soft },
                )
                StoriesSlider(count, { count = it }, onCount, Modifier.padding(top = 32.dp))
                Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, Arrangement.SpaceBetween) {
                    BasicText("5", style = type.label, color = { AlmanacColors.Small })
                    BasicText("50", style = type.label, color = { AlmanacColors.Small })
                }
            }
        }
    }
}

@Composable
private fun WidgetStep(today: TodayState.Ready?, onAdd: () -> Unit, onNext: () -> Unit) {
    var added by rememberSaveable { mutableStateOf(false) }
    val settle = remember { Animatable(if (added) 1f else 0f) }
    val scope = rememberCoroutineScope()
    StepPage(
        stringResource(Res.string.widget_title),
        stringResource(Res.string.widget_text),
        buttons = {
            GoldButton(stringResource(Res.string.add_widget), onClick = {
                if (!added) {
                    added = true
                    scope.launch {
                        launch { settle.animateTo(1f, almanacTween(560)) }
                        onAdd()
                        // Time to see it settle. Not needed when the phone's animations are off.
                        if (coroutineContext[MotionDurationScale]?.scaleFactor != 0f) delay(900)
                        onNext()
                    }
                }
            })
            QuietButton(stringResource(Res.string.not_now), onNext)
        },
    ) {
        HomeScreen {
            Box(Modifier.padding(start = 24.dp, end = 24.dp, top = 40.dp)) {
                Box(Modifier.matchParentSize().clip(RoundedCornerShape(24.dp)).background(AlmanacColors.HomeSlot))
                Column(
                    Modifier
                        .graphicsLayer {
                            translationY = -14.dp.toPx() * (1f - settle.value)
                            scaleX = 1.05f - 0.05f * settle.value
                            scaleY = scaleX
                        }
                        .fillMaxWidth()
                        .heightIn(min = 180.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(AlmanacColors.Background)
                        .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 10.dp),
                ) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), Arrangement.SpaceBetween) {
                        BasicText(today?.date.orEmpty(), style = type.headline)
                        Box {
                            GlyphIcon(Glyph.SideBars, 22.dp, AlmanacColors.Text)
                            GlyphIcon(Glyph.MiddleBar, 22.dp, AlmanacColors.Gold)
                        }
                    }
                    // The real top three. Never made-up stories.
                    today?.stories?.take(3)?.forEachIndexed { i, story ->
                        Row(Modifier.padding(vertical = 6.dp)) {
                            BasicText(
                                story.rank.toString(),
                                Modifier.width(22.dp),
                                style = type.small,
                                color = { if (i == 0) AlmanacColors.Gold else AlmanacColors.Small },
                            )
                            BasicText(
                                story.title, style = type.widget, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertsStep(current: Boolean, today: TodayState.Ready?, onFinish: (Boolean) -> Unit) {
    val drop = remember { Animatable(0f) }
    LaunchedEffect(current) { if (current) drop.animateTo(1f, almanacTween(640, delay = 200)) }
    val permission = rememberAlertPermission { allowed, _ -> onFinish(allowed) }
    StepPage(
        stringResource(Res.string.ask_title),
        stringResource(Res.string.ask_text),
        buttons = {
            GoldButton(stringResource(Res.string.ask_yes), permission::ask)
            QuietButton(stringResource(Res.string.ask_no), { onFinish(false) })
        },
    ) {
        HomeScreen {
            val story = today?.stories?.firstOrNull() ?: return@HomeScreen
            Row(
                Modifier
                    .padding(start = 16.dp, end = 16.dp, top = 56.dp)
                    .graphicsLayer {
                        translationY = -60.dp.toPx() * (1f - drop.value)
                        alpha = ramp(drop.value, 0f, 0.8f)
                    }
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(AlmanacColors.Field)
                    .padding(16.dp),
                Arrangement.spacedBy(14.dp),
            ) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(AlmanacColors.Gold), Alignment.Center) {
                    GlyphIcon(Glyph.Bars, 22.dp, AlmanacColors.Background)
                }
                Column {
                    BasicText(stringResource(Res.string.alert_now), style = type.small, color = { AlmanacColors.Soft })
                    BasicText(
                        story.title, Modifier.padding(top = 3.dp),
                        style = type.alert, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    BasicText(
                        story.summary, Modifier.padding(top = 2.dp),
                        style = type.note, color = { AlmanacColors.Summary }, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** A small picture of a phone's home screen. */
@Composable
private fun HomeScreen(content: @Composable () -> Unit) = Box(
    Modifier
        .fillMaxWidth()
        .heightIn(max = 392.dp)
        .fillMaxSize()
        .clip(RoundedCornerShape(32.dp))
        .background(AlmanacColors.Home)
        .clearAndSetSemantics {},
) {
    Row(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 36.dp, end = 36.dp, bottom = 28.dp),
        Arrangement.SpaceBetween,
    ) { repeat(4) { Box(Modifier.size(46.dp).clip(CircleShape).background(AlmanacColors.HomeIcon)) } }
    content()
}
