package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.summarise
import almanac.shared.generated.resources.summary_again
import almanac.shared.generated.resources.summary_blocked
import almanac.shared.generated.resources.summary_note
import almanac.shared.generated.resources.summary_offline
import almanac.shared.generated.resources.summary_original
import almanac.shared.generated.resources.summary_reading
import almanac.shared.generated.resources.summary_report
import almanac.shared.generated.resources.summary_stopped
import almanac.shared.generated.resources.summary_unsure
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.adil.almanac.model.Article
import com.adil.almanac.model.Summaries
import com.adil.almanac.model.Summary
import com.adil.almanac.model.Trouble
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** What one full story knows about its summary. */
@Stable
class SummaryState(
    private val article: Article,
    private val summaries: Summaries,
    private val summary: State<Summary>,
    private val wanted: MutableState<Boolean>,
) {
    val now get() = summary.value
    /** Written just now, so its words fade in. */
    var fresh = false
        private set

    val canReport get() = summaries.canReport
    val reading get() = now == Summary.Reading
    val written get() = (now as? Summary.Written)?.text
    val showing get() = wanted.value && written != null

    fun tap() = when (now) {
        Summary.None, is Summary.Failed -> {
            wanted.value = true
            fresh = true
            summaries.summarise(article)
        }
        is Summary.Written -> wanted.value = !wanted.value
        Summary.Reading, Summary.Blocked -> Unit
    }

    fun report() = summaries.report(article.id)
}

/** Null without a model: the story then shows the publisher's text only. */
@Composable
fun rememberSummary(story: StoryItem, summaries: Summaries?): SummaryState? {
    if (summaries == null || !story.url.startsWith("http")) return null
    val models by summaries.state.collectAsStateWithLifecycle()
    if (models.inUse == null) return null
    val summary = remember(summaries, story.id) { summaries.of(story.id) }.collectAsStateWithLifecycle()
    val wanted = rememberSaveable(story.id) { mutableStateOf(false) }
    return remember(summaries, story.id, summary, wanted) { SummaryState(Article(story.id, story.title, story.source, story.url), summaries, summary, wanted) }
}

/** Source and age, with the one button that asks for the summary and then switches between the two texts. */
@Composable
fun SummaryRow(meta: String, summary: SummaryState) = Row(
    Modifier.fillMaxWidth().padding(top = 14.dp).heightIn(min = 48.dp),
    Arrangement.spacedBy(16.dp),
    Alignment.CenterVertically,
) {
    BasicText(meta, Modifier.weight(1f), style = type.label, color = { AlmanacColors.Small })
    if (summary.now != Summary.Blocked) SummaryButton(summary)
}

@Composable
private fun SummaryButton(summary: SummaryState) {
    val word = when {
        summary.reading -> Res.string.summary_reading
        summary.showing -> Res.string.summary_original
        summary.written != null -> Res.string.summary_again
        else -> Res.string.summarise
    }
    val gold = !summary.reading && !summary.showing
    val back = animateColorAsState(if (gold) AlmanacColors.Gold else AlmanacColors.Card, almanacTween())
    val ink = animateColorAsState(if (gold) AlmanacColors.Background else AlmanacColors.Gold, almanacTween())
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 124.dp)
            .clip(CircleShape)
            .drawBehind { drawRect(back.value) }
            .clickable(enabled = !summary.reading, role = Role.Button, onClick = summary::tap)
            .padding(horizontal = 18.dp),
        Alignment.Center,
    ) {
        // All words lie on top of each other, so the button keeps its width while they trade places.
        Word(Res.string.summarise, word, ink)
        Word(Res.string.summary_again, word, ink)
        Word(Res.string.summary_original, word, ink)
        Word(Res.string.summary_reading, word, ink, dots = true)
    }
}

@Composable
private fun Word(word: StringResource, current: StringResource, ink: State<Color>, dots: Boolean = false) {
    val shown = word == current
    val at = animateFloatAsState(if (shown) 1f else 0f, almanacTween())
    Row(
        Modifier
            .graphicsLayer { alpha = ramp(at.value, 0.4f, 1f) }
            .then(if (shown) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier.clearAndSetSemantics {}),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        if (dots) if (shown) ReadingDots() else Spacer(Modifier.size(24.dp, 6.dp))
        BasicText(stringResource(word), style = type.listen.copy(fontWeight = FontWeight.SemiBold), color = { ink.value })
    }
}

/** Three dots that glow one after another. */
@Composable
private fun ReadingDots() {
    val turn = rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing)))
    Canvas(Modifier.size(24.dp, 6.dp)) {
        for (i in 0..2) {
            val wave = sin(PI.toFloat() * (turn.value - i * 0.22f))
            drawCircle(
                AlmanacColors.Gold, 3.dp.toPx(), Offset((3 + i * 9).dp.toPx(), size.height / 2),
                alpha = 0.25f + 0.75f * wave * wave,
            )
        }
    }
}

/**
 * The publisher's own words, with the whole article, and the summary in the same place. They crossfade, and
 * what is below glides along. Neither text is measured again on the way.
 */
