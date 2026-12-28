package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.done
import almanac.shared.generated.resources.next
import almanac.shared.generated.resources.skip_tour
import almanac.shared.generated.resources.step_of
import almanac.shared.generated.resources.tour_lines
import almanac.shared.generated.resources.tour_play
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The places the tour points at, in its order. Only what a reader wouldn't find alone. */
enum class Spot(val words: StringResource) {
    Lines(Res.string.tour_lines),
    Play(Res.string.tour_play),
}

/** Knows where the spots are. Only exists until the tour has been seen. */
@Stable
class Tour {
    private val places = HashMap<Spot, LayoutCoordinates>()
    private var moves by mutableIntStateOf(0)

    fun placed(spot: Spot, at: LayoutCoordinates) {
        places[spot] = at
        moves++
    }

    /** Null when the spot isn't on the screen, such as the play button on a day without audio. */
    fun find(spot: Spot): Rect? {
        // Read, so whoever asks is told when something moves.
        moves
        return places[spot]?.takeIf { it.isAttached }?.boundsInRoot()?.takeIf { it.width > 0f && it.height > 0f }
    }
}

fun Modifier.spot(tour: Tour?, spot: Spot) =
    if (tour == null) this else onGloballyPositioned { tour.placed(spot, it) }

/**
 * Shows a new reader around: the screen darkens, and a bright window glides from one spot to the next.
 * Must cover the whole app, because the spots are measured from its corner.
 */
