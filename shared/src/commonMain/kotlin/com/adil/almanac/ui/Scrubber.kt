package com.adil.almanac.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Places in the list: the date, the pinned bar, then the stories. */
const val DATE_INDEX = 0
const val PINNED_INDEX = 1
const val FIRST_STORY_INDEX = 2

/**
 * Moves the list from the progress lines.
 *
 * A position counts stories: 3.5 is halfway past the fourth. From -1 to 0 the date slides away.
 * The finger only sets a target. The list follows it frame by frame, so fast drags stay smooth.
 */
@Stable
class Scrubber(private val list: LazyListState, private val scope: CoroutineScope) {
    /** 0 at rest, 1 while the finger is down. */
    val lift = Animatable(0f)

    private var position by mutableFloatStateOf(0f)
    /** True from a drag until the list is moved another way. The mark then stays where it was left. */
    private var holds by mutableStateOf(false)
    private var target = 0f
    private var held = false
    private var settleNanos = 0L
    private var follow: Job? = null

    /** Where the mark is drawn. Read it while drawing, not while composing. */
    val mark: Float get() = (if (holds) position else list.storyPosition()).coerceAtLeast(0f)

    fun grab(to: Float) {
        held = true
        scope.launch { lift.animateTo(1f, almanacTween(200)) }
        moveTo(to)
    }

    fun moveTo(to: Float) {
        // The first story means the very top, with the date.
        target = if (to < 0.5f) -1f else to
        if (follow?.isActive != true) {
            position = list.storyPosition()
            holds = true
            follow = scope.launch { follow() }
        }
    }

    /** Settles on the nearest story and stays there. Returns its place among the shown stories. */
    fun release(): Int {
        val story = target.roundToInt().coerceAtLeast(0)
        target = if (story == 0) -1f else story.toFloat()
        held = false
        settleNanos = 0L
        scope.launch { lift.animateTo(0f, almanacTween()) }
        return story
    }

    /** The list is being moved by something else. */
    fun letGo() {
        follow?.cancel()
        held = false
        holds = false
        scope.launch { lift.animateTo(0f, almanacTween()) }
    }

    private suspend fun CoroutineScope.follow() {
        val still = coroutineContext[MotionDurationScale]?.scaleFactor == 0f
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val seconds = (now - last) / 1e9f
            last = now
            val left = target - position
            position = if (still || abs(left) < 0.003f) target else position + left * (1 - exp(-seconds / 0.07f))
            list.showStory(position)
            if (held || position != target) {
                settleNanos = now
            } else if (now - settleNanos > SETTLE_NANOS) {
                // Held in place until the opened summary has finished growing.
                return
            }
        }
    }

    private companion object {
        const val SETTLE_NANOS = (AlmanacMs + 60) * 1_000_000L
    }
}

private fun LazyListState.pinnedHeight() =
    layoutInfo.visibleItemsInfo.find { it.index == PINNED_INDEX }?.size ?: 0

fun LazyListState.storyPosition(): Float {
    val items = layoutInfo.visibleItemsInfo
    val date = items.find { it.index == DATE_INDEX }
    if (date != null && date.size > 0 && date.offset + date.size > 0) {
        return -(date.offset + date.size) / date.size.toFloat()
    }
    val top = pinnedHeight()
    val story = items.find { it.index >= FIRST_STORY_INDEX && it.offset + it.size > top } ?: return 0f
    val past = ((top - story.offset) / story.size.toFloat()).coerceIn(0f, 1f)
    return story.index - FIRST_STORY_INDEX + past
}

private fun LazyListState.showStory(position: Float) {
    val items = layoutInfo.visibleItemsInfo
    if (position < 0f) {
        val height = items.find { it.index == DATE_INDEX }?.size ?: 0
        requestScrollToItem(DATE_INDEX, ((position + 1f) * height).roundToInt())
        return
    }
    val index = FIRST_STORY_INDEX + position.toInt()
    val height = items.find { it.index == index }?.size
        ?: items.filter { it.index >= FIRST_STORY_INDEX }.let { s -> if (s.isEmpty()) 0 else s.sumOf { it.size } / s.size }
    requestScrollToItem(index, ((position - position.toInt()) * height).roundToInt() - pinnedHeight())
}

/** Which line a position belongs to. [lines] holds the line of each shown story, in order. */
fun lineAt(position: Float, lines: List<Int>): Float {
    if (lines.isEmpty()) return 0f
    val at = position.coerceIn(0f, lines.lastIndex.toFloat())
    val i = at.toInt()
    val next = lines.getOrElse(i + 1) { lines[i] }
    return lines[i] + (next - lines[i]) * (at - i)
}

/** The other way round: the position for a finger over a line. */
fun positionAt(line: Float, lines: List<Int>): Float {
    if (lines.isEmpty() || line <= lines.first()) return 0f
    if (line >= lines.last()) return lines.lastIndex.toFloat()
    val i = lines.indexOfLast { it <= line }
    return i + (line - lines[i]) / (lines[i + 1] - lines[i])
}
