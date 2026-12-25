package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.topic_all
import almanac.shared.generated.resources.topic_benchmarks
import almanac.shared.generated.resources.topic_models
import almanac.shared.generated.resources.topic_research
import almanac.shared.generated.resources.topic_tools
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** [key] is the backend's name for the topic. All has none. */
enum class Topic(val key: String?, val label: StringResource) {
    All(null, Res.string.topic_all),
    Models("models", Res.string.topic_models),
    Tools("tools", Res.string.topic_tools),
    Research("research", Res.string.topic_research),
    Benchmarks("benchmarks", Res.string.topic_benchmarks);

    fun has(story: StoryItem) = key == null || story.topic == key
}

/** The highlight is one shape that slides behind the names. */
@Composable
fun TopicBar(selected: Topic, onSelect: (Topic) -> Unit, modifier: Modifier = Modifier) {
    val scroll = rememberScrollState()
    val places = remember { mutableStateMapOf<Topic, Rect>() }
    val place = places[selected]

    // Bring a half hidden topic fully into view.
    LaunchedEffect(selected, place != null) {
        if (place != null) {
            val middle = place.center.x - scroll.viewportSize / 2f
            scroll.animateScrollTo(middle.toInt().coerceIn(0, scroll.maxValue), almanacTween())
        }
    }

    Box(modifier.fillMaxWidth().background(AlmanacColors.Background).horizontalScroll(scroll)) {
        Box(Modifier.padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 10.dp)) {
            if (place != null) Highlight(place, Modifier.matchParentSize())
            Row(Modifier.selectableGroup()) {
                Topic.entries.forEach { topic ->
                    val isSelected = topic == selected
                    val color = animateColorAsState(
                        if (isSelected) AlmanacColors.Text else AlmanacColors.Small, almanacTween(),
                    )
                    Box(
                        Modifier
                            .onPlaced { places[topic] = it.boundsInParent() }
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

@Composable
private fun Highlight(place: Rect, modifier: Modifier) {
    // Read only while drawing, so sliding never recomposes anything.
    val left = animateFloatAsState(place.left, almanacTween())
    val width = animateFloatAsState(place.width, almanacTween())
    Box(
        modifier.drawBehind {
            val inset = 6.dp.toPx()
            val height = size.height - inset * 2
            drawRoundRect(
                AlmanacColors.SelectedTopic,
                Offset(left.value, inset),
                Size(width.value, height),
                CornerRadius(height / 2),
            )
        },
    )
}
