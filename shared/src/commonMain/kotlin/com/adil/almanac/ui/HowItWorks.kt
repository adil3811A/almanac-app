package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.back
import almanac.shared.generated.resources.how_choose
import almanac.shared.generated.resources.how_choose_text
import almanac.shared.generated.resources.how_code
import almanac.shared.generated.resources.how_collect
import almanac.shared.generated.resources.how_collect_text
import almanac.shared.generated.resources.how_head
import almanac.shared.generated.resources.how_mistakes
import almanac.shared.generated.resources.how_mistakes_summaries
import almanac.shared.generated.resources.how_phone
import almanac.shared.generated.resources.how_phone_text
import almanac.shared.generated.resources.how_words
import almanac.shared.generated.resources.how_words_summaries
import almanac.shared.generated.resources.how_words_text
import almanac.shared.generated.resources.maker_link
import almanac.shared.generated.resources.maker_text
import almanac.shared.generated.resources.tech_summaries
import almanac.shared.generated.resources.tech_text
import almanac.shared.generated.resources.tech_title
import almanac.shared.generated.resources.tech_voice
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The app's own code. The backend isn't on GitHub yet. */
private const val CODE = "https://github.com/adil3811A/almanac-app"
private const val MAKER = "https://github.com/adil3811A"

/** One step on the way from many stories to a few, drawn as lines from [low] to [high] tall. */
private class Level(
    val name: StringResource,
    val text: StringResource,
    val color: Color,
    count: Int,
    low: Float,
    high: Float,
) {
    val heights = FloatArray(count) { low + (high - low) * abs(sin(it * 1.7f + count)) }
}

private val Levels = listOf(
    Level(Res.string.how_collect, Res.string.how_collect_text, AlmanacColors.EmptyBar, 44, 10f, 56f),
    Level(Res.string.how_choose, Res.string.how_choose_text, AlmanacColors.Soft, 16, 22f, 60f),
    Level(Res.string.how_words, Res.string.how_words_text, AlmanacColors.Text, 8, 40f, 64f),
    Level(Res.string.how_phone, Res.string.how_phone_text, AlmanacColors.Gold, 4, 56f, 68f),
)

/**
 * Where the news comes from, what AI does and what stays on the phone. Say only what the backend and this
 * version of the app really do.
 *
 * @param summaries whether this version can write summaries.
 * @param voice whether this version offers the natural voice.
 */
@Composable
fun HowItWorks(summaries: Boolean, voice: Boolean, onBack: () -> Unit) {
    val scroll = rememberScrollState()
    val middle = type.summary.copy(textAlign = TextAlign.Center)
    Column(
        Modifier
            .safeDrawingPadding()
            .verticalScroll(scroll)
            .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 32.dp),
    ) {
        GlyphButton(Glyph.Back, stringResource(Res.string.back), onBack, Modifier.offset(x = (-12).dp))
        BasicText(
            stringResource(Res.string.how_head),
            Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 20.dp).semantics { heading() },
            style = type.date.copy(textAlign = TextAlign.Center),
        )
        Levels.forEachIndexed { i, level ->
            val text = if (summaries && level.text == Res.string.how_words_text) Res.string.how_words_summaries else level.text
            LevelPart(i, level, text, Levels.getOrNull(i - 1), scroll, middle)
        }
        BasicText(
            stringResource(if (summaries) Res.string.how_mistakes_summaries else Res.string.how_mistakes),
            Modifier
                .padding(top = 6.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(AlmanacColors.Gold)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            style = middle,
            color = { AlmanacColors.Background },
        )
        BasicText(
            stringResource(Res.string.tech_title),
            Modifier.fillMaxWidth().padding(top = 32.dp).semantics { heading() },
            style = type.headline.copy(textAlign = TextAlign.Center),
        )
        BasicText(
            listOfNotNull(
                stringResource(Res.string.tech_text),
                if (summaries) stringResource(Res.string.tech_summaries) else null,
                if (voice) stringResource(Res.string.tech_voice) else null,
            ).joinToString(" "),
            Modifier.fillMaxWidth().padding(top = 8.dp),
            style = type.note.copy(textAlign = TextAlign.Center),
            color = { AlmanacColors.Small },
        )
        BasicText(
            stringResource(Res.string.maker_text),
            Modifier.fillMaxWidth().padding(top = 32.dp, bottom = 18.dp),
            style = middle,
            color = { AlmanacColors.Summary },
        )
        Link(stringResource(Res.string.how_code), CODE)
        Link(stringResource(Res.string.maker_link), MAKER)
    }
}

