package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.body_loading
import almanac.shared.generated.resources.body_missing
import almanac.shared.generated.resources.close_story
import almanac.shared.generated.resources.listen
import almanac.shared.generated.resources.pause
import almanac.shared.generated.resources.read_on
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.CompositingStrategy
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
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.adil.almanac.audio.Listening
import com.adil.almanac.audio.NowPlaying
import com.adil.almanac.audio.Track
import com.adil.almanac.data.HEADING
import com.adil.almanac.data.without
import com.adil.almanac.model.Summaries
import com.adil.almanac.model.Summary
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * @param body the article: null while it is being fetched, empty if it can't be read.
 * @param onSwiped called once the reader knows that stories can be swiped. Null if they already do.
 */
@Composable
fun StoryOverlay(
    stage: StoryStage,
    body: (Long) -> List<String>?,
    onPrepare: (StoryItem) -> Unit,
    listening: Listening? = null,
    onListen: (StoryItem) -> Unit = {},
    now: NowPlaying? = null,
    summaries: Summaries? = null,
    onSwiped: (() -> Unit)? = null,
) {
    val story = stage.story ?: return
    key(stage.visit) { Story(stage, story, body, onPrepare, listening, onListen, now, summaries, onSwiped) }
}

/** Where the headline rests inside one full story, for the way back to its card. */
private class Headline {
    var at by mutableStateOf(Offset.Zero)
    var text by mutableStateOf<TextLayoutResult?>(null)
    var scroll by mutableStateOf<ScrollState?>(null)
}

@Composable
private fun Story(
    stage: StoryStage,
    story: StoryItem,
    body: (Long) -> List<String>?,
    onPrepare: (StoryItem) -> Unit,
    listening: Listening?,
    onListen: (StoryItem) -> Unit,
    now: NowPlaying?,
    summaries: Summaries?,
    onSwiped: (() -> Unit)?,
) {
    val progress = stage.progress
    val pages = stage.pages
    val pager = remember {
        PagerState(currentPage = pages.indexOfFirst { it.id == story.id }.coerceAtLeast(0)) { pages.size }
    }
    val settled by remember { derivedStateOf { progress.value == 1f } }
    // Stays true, so the neighbours aren't thrown away in the first frame of closing.
    var arrived by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        snapshotFlow { progress.value }.first { it == 1f }
        arrived = true
    }
    // Once, on the first story with others beside it. Swiping, closing or "Got it" ends it for good.
    var hint by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (onSwiped == null || pages.size < 2) return@LaunchedEffect
        snapshotFlow { arrived }.first { it }
        delay(700)
        hint = stage.isOpen && stage.turned == null
    }
    val learned = {
        if (hint) {
            hint = false
            onSwiped?.invoke()
        }
    }
    LaunchedEffect(stage.turned) {
        if (stage.turned != null) {
            hint = false
            onSwiped?.invoke()
        }
    }
    val headlines = remember { pages.associate { it.id to Headline() } }
    val headline = headlines[story.id]
    // Where the headline rests inside the card.
    var small by remember { mutableStateOf(Offset.Zero) }
    var smallText by remember { mutableStateOf<TextLayoutResult?>(null) }

    // The first page is the story that was opened, so only the pages after it are a turn.
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.drop(1).collect { stage.turnTo(pages[it]) } }
    // A swipe may still be gliding. The story that fills most of the screen is the one to close.
    val close = {
        learned()
        stage.turnTo(pages[pager.currentPage])
        stage.close()
    }
    val pictures = stage.pictures
    DisposableEffect(Unit) { onDispose(pictures::putBack) }
    val backdrop = rememberBackdrop()
    var whole by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var bar by remember { mutableStateOf(0f) }
    val expand = { picture: Picture, place: LayoutCoordinates ->
        val open = settled && stage.isOpen && !pager.isScrollInProgress
        whole?.takeIf { it.isAttached && open }?.let {
            pictures.open(picture, it.localBoundingBoxOf(place, clipBounds = false))
        }
        Unit
    }
    // An expanded picture takes the back swipe first.
    BackSwipe(stage.isOpen && !pictures.isOpen, onProgress = stage::pull, onCancel = stage::letGo, onBack = close)

    val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
    val top = insets.calculateTopPadding() + 8.dp

    Box(
        Modifier
            .fillMaxSize()
            .onPlaced { whole = it }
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
        Box(
            Modifier
                .fillMaxSize()
                .behind(pictures, backdrop)
                // TalkBack must not reach the page behind a picture.
                .then(if (pictures.isOpen) Modifier.clearAndSetSemantics {} else Modifier),
        ) {
            HorizontalPager(
                pager,
                Modifier.fillMaxSize(),
                // The neighbours are laid out once the story has arrived, ready before a finger moves them.
                beyondViewportPageCount = if (arrived) 1 else 0,
                userScrollEnabled = settled && stage.isOpen,
                key = { pages[it].id },
            ) { page ->
                val item = pages[page]
                LaunchedEffect(item.id) { onPrepare(item) }
                Page(stage, item, body(item.id), listening, now?.track?.takeIf { it.whole && it.id == item.id }, headlines.getValue(item.id), top, if (now != null) PlayerBarSpace else 0.dp, pictures, expand, summaries)
            }

            Box(
                Modifier
                    .onPlaced { bar = it.size.height.toFloat() }
                    .arrives(stage)
                    .fillMaxWidth()
                    .background(AlmanacColors.Background)
                    .padding(start = 12.dp, end = 12.dp, top = top, bottom = 8.dp),
            ) {
                GlyphButton(
                    Glyph.Down, stringResource(Res.string.close_story), close,
                    size = 20.dp, fill = AlmanacColors.Card,
                )
                if (listening != null) {
                    val on = now?.track?.id == story.id && now.track.whole
                    Listen(on && now?.playing == true, Modifier.align(Alignment.CenterEnd)) {
                        if (on) listening.toggle() else onListen(story)
                    }
                }
            }
        }
        SwipeHint(
            pager,
            visible = hint && !pictures.isOpen,
            onDone = learned,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp)
                .padding(bottom = insets.calculateBottomPadding() + 16.dp + if (now != null) PlayerBarSpace else 0.dp),
        )
        ExpandedPicture(pictures, backdrop, insets, bar = { bar })

        if (stage.hasCard) {
            CardFace(stage, story, onTitle = { small = it }, onTitleText = { smallText = it })
            FlyingHeadline(
                progress = { progress.value },
                small = { smallText },
                large = { headline?.text },
                from = { stage.card.topLeft + small },
                to = {
                    val scrolled = headline?.scroll?.value ?: 0
                    (headline?.at ?: Offset.Zero) - Offset(0f, scrolled.toFloat())
                },
            )
        }
    }
}

