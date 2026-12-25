package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.body_missing
import almanac.shared.generated.resources.close_story
import almanac.shared.generated.resources.read_original
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.stringResource

private val TopLeft = TransformOrigin(0f, 0f)

/** @param body null while it is being fetched, empty if it can't be. */
@Composable
fun StoryOverlay(stage: StoryStage, body: (Long) -> List<String>?) {
    val story = stage.story ?: return
    key(story.id) { Story(stage, story, body(story.id)) }
    BackSwipe(stage.isOpen, onProgress = stage::pull, onCancel = stage::letGo, onBack = stage::close)
}

@Composable
private fun Story(stage: StoryStage, story: StoryItem, body: List<String>?) {
    val progress = stage.progress
    val scroll = rememberScrollState()
    // Where the headline rests inside the card, and inside the full story.
    var small by remember { mutableStateOf(Offset.Zero) }
    var large by remember { mutableStateOf(Offset.Zero) }
    val growth = type.story.fontSize.value / type.headline.fontSize.value
    val insets = WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues()
    val top = insets.calculateTopPadding() + 8.dp

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = progress.value
                if (!stage.hasCard) alpha = p
                clip = p < 1f
                shape = if (p < 1f) FrameShape(stage.frame(size), 22.dp.toPx() * (1f - p)) else RectangleShape
            }
            .drawBehind { drawRect(lerp(AlmanacColors.Card, AlmanacColors.Background, progress.value)) }
            // While it closes, touches already belong to the list.
            .then(if (stage.isOpen) Modifier.pointerInput(Unit) {} else Modifier.clearAndSetSemantics {}),
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            var column by remember { mutableStateOf<LayoutCoordinates?>(null) }
            Column(
                Modifier
                    .onPlaced { column = it }
                    .padding(start = 24.dp, end = 24.dp, top = top + 76.dp)
                    .padding(bottom = 40.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
            ) {
                BasicText(
                    story.title,
                    Modifier
                        .onPlaced { title -> column?.let { large = it.localPositionOf(title, Offset.Zero) } }
                        .graphicsLayer {
                            val p = progress.value
                            if (stage.hasCard) {
                                // Starts exactly over the card's headline and grows to its own place.
                                val rest = large - Offset(0f, scroll.value.toFloat())
                                val start = stage.card.topLeft + small
                                translationX = (start.x - rest.x) * (1f - p)
                                translationY = (start.y - rest.y) * (1f - p)
                                val scale = 1f / growth + (1f - 1f / growth) * p
                                scaleX = scale
                                scaleY = scale
                                transformOrigin = TopLeft
                                alpha = ramp(p, 0f, 0.4f)
                            }
                        }
                        .semantics { heading() },
                    style = type.story,
                )
                Column(Modifier.arrives(stage)) {
                    BasicText(
                        story.meta, Modifier.padding(top = 16.dp), style = type.label, color = { AlmanacColors.Small },
                    )
                    BasicText(story.summary, Modifier.padding(top = 28.dp), style = type.opening)
                    Body(stage, body)
                    if (story.url.startsWith("http")) Original(story.url)
                }
            }
        }

        Box(
            Modifier
                .arrives(stage)
                .fillMaxWidth()
                .background(AlmanacColors.Background)
                .padding(start = 12.dp, end = 12.dp, top = top, bottom = 8.dp),
        ) {
            // "Listen" joins it on the right in task 9.
            GlyphButton(
                Glyph.Down, stringResource(Res.string.close_story), stage::close,
                size = 20.dp, fill = AlmanacColors.Card,
            )
        }

        if (stage.hasCard) CardFace(stage, story, onTitle = { small = it }) { p ->
            // Moves with the large headline, so there is always one of them to read.
            val by = large - Offset(0f, scroll.value.toFloat()) - small
            translationX = by.x * p
            translationY = by.y * p
            scaleX = 1f + (growth - 1f) * p
            scaleY = scaleX
            transformOrigin = TopLeft
            alpha = 1f - ramp(p, 0.25f, 0.6f)
        }
    }
}

/** A copy of the card, for the first moments of opening and the last of closing. */
@Composable
private fun CardFace(
    stage: StoryStage,
    story: StoryItem,
    onTitle: (Offset) -> Unit,
    moveTitle: GraphicsLayerScope.(Float) -> Unit,
) {
    var face by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val fade = Modifier.graphicsLayer { alpha = 1f - ramp(stage.progress.value, 0f, 0.3f) }
    Column(
        Modifier
            .clearAndSetSemantics {}
            .graphicsLayer {
                translationX = stage.card.left * (1f - stage.progress.value)
                translationY = stage.card.top * (1f - stage.progress.value)
            }
            .width(with(LocalDensity.current) { stage.card.width.toDp() })
            .onPlaced { face = it },
    ) {
        StoryHead(
            story,
            rank = { AlmanacColors.Gold },
            title = { AlmanacColors.Text },
            others = fade,
            titleModifier = Modifier
                .onPlaced { title -> face?.let { onTitle(it.localPositionOf(title, Offset.Zero)) } }
                .graphicsLayer { moveTitle(stage.progress.value) },
        )
        StorySummary(story, fade)
    }
}

@Composable
private fun Body(stage: StoryStage, body: List<String>?) {
    // Text that arrives during the movement waits for its end, then fades in.
    var shown by remember { mutableStateOf(body) }
    val fade = remember { Animatable(if (body != null) 1f else 0f) }
    LaunchedEffect(body) {
        if (body == null || body == shown) return@LaunchedEffect
        snapshotFlow { stage.progress.value }.first { it == 1f }
        shown = body
        fade.animateTo(1f, almanacTween())
    }
    Column(Modifier.graphicsLayer { alpha = fade.value }) {
        val text = shown
        when {
            text == null -> Unit
            text.isEmpty() -> BasicText(
                stringResource(Res.string.body_missing),
                Modifier.padding(top = 20.dp),
                style = type.summary,
                color = { AlmanacColors.Small },
            )
            else -> text.forEach {
                BasicText(it, Modifier.padding(top = 20.dp), style = type.body, color = { AlmanacColors.Body })
            }
        }
    }
}

@Composable
private fun Original(url: String) {
    val browser = LocalUriHandler.current
    Row(
        Modifier
            .padding(top = 36.dp)
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(AlmanacColors.Card)
            // A phone without a browser must not crash the app.
            .clickable(role = Role.Button) { runCatching { browser.openUri(url) } }
            .padding(horizontal = 20.dp, vertical = 12.dp),
        Arrangement.SpaceBetween,
        Alignment.CenterVertically,
    ) {
        BasicText(stringResource(Res.string.read_original), style = type.choice, color = { AlmanacColors.Gold })
        GlyphIcon(Glyph.Out, 18.dp, AlmanacColors.Gold)
    }
}

/** Fades in once the card is on its way, moving with it and rising 24. */
private fun Modifier.arrives(stage: StoryStage) = graphicsLayer {
    val p = stage.progress.value
    alpha = if (stage.hasCard) ramp(p, 0.3f, 1f) else 1f
    translationY = (stage.frame(size).top + 24.dp.toPx() * (1f - p))
}

/** A rounded rectangle somewhere inside the layer. The phone clips to it without redrawing the content. */
private data class FrameShape(val frame: Rect, val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) =
        Outline.Rounded(RoundRect(frame, CornerRadius(radius)))
}