@Composable
fun TourOverlay(tour: Tour, onDone: () -> Unit) {
    val spots = Spot.entries.filter { tour.find(it) != null }
    if (spots.isEmpty()) return
    var saved by rememberSaveable { mutableIntStateOf(0) }
    val step = saved.coerceAtMost(spots.lastIndex)
    val target = tour.find(spots[step]) ?: return

    val scope = rememberCoroutineScope()
    val shade = remember { Animatable(0f) }
    val window = remember { Animatable(target, Rect.VectorConverter) }
    // The words change while they can't be seen.
    var told by remember { mutableIntStateOf(step) }
    val words = remember { Animatable(1f) }
    LaunchedEffect(Unit) { shade.animateTo(1f, almanacTween()) }
    LaunchedEffect(target) { window.animateTo(target, almanacTween()) }
    LaunchedEffect(step) {
        if (told != step) {
            words.animateTo(0f, almanacTween(120))
            told = step
        }
        words.animateTo(1f, almanacTween(300))
    }
    val finish: () -> Unit = {
        scope.launch {
            shade.animateTo(0f, almanacTween(240))
            onDone()
        }
    }
    BackSwipe(enabled = true, onProgress = {}, onCancel = {}, onBack = { if (step > 0) saved = step - 1 else finish() })

    val path = remember { Path() }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = shade.value }
            // Nothing underneath can be touched until the tour is over.
            .pointerInput(Unit) {}
            .drawBehind {
                val edge = 8.dp.toPx()
                val at = window.value
                val hole = Rect(maxOf(at.left, edge), at.top, minOf(at.right, size.width - edge), at.bottom)
                val corner = CornerRadius(minOf(22.dp.toPx(), hole.height / 2))
                path.rewind()
                path.fillType = PathFillType.EvenOdd
                path.addRect(Rect(0f, 0f, size.width, size.height))
                path.addRoundRect(RoundRect(hole, corner))
                drawPath(path, Color.Black, alpha = 0.78f)
                drawRoundRect(
                    AlmanacColors.Gold, hole.topLeft, Size(hole.width, hole.height), corner, Stroke(1.5.dp.toPx()),
                )
            },
    ) {
        val spot = spots[told.coerceAtMost(spots.lastIndex)]
        val insets = WindowInsets.safeDrawing
        // Where the card's arrow touches its edge. Null when the card had to cover the window.
        var tip by remember { mutableStateOf<Offset?>(null) }
        val arrow = remember { Path() }
        Column(
            Modifier
                .layout { measurable, constraints ->
                    val gap = 16.dp.roundToPx()
                    val top = insets.getTop(this) + gap
                    val bottom = constraints.maxHeight - insets.getBottom(this) - gap
                    val left = insets.getLeft(this, layoutDirection) + gap
                    val right = constraints.maxWidth - insets.getRight(this, layoutDirection) - gap
                    val card = measurable.measure(
                        constraints.copy(
                            minWidth = 0, minHeight = 0,
                            maxWidth = minOf(right - left, 420.dp.roundToPx()).coerceAtLeast(0),
                            maxHeight = (bottom - top).coerceAtLeast(0),
                        ),
                    )
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        val near = tour.find(spot) ?: target
                        val x = left + (right - left - card.width) / 2
                        val y = beside(near, card.height, top, bottom, gap)
                        val corner = 32.dp.toPx()
                        val middle = (near.center.x - x).coerceIn(corner, maxOf(corner, card.width - corner))
                        tip = when {
                            y >= near.bottom -> Offset(middle, 0f)
                            y + card.height <= near.top -> Offset(middle, card.height.toFloat())
                            else -> null
                        }
                        card.place(x, y)
                    }
                }
                .graphicsLayer {
                    alpha = words.value
                    translationY = (1f - words.value) * 12.dp.toPx()
                }
                .fillMaxWidth()
                .drawBehind {
                    val at = tip ?: return@drawBehind
                    val half = 10.dp.toPx()
                    val out = if (at.y == 0f) -9.dp.toPx() else 9.dp.toPx()
                    arrow.rewind()
                    arrow.moveTo(at.x - half, at.y)
                    arrow.lineTo(at.x, at.y + out)
                    arrow.lineTo(at.x + half, at.y)
                    arrow.close()
                    drawPath(arrow, AlmanacColors.Text)
                }
                .clip(RoundedCornerShape(22.dp))
                // Light, unlike anything in the app, so it never looks like a part of the screen.
                .background(AlmanacColors.Text)
                .padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 12.dp),
        ) {
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            ) {
                if (spots.size > 1) {
                    BasicText(
                        stringResource(Res.string.step_of, spots.indexOf(spot) + 1, spots.size),
                        Modifier.padding(bottom = 4.dp),
                        style = type.small,
                        color = { AlmanacColors.EmptyBar },
                    )
                }
                BasicText(
                    stringResource(spot.words), Modifier.padding(end = 8.dp),
                    style = type.text, color = { AlmanacColors.Background },
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp),
                Arrangement.SpaceBetween,
                Alignment.CenterVertically,
            ) {
                val last = step == spots.lastIndex
                if (last) Box(Modifier) else Choice(stringResource(Res.string.skip_tour), main = false, finish)
                Choice(stringResource(if (last) Res.string.done else Res.string.next), main = true) {
                    if (last) finish() else saved = step + 1
                }
            }
        }
    }
}

/** A button on the light cards that explain something. */
@Composable
internal fun Choice(label: String, main: Boolean, onClick: () -> Unit) = Box(
    Modifier
        .heightIn(min = 48.dp)
        .clip(CircleShape)
        .background(if (main) AlmanacColors.Background else Color.Transparent)
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = if (main) 24.dp else 12.dp),
    Alignment.Center,
) { BasicText(label, style = type.choice, color = { if (main) AlmanacColors.Text else AlmanacColors.EmptyBar }) }

/** Where a card of [height] goes: under the window if it fits, else above it, else at the bottom. */
internal fun beside(window: Rect, height: Int, top: Int, bottom: Int, gap: Int): Int {
    val under = window.bottom.roundToInt() + gap
    val above = window.top.roundToInt() - gap - height
    return when {
        under + height <= bottom -> maxOf(under, top)
        above >= top -> above
        else -> maxOf(bottom - height, top)
    }
}
