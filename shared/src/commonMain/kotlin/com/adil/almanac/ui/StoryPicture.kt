package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.close_picture
import almanac.shared.generated.resources.expand_picture
import almanac.shared.generated.resources.picture_credit
import almanac.shared.generated.resources.story_picture
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.Scale
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.stringResource

/** Wider than any preview picture, so expanding always brings more of it into view. */
private const val SLOT_SHAPE = 2.2f
private val Corner = 18.dp
/** The same as beside a card on Today. */
private val Side = 8.dp
private val Ends = 24.dp
/** Enough that no word can be read. On a black page a stronger blur only looks like darkness. */
private val Blur = 10.dp
private const val DIM = 0.15f
/** For phones that can't blur, before Android 12. */
private const val DIM_ALONE = 0.86f
/** Smaller ones are logos and icons. They would look broken at this size. */
private const val MIN_WIDTH = 400

/** Known before the story opens. Without one it has no space either, so nothing can jump. */
val StoryItem.hasPicture get() = imageUrl.startsWith("https://")

/** @return null while it loads. [Loaded.picture] is null if there is none to show. */
@Composable
private fun load(story: StoryItem): Loaded? {
    val context = LocalPlatformContext.current
    val window = LocalWindowInfo.current.containerSize
    // Loaded once, at the size it has when expanded.
    val request = remember(story.imageUrl, window) {
        ImageRequest.Builder(context)
            .data(story.imageUrl)
            .size(window.width.coerceAtLeast(1), window.height.coerceAtLeast(1))
            .scale(Scale.FIT)
            .precision(Precision.INEXACT)
            .build()
    }
    val state by rememberAsyncImagePainter(request).state.collectAsState()
    return when (val now = state) {
        is AsyncImagePainter.State.Success -> remember(now) {
            Picture(story.id, now.painter).takeIf { it.size.width >= MIN_WIDTH && it.size.height > 0f }
                ?.let(::Loaded) ?: Loaded.None
        }
        is AsyncImagePainter.State.Error -> Loaded.None
        else -> null
    }
}

private class Loaded(val picture: Picture?) {
    companion object {
        val None = Loaded(null)
    }
}

/**
 * The picture in the story, or a plain card with the logo if it can't be loaded. Its space is there
 * from the start, so the text never jumps. Only for a story that [hasPicture].
 *
 * @param onTap called with where it is. Never called for the plain card.
 */