@Composable
private fun Page(
    stage: StoryStage, story: StoryItem, body: List<String>?, listening: Listening?, track: Track?, headline: Headline, top: Dp, below: Dp,
    pictures: PictureStage, onPicture: (Picture, LayoutCoordinates) -> Unit,
    summaries: Summaries?,
) {
    val scroll = rememberScrollState()
    SideEffect { headline.scroll = scroll }
    val article = remember(body, story.text) { body?.without(story.text) }
    val line = rememberVoiceLine(track, listening, stage, scroll, body?.size ?: 0, article?.size ?: 0)
    val summary = rememberSummary(story, summaries)
    Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
        var column by remember { mutableStateOf<LayoutCoordinates?>(null) }
        Column(
            Modifier
                .onPlaced {
                    column = it
                    line.page = it
                }
                .voiceLine(line) { summary?.showing == true }
                .padding(start = 24.dp, end = 24.dp, top = top + 76.dp)
                .padding(bottom = 40.dp + below + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
        ) {
            BasicText(
                story.title,
                Modifier
                    .onPlaced { title ->
                        column?.let { headline.at = it.localPositionOf(title, Offset.Zero) }
                        line.placed(TITLE, title)
                    }
                    // On the way, the flying words stand in for it.
                    .graphicsLayer { alpha = if (stage.hasCard && stage.progress.value < 1f) 0f else 1f }
                    .semantics { heading() },
                style = type.story,
                onTextLayout = { headline.text = it },
            )
            Column(Modifier.arrives(stage)) {
                if (summary == null) BasicText(
                    story.meta, Modifier.padding(top = 16.dp), style = type.label, color = { AlmanacColors.Small },
                ) else SummaryRow(story.meta, summary)
                if (story.hasPicture) StoryPicture(stage, story, pictures, onPicture, Modifier.padding(top = 24.dp))
                val original = @Composable {
                    Column {
                        if (story.text.isNotBlank()) BasicText(
                            story.text, Modifier.padding(top = 28.dp).onPlaced { line.placed(OPENING, it) }, style = type.opening,
                        )
                        // The summary's own line already says so.
                        if (summary?.now != Summary.Blocked || !article.isNullOrEmpty()) Body(stage, article, line)
                    }
                }
                if (summary != null) SummaryText(summary, original) else original()
                if (story.url.startsWith("http")) Original(story.url)
            }
        }
    }
}

