package com.adil.almanac.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.dp
import com.adil.almanac.audio.Listening
import com.adil.almanac.audio.Track
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Keys for the two texts above the article. Its paragraphs count from 0. */
internal const val TITLE = -2
internal const val OPENING = -1

/**
 * Where the text of a [place] in the spoken story stands on the page.
 *
 * @param body paragraphs in the article.
 * @param shown paragraphs on the page below the opening. One less if the opening is the first of them.
 */
internal fun spotOf(place: Int, body: Int, shown: Int): Int = when {
    place == 0 -> TITLE
    body == 0 || place <= body - shown -> OPENING
    else -> place - 1 - (body - shown)
}

/** The gold line beside the words being read aloud. It is only drawn, so following the voice lays nothing out. */
@Stable
internal class VoiceLine {
    val shown = Animatable(0f)
    val at = Animatable(Rect.Zero, Rect.VectorConverter)
    private val spots = mutableStateMapOf<Int, LayoutCoordinates>()

    /** The whole page, which scrolls. */
    var page: LayoutCoordinates? = null

    fun placed(spot: Int, where: LayoutCoordinates) {
        if (spots[spot] !== where) spots[spot] = where
    }

    /** Waits until the words are laid out: a long article comes in little by little. */
    suspend fun find(spot: Int): Rect? {
        val words = snapshotFlow { spots[spot] }.filterNotNull().first()
        return page?.takeIf { it.isAttached && words.isAttached }?.localBoundingBoxOf(words, clipBounds = false)
    }
}

/**
 * Follows the voice through a story: the line glides to the next words and the page scrolls along.
 * A reader who has scrolled away is left alone until those words are on the screen again.
 *
 * @param track the story being read in full, or null if it is another one or none.
 */
@Composable
internal fun rememberVoiceLine(
    track: Track?, listening: Listening?, stage: StoryStage, scroll: ScrollState, body: Int, shown: Int,
): VoiceLine {
    val line = remember { VoiceLine() }
    LaunchedEffect(track, listening, body, shown) {
        if (track == null || listening == null) {
            line.shown.animateTo(0f, almanacTween())
            return@LaunchedEffect
        }
        snapshotFlow { stage.progress.value }.first { it == 1f }
        listening.piece.collectLatest { number ->
            val piece = track.pieces.getOrNull(number) ?: return@collectLatest
            val words = line.find(spotOf(piece.place, body, shown)) ?: return@collectLatest
            val before = line.at.value
            val first = line.shown.value == 0f
            val top = scroll.value
            val near = first || before.bottom > top && before.top < top + scroll.viewportSize
            if (first) line.at.snapTo(words)
            launch { line.shown.animateTo(1f, almanacTween()) }
            launch { line.at.animateTo(words, almanacTween()) }
            if (near && !scroll.isScrollInProgress) {
                // A long paragraph moves on with each piece of it.
                val to = if (piece.place == 0) 0f else words.top + words.height * piece.share - scroll.viewportSize * 0.3f
                scroll.animateScrollTo(to.roundToInt().coerceIn(0, scroll.maxValue), almanacTween(700))
            }
        }
    }
    return line
}

/** @param hidden while other words stand in this place. */
internal fun Modifier.voiceLine(line: VoiceLine, hidden: () -> Boolean) = drawBehind {
    val alpha = line.shown.value
    if (alpha == 0f || hidden()) return@drawBehind
    val at = line.at.value
    val width = 2.dp.toPx()
    drawRoundRect(
        AlmanacColors.Gold, Offset(10.dp.toPx(), at.top + 4.dp.toPx()),
        Size(width, (at.height - 8.dp.toPx()).coerceAtLeast(width)), CornerRadius(width / 2), alpha = alpha,
    )
}