/**
 * Its lines start as those of the level [before] it. A few of them glide together and the rest shrink
 * away. It waits until it is on the screen, and then only draws: nothing is measured on the way.
 */
@Composable
private fun LevelPart(
    place: Int, level: Level, text: StringResource, before: Level?, scroll: ScrollState, middle: TextStyle,
) {
    var seen by rememberSaveable { mutableStateOf(false) }
    val arrival = remember { Animatable(if (seen) 1f else 0f) }
    var top by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    LaunchedEffect(Unit) {
        if (seen) return@LaunchedEffect
        snapshotFlow { scroll.viewportSize > 0 && top < scroll.value + scroll.viewportSize * 0.9f }.first { it }
        // One after another on opening. While scrolling, at once.
        arrival.animateTo(1f, almanacTween(900, delay = if (scroll.value == 0) 100 + place * 160 else 0))
        seen = true
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 26.dp).onPlaced { top = it.positionInParent().y }) {
        Canvas(Modifier.fillMaxWidth().height(72.dp)) {
            val p = arrival.value
            val width = 3.dp.toPx()
            fun x(i: Int, count: Int): Float {
                // Closer together where the screen is narrow.
                val step = minOf(8.dp.toPx(), (size.width - width) / (count - 1))
                return size.width / 2 + (i - (count - 1) / 2f) * step
            }
            fun line(x: Float, height: Float, color: Color) {
                if (height > 0f) drawRoundRect(
                    color, Offset(x - width / 2, (size.height - height) / 2), Size(width, height), CornerRadius(width / 2),
                )
            }
            val count = level.heights.size
            val old = before?.heights
            val oldColor = before?.color ?: level.color
            if (old != null && p < 1f) {
                val left = (1f - ramp(p, 0f, 0.6f)) * ramp(p, 0f, 0.1f)
                for (i in old.indices) line(x(i, old.size), old[i].dp.toPx() * left, oldColor)
            }
            for (i in 0 until count) {
                val to = level.heights[i].dp.toPx()
                if (old == null) {
                    // The first level grows from its middle outwards.
                    val start = 0.5f * abs(i - (count - 1) / 2f) / (count / 2f)
                    line(x(i, count), to * ramp(p, start, start + 0.5f), level.color)
                } else {
                    val origin = ((i + 0.5f) * old.size / count).toInt().coerceAtMost(old.lastIndex)
                    val from = old[origin].dp.toPx() * ramp(p, 0f, 0.1f)
                    val start = x(origin, old.size)
                    line(start + (x(i, count) - start) * p, from + (to - from) * p, lerp(oldColor, level.color, p))
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().graphicsLayer {
                val p = ramp(arrival.value, 0.1f, 0.7f)
                alpha = p
                translationY = (1f - p) * 16.dp.toPx()
            },
        ) {
            BasicText(
                stringResource(level.name),
                Modifier.fillMaxWidth().padding(top = 12.dp).semantics { heading() },
                style = type.headline.copy(fontSize = 25.sp, lineHeight = 30.sp, textAlign = TextAlign.Center),
            )
            BasicText(
                stringResource(text),
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 4.dp),
                style = middle,
                color = { AlmanacColors.Summary },
            )
        }
    }
}

@Composable
private fun Link(label: String, url: String) {
    val browser = LocalUriHandler.current
    Row(
        Modifier
            .fillMaxWidth()
            .drawBehind { drawRect(AlmanacColors.SelectedTopic, size = Size(size.width, 1.dp.toPx())) }
            // A phone without a browser must not crash the app.
            .clickable(role = Role.Button) { runCatching { browser.openUri(url) } }
            .heightIn(min = 56.dp)
            .padding(vertical = 12.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        BasicText(label, Modifier.weight(1f), style = type.choice, color = { AlmanacColors.Gold })
        GlyphIcon(Glyph.Out, 18.dp, AlmanacColors.Gold)
    }
}
