package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.topic_all
import almanac.shared.generated.resources.topic_benchmarks
import almanac.shared.generated.resources.topic_for_you
import almanac.shared.generated.resources.topic_models
import almanac.shared.generated.resources.topic_research
import almanac.shared.generated.resources.topic_tools
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** [key] is the backend's name for the topic. All and For you have none. */
enum class Topic(val key: String?, val label: StringResource) {
    All(null, Res.string.topic_all),
    ForYou(null, Res.string.topic_for_you),
    Models("models", Res.string.topic_models),
    Tools("tools", Res.string.topic_tools),
    Research("research", Res.string.topic_research),
    Benchmarks("benchmarks", Res.string.topic_benchmarks);

    fun has(story: StoryItem) = when (this) {
        All -> true
        ForYou -> story.forYou
        else -> story.topic == key
    }
}

/** The highlight is one shape that slides behind the names. It can also be picked up and dragged. */
@Composable
fun TopicBar(topics: List<Topic>, selected: Topic, onSelect: (Topic) -> Unit, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val haptics = LocalHapticFeedback.current
    val places = remember { mutableStateMapOf<Topic, Rect>() }
    val left = remember { Animatable(0f) }
    val width = remember { Animatable(0f) }
    /** The topic under the highlight while it is being dragged. */
    var over by remember { mutableStateOf<Topic?>(null) }
    val dragging = over != null
    val lift = animateFloatAsState(if (dragging) 1f else 0f, almanacTween(200))
    val place = places[selected]
    val select by rememberUpdatedState(onSelect)
    val all by rememberUpdatedState(topics)

    LaunchedEffect(place, dragging) {
        if (place == null || dragging) return@LaunchedEffect
        if (width.value == 0f) {
            left.snapTo(place.left)
            width.snapTo(place.width)
        } else {
            launch { left.animateTo(place.left, almanacTween()) }
            launch { width.animateTo(place.width, almanacTween()) }
        }
    }

    // Bring a half hidden topic fully into view.
    LaunchedEffect(selected, place != null) {
        if (place != null) {
            val middle = place.center.x - scroll.viewportSize / 2f
            scroll.animateScrollTo(middle.toInt().coerceIn(0, scroll.maxValue), almanacTween())
        }
    }

    fun drag(by: Float) {
        val first = places[all.first()] ?: return
        val last = places[all.last()] ?: return
        val center = (left.value + width.value / 2 + by).coerceIn(first.center.x, last.center.x)
        // The width blends between the two names the highlight is passing.
        val a = all.last { it == all.first() || (places[it]?.center?.x ?: 0f) <= center }
        val b = all.getOrElse(all.indexOf(a) + 1) { a }
        val from = places[a] ?: return
        val to = places[b] ?: return
        val part = if (a == b) 0f else (center - from.center.x) / (to.center.x - from.center.x)
        val newWidth = from.width + (to.width - from.width) * part
        val nearest = if (part < 0.5f) a else b
        if (nearest != over) {
            if (over != null) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            over = nearest
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) { width.snapTo(newWidth) }
        scope.launch(start = CoroutineStart.UNDISPATCHED) { left.snapTo(center - newWidth / 2) }
        // Follow the highlight when it reaches the edge of the screen.
        val right = center + newWidth / 2 - scroll.value - scroll.viewportSize
        val before = center - newWidth / 2 - scroll.value
        if (right > 0) scroll.dispatchRawDelta(right) else if (before < 0) scroll.dispatchRawDelta(before)
    }

    fun drop() {
        val landed = over ?: return
        over = null
        select(landed)
    }

    Box(modifier.fillMaxWidth().background(AlmanacColors.Background).horizontalScroll(scroll)) {
        Box(Modifier.padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 10.dp)) {
            // Read only while drawing, so sliding never recomposes anything.
            Box(
                Modifier.matchParentSize().drawBehind {
                    val inset = (6 - 2 * lift.value).dp.toPx()
                    val height = size.height - inset * 2
                    drawRoundRect(
                        lerp(AlmanacColors.SelectedTopic, AlmanacColors.HeldTopic, lift.value),
                        Offset(left.value, inset),
                        Size(width.value, height),
                        CornerRadius(height / 2),
                    )
                },
            )
            Row(Modifier.selectableGroup()) {
                topics.forEach { topic ->
                    val isSelected = topic == selected
                    val color = animateColorAsState(
                        if (topic == (over ?: selected)) AlmanacColors.Text else AlmanacColors.Small, almanacTween(),
                    )
                    Box(
                        Modifier
                            .onPlaced { places[topic] = it.boundsInParent() }
                            .then(
                                // Only the highlighted name can be picked up. Dragging elsewhere scrolls the row.
                                if (!isSelected) Modifier
                                else Modifier.ownsEdgeSwipes().pointerInput(topic) {
                                    detectSlide(
                                        onStart = { over = topic },
                                        onMove = { drag(it.positionChangeIgnoreConsumed().x) },
                                        onEnd = ::drop,
                                    )
                                },
                            )
                            .selectable(isSelected, interactionSource = null, indication = null, role = Role.Tab) {
                                onSelect(topic)
                            }
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 15.dp),
                        Alignment.Center,
                    ) {
                        BasicText(
                            stringResource(topic.label), style = type.topic, color = { color.value }, maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