@Composable
private fun Listen(playing: Boolean, modifier: Modifier, onClick: () -> Unit) = Row(
    modifier
        .heightIn(min = 48.dp)
        .clip(CircleShape)
        .background(AlmanacColors.Card)
        .clickable(role = Role.Button, onClick = onClick)
        .padding(start = 14.dp, end = 18.dp),
    Arrangement.spacedBy(8.dp),
    Alignment.CenterVertically,
) {
    PlayPauseIcon(playing, 18.dp, AlmanacColors.Gold)
    // The two words lie on top of each other, so the button keeps its width while they trade places.
    val pause = animateFloatAsState(if (playing) 1f else 0f, almanacTween(320))
    Box {
        ListenWord(Res.string.listen, shown = !playing) { 1f - pause.value }
        ListenWord(Res.string.pause, shown = playing) { pause.value }
    }
}

@Composable
private fun ListenWord(word: StringResource, shown: Boolean, alpha: () -> Float) = BasicText(
    stringResource(word),
    Modifier
        .graphicsLayer { this.alpha = ramp(alpha(), 0.4f, 1f) }
        .then(if (shown) Modifier else Modifier.clearAndSetSemantics {}),
    style = type.listen,
    color = { AlmanacColors.Gold },
)

/** A copy of the card, for the first moments of opening and the last of closing. */
@Composable
private fun CardFace(
    stage: StoryStage,
    story: StoryItem,
    onTitle: (Offset) -> Unit,
    onTitleText: (TextLayoutResult) -> Unit,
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
                .graphicsLayer { alpha = 0f },
            onTitleText = onTitleText,
        ) { StoryMeta(story, fade) }
        StorySummary(story, fade)
    }
}

private const val FIRST_PARAGRAPHS = 5
private const val PARAGRAPHS_A_FRAME = 2

@Composable
private fun Body(stage: StoryStage, body: List<String>?, line: VoiceLine) {
    // Text that arrives during the movement waits for its end, then fades in.
    var shown by remember { mutableStateOf(body) }
    val fade = remember { Animatable(if (body != null) 1f else 0f) }
    LaunchedEffect(body) {
        if (body == null || body == shown) return@LaunchedEffect
        snapshotFlow { stage.progress.value }.first { it == 1f }
        shown = body
        fade.animateTo(1f, almanacTween())
    }
    val text = shown
    // A whole article is far too much to lay out in one frame. The first screenful comes with the movement,
    // and the rest is added below it, a little in each frame, once everything stands still.
    var laidOut by remember(text) { mutableIntStateOf(FIRST_PARAGRAPHS) }
    LaunchedEffect(text) {
        val all = text?.size ?: return@LaunchedEffect
        while (laidOut < all) {
            snapshotFlow { stage.progress.value }.first { it == 1f }
            withFrameNanos {}
            laidOut += PARAGRAPHS_A_FRAME
        }
    }
    if (text.isNullOrEmpty()) {
        BasicText(
            stringResource(if (text == null) Res.string.body_loading else Res.string.body_missing),
            Modifier.padding(top = 20.dp),
            style = type.summary,
            color = { AlmanacColors.Small },
        )
        return
    }
    // No line of text lies over another, so each may fade on its own. A page this long needs no layer then.
    Column(Modifier.graphicsLayer { alpha = fade.value; compositingStrategy = CompositingStrategy.ModulateAlpha }) {
        text.take(laidOut).forEachIndexed { i, it ->
            val spot = Modifier.onPlaced { place -> line.placed(i, place) }
            if (it.startsWith(HEADING)) {
                BasicText(
                    it.removePrefix(HEADING), Modifier.padding(top = 32.dp).then(spot).semantics { heading() },
                    style = type.headline, color = { AlmanacColors.Text },
                )
            } else {
                BasicText(it, Modifier.padding(top = 20.dp).then(spot), style = type.body, color = { AlmanacColors.Body })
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
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        BasicText(stringResource(Res.string.read_on, siteOf(url)), Modifier.weight(1f), style = type.choice, color = { AlmanacColors.Gold })
        GlyphIcon(Glyph.Out, 18.dp, AlmanacColors.Gold)
    }
}

/** "https://www.bbc.com/news/x" is on "bbc.com". */
internal fun siteOf(url: String) =
    url.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#').removePrefix("www.")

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