@Composable
fun SummaryText(summary: SummaryState, original: @Composable () -> Unit) {
    val shown = animateFloatAsState(if (summary.showing) 1f else 0f, almanacTween())
    val dim = animateFloatAsState(if (summary.reading) 0.45f else 1f, almanacTween())
    val text = summary.written
    var height by remember { mutableIntStateOf(0) }
    val grown = remember { Animatable(0f) }
    LaunchedEffect(height) {
        // A new line opens softly. The first height is taken at once.
        if (grown.value == 0f) grown.snapTo(height.toFloat()) else grown.animateTo(height.toFloat(), almanacTween())
    }
    val hidden = Modifier.clearAndSetSemantics {}
    Layout(
        content = {
            Box(
                Modifier
                    .graphicsLayer {
                        alpha = dim.value * (1f - ramp(shown.value, 0f, 0.6f))
                        // An article can be many screens long. Fading each line on its own needs no layer that big.
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }
                    .then(if (summary.showing) hidden else Modifier),
            ) { original() }
            Box(
                Modifier
                    .onSizeChanged { height = it.height }
                    .graphicsLayer { alpha = ramp(shown.value, 0.4f, 1f) }
                    .then(if (summary.showing) Modifier else hidden),
            ) {
                if (text != null) Column {
                    Written(text, summary.fresh)
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        Arrangement.spacedBy(12.dp),
                        Alignment.CenterVertically,
                    ) {
                        BasicText(
                            stringResource(Res.string.summary_note), Modifier.weight(1f),
                            style = type.label, color = { AlmanacColors.Small },
                        )
                        if (summary.canReport) Box(
                            Modifier
                                .heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = summary.showing, role = Role.Button, onClick = summary::report)
                                .padding(horizontal = 8.dp),
                            Alignment.Center,
                        ) { BasicText(stringResource(Res.string.summary_report), style = type.topic, color = { AlmanacColors.Gold }) }
                    }
                }
            }
        },
    ) { parts, constraints ->
        val (first, second) = parts.map { it.measure(constraints.copy(minHeight = 0)) }
        val at = shown.value
        val tall = first.height + ((if (grown.value == 0f) second.height.toFloat() else grown.value) - first.height) * at
        layout(constraints.maxWidth, tall.roundToInt()) {
            // The one on top gets the taps.
            if (at < 0.5f) {
                second.place(0, 0)
                first.place(0, 0)
            } else {
                first.place(0, 0)
                second.place(0, 0)
            }
        }
    }
    val problem = when (val now = summary.now) {
        Summary.Blocked -> Res.string.summary_blocked
        is Summary.Failed -> when (now.trouble) {
            Trouble.Offline -> Res.string.summary_offline
            Trouble.NotSure -> Res.string.summary_unsure
            Trouble.ModelStopped -> Res.string.summary_stopped
        }
        else -> null
    }
    if (problem != null) BasicText(
        stringResource(problem),
        Modifier.padding(top = 14.dp).semantics { liveRegion = LiveRegionMode.Polite },
        style = type.label,
        color = { AlmanacColors.Small },
    )
}

/** Words fade in from left to right as they are written. This only draws, so nothing jumps. */
@Composable
private fun Written(text: String, fresh: Boolean) {
    // A summary that was there before is simply shown.
    val seen = remember { Animatable(if (fresh) 0f else text.length.toFloat()) }
    LaunchedEffect(text.length) {
        val left = (text.length - seen.value).coerceAtLeast(0f)
        seen.animateTo(text.length.toFloat(), tween((left * 18).toInt().coerceIn(120, 4000), easing = LinearEasing))
    }
    var lines by remember { mutableStateOf<TextLayoutResult?>(null) }
    BasicText(
        text,
        Modifier
            .padding(top = 28.dp)
            // Its own layer, but only while something is still hidden.
            .graphicsLayer {
                compositingStrategy = if (seen.value < text.length) CompositingStrategy.Offscreen else CompositingStrategy.Auto
            }
            .drawWithContent {
                drawContent()
                val layout = lines ?: return@drawWithContent
                val length = layout.layoutInput.text.length
                if (seen.value >= length) return@drawWithContent
                val at = seen.value.toInt().coerceIn(0, length - 1)
                val line = layout.getLineForOffset(at)
                val here = layout.getHorizontalPosition(at, true)
                val next = if (at + 1 < layout.getLineEnd(line)) layout.getHorizontalPosition(at + 1, true) else here
                val x = here + (next - here) * (seen.value - at)
                val soft = 48.dp.toPx()
                val top = layout.getLineTop(line)
                val bottom = layout.getLineBottom(line)
                drawRect(
                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), x - soft, x),
                    Offset(0f, top), Size(size.width, bottom - top), blendMode = BlendMode.DstOut,
                )
                if (bottom < size.height) drawRect(
                    Color.Black, Offset(0f, bottom), Size(size.width, size.height - bottom), blendMode = BlendMode.DstOut,
                )
            },
        style = type.opening,
        onTextLayout = { lines = it },
    )
}