@Composable
fun StoryPicture(
    stage: StoryStage,
    story: StoryItem,
    pictures: PictureStage,
    onTap: (Picture, LayoutCoordinates) -> Unit,
    modifier: Modifier = Modifier,
) {
    val loaded = load(story)
    // Like the text: what arrives during the movement waits for its end, then fades in.
    var shown by remember { mutableStateOf(loaded.takeIf { it?.picture == null }) }
    val fade = remember { Animatable(if (shown != null) 1f else 0f) }
    LaunchedEffect(loaded) {
        if (loaded == null || loaded === shown) return@LaunchedEffect
        snapshotFlow { stage.progress.value }.first { it == 1f }
        shown = loaded
        fade.animateTo(1f, almanacTween())
    }
    var place by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val picture = shown?.picture
    val label = stringResource(Res.string.story_picture)
    Column(modifier.widthIn(max = 520.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(SLOT_SHAPE)
                .onPlaced { place = it }
                .clip(RoundedCornerShape(Corner))
                .background(AlmanacColors.Card)
                .then(
                    if (picture == null) Modifier
                    else Modifier
                        .clickable(onClickLabel = stringResource(Res.string.expand_picture), role = Role.Button) {
                            place?.takeIf { it.isAttached }?.let { onTap(picture, it) }
                        }
                        .semantics { contentDescription = label },
                ),
            Alignment.Center,
        ) {
            val arriving = Modifier.graphicsLayer {
                // While it is out, its place in the story is empty.
                alpha = if (picture != null && pictures.picture?.storyId == story.id) 0f else fade.value
            }
            when {
                shown == null -> Unit
                picture == null -> Logo(arriving)
                else -> Image(picture.painter, null, arriving.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        // Its line is there from the start too. A plain card has nobody to credit.
        BasicText(
            stringResource(Res.string.picture_credit, story.source),
            Modifier
                .padding(top = 8.dp)
                .graphicsLayer { alpha = if (picture != null) fade.value else 0f }
                .then(if (picture != null) Modifier else Modifier.clearAndSetSemantics {}),
            style = type.small,
            color = { AlmanacColors.Small },
        )
    }
}

/** The bars of docs/logo/icon.svg, quiet enough for an empty card. */
@Composable
private fun Logo(modifier: Modifier) = Canvas(modifier.size(56.dp)) {
    val unit = size.width / 54f
    fun bar(x: Float, top: Float, bottom: Float, color: Color) = drawLine(
        color, Offset((x - 27f) * unit, (top - 27f) * unit), Offset((x - 27f) * unit, (bottom - 27f) * unit),
        strokeWidth = 3.6f * unit, cap = StrokeCap.Round,
    )
    val quiet = AlmanacColors.UnreadLine
    bar(33f, 65f, 76f, quiet)
    bar(40f, 54f, 76f, quiet)
    bar(47f, 43f, 65f, quiet)
    bar(54f, 32f, 65f, AlmanacColors.Gold.copy(alpha = 0.7f))
    bar(61f, 43f, 65f, quiet)
    bar(68f, 54f, 76f, quiet)
    bar(75f, 65f, 76f, quiet)
}

/** What lies behind an expanded picture: a second copy of the page, blurred once. */
class Backdrop(val layer: GraphicsLayer, val blurs: Boolean)

@Composable
fun rememberBackdrop(): Backdrop {
    val layer = rememberGraphicsLayer()
    val radius = with(LocalDensity.current) { Blur.toPx() }
    return remember(layer, radius) {
        val blur = BlurEffect(radius, radius, TileMode.Clamp)
        val blurs = blur.isSupported()
        if (blurs) layer.renderEffect = blur
        Backdrop(layer, blurs)
    }
}

/** Put on the page. It only does something while a picture is out. */
fun Modifier.behind(pictures: PictureStage, backdrop: Backdrop) = drawWithContent {
    drawContent()
    if (pictures.picture != null && backdrop.blurs) {
        backdrop.layer.record {
            // Without this the sharp page would show through the gaps between blurred letters.
            drawRect(AlmanacColors.Background)
            this@drawWithContent.drawContent()
        }
    }
}

/**
 * The expanded picture, over the blurred page. Never the full screen.
 *
 * The strength of the blur never changes. The blurred page fades in over the sharp one, which costs the
 * phone almost nothing, while a growing blur would be worked out again for every frame.
 *
 * @param safe the parts of the screen taken by the system.
 * @param bar the bottom of the bar at the top, which may cover a part of the picture's place.
 */
@Composable
fun ExpandedPicture(pictures: PictureStage, backdrop: Backdrop, safe: PaddingValues, bar: () -> Float) {
    val picture = pictures.picture ?: return
    val label = stringResource(Res.string.story_picture)
    val close = stringResource(Res.string.close_picture)
    Box(Modifier.fillMaxSize().pointerInput(pictures) { detectTapGestures { pictures.toggle() } }) {
        if (backdrop.blurs) {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { alpha = pictures.progress.value }
                    .drawBehind { drawLayer(backdrop.layer) },
            )
        }
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = pictures.progress.value * if (backdrop.blurs) DIM else DIM_ALONE }
                .background(AlmanacColors.Background),
        )
        Image(
            picture.painter,
            null,
            Modifier
                // It comes out from under the bar, instead of jumping over it.
                .drawWithContent {
                    val covered = bar() * (1f - ramp(pictures.progress.value, 0f, 0.4f))
                    if (pictures.from.top < bar() && covered > 0f) clipRect(top = covered) { this@drawWithContent.drawContent() }
                    else drawContent()
                }
                .layout { measurable, constraints ->
                    val room = Rect(
                        safe.calculateLeftPadding(layoutDirection).toPx() + Side.toPx(),
                        safe.calculateTopPadding().toPx() + Ends.toPx(),
                        constraints.maxWidth - safe.calculateRightPadding(layoutDirection).toPx() - Side.toPx(),
                        constraints.maxHeight - safe.calculateBottomPadding().toPx() - Ends.toPx(),
                    )
                    val to = expandedPlace(picture.size, room)
                    val placeable = measurable.measure(
                        Constraints.fixed(to.width.roundToInt().coerceAtLeast(1), to.height.roundToInt().coerceAtLeast(1)),
                    )
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        // Only this block runs during the movement. Nothing is laid out again.
                        placeable.placeWithLayer(to.left.roundToInt(), to.top.roundToInt()) {
                            val frame = PictureFrame(pictures.from, to, pictures.progress.value)
                            scaleX = frame.scale
                            scaleY = frame.scale
                            translationX = frame.shift.x
                            translationY = frame.shift.y
                            shape = frame.shape(Corner.toPx())
                            clip = true
                        }
                    }
                }
                .then(
                    if (!pictures.isOpen) Modifier.clearAndSetSemantics {}
                    else Modifier.semantics {
                        contentDescription = label
                        role = Role.Button
                        onClick(close) { pictures.close(); true }
                    },
                ),
            contentScale = ContentScale.FillBounds,
        )
    }
    // Composed after the story's own, so back closes the picture first.
    BackSwipe(pictures.isOpen, onProgress = pictures::pull, onCancel = pictures::letGo, onBack = pictures::close)
}
