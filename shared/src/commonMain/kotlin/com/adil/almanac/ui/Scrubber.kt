package com.adil.almanac.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.lazy.LazyListItemInfo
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
 * While the finger is down only the mark moves. The list glides to the story when the finger lifts.
 */
@Stable
class Scrubber(private val list: LazyListState, private val scope: CoroutineScope) {
    /** 0 at rest, 1 while the finger is down. */
    val lift = Animatable(0f)

    private var position by mutableFloatStateOf(0f)
    /** True from a drag until the list is moved another way. The mark then stays where it was left. */
    private var holds by mutableStateOf(false)
    /** Whether the date was on screen when the finger came down. The story's name then takes its place. */
    var nameInDate by mutableStateOf(false)
        private set
    private var target = 0f
    /** The finger is down. False again if something else moves the list meanwhile. */
    var held = false
        private set
    private var follow: Job? = null

    /** Where the mark is drawn. Read it while drawing, not while composing. */
    val mark: Float get() = (if (holds) position else listMark()).coerceAtLeast(0f)

    /** Known once the date has been on screen. */
    private var dateHeight = 0

    /**
     * The story at the top of the list. The last stories can never get up there, because the list ends first.
     * So while its last row comes in, the mark glides on, and at the very end it is on the last story.
     */
    private fun listMark(): Float {
        val position = list.storyPosition()
        val info = list.layoutInfo
        val items = info.visibleItemsInfo
        items.find { it.index == DATE_INDEX }?.let { dateHeight = it.size }
        val end = items.lastOrNull()?.takeIf { it.index == info.totalItemsCount - 1 && it.index >= FIRST_STORY_INDEX }
            ?: return position
        val left = end.offset + end.size + info.afterContentPadding - info.viewportEndOffset
        val first = items.find { it.index == FIRST_STORY_INDEX }
        val gone = first?.let { dateHeight + pinnedHeight(items) - it.offset }
        val last = end.index - FIRST_STORY_INDEX - if (end.contentType == "story") 0 else 1
        return markNearEnd(position, last, left, end.size + info.afterContentPadding, gone)
    }

    fun grab(to: Float) {
        held = true
        // Decided once per drag, so the name doesn't switch places while the list glides away.
        nameInDate = list.firstVisibleItemIndex == DATE_INDEX && list.storyPosition() < -0.6f
        scope.launch { lift.animateTo(1f, almanacTween(200)) }
        moveTo(to)
    }

    fun moveTo(to: Float) {
        // The first story means the very top, with the date.
        target = if (to < 0.5f) -1f else to
        if (follow?.isActive != true) {
            // From where the mark is seen, so it never jumps.
            position = if (holds) position else listMark()
            holds = true
            follow = scope.launch { follow() }
        }
    }

    /** Settles on the nearest story and stays there. Returns its place among the shown stories. */
    fun release(): Int {
        val story = target.roundToInt().coerceAtLeast(0)
        target = if (story == 0) -1f else story.toFloat()
        held = false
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
        var lifted = 0L
        var from = 0f
        while (true) {
            val now = withFrameNanos { it }
            val seconds = (now - last) / 1e9f
            last = now
            val left = target - position
            position = if (still || abs(left) < 0.003f) target else position + left * (1 - exp(-seconds / 0.03f))
            if (held) {
                lifted = 0L
                continue
            }
            if (lifted == 0L) {
                lifted = now
                // A far story is approached from close by, so the list never races past dozens of rows.
                from = list.storyPosition().coerceIn(target - NEAR, target + NEAR)
            }
            val ms = (now - lifted) / 1e6f
            val part = if (still) 1f else AlmanacEase.transform((ms / AlmanacMs).coerceAtMost(1f))
            list.showStory(from + (target - from) * part)
            // Held in place until the opened summary has finished growing.
            if (ms > AlmanacMs + 60) return
        }
    }

    private companion object {
        /** In stories. */
        const val NEAR = 5f
    }
}

private fun LazyListState.pinnedHeight() = pinnedHeight(layoutInfo.visibleItemsInfo)

private fun pinnedHeight(items: List<LazyListItemInfo>) = items.find { it.index == PINNED_INDEX }?.size ?: 0

/**
 * @param left how far the list can still scroll.
 * @param over the distance before the end in which the mark goes over to the [last] story.
 * @param gone how far the list has scrolled, if known. A short list starts on its first story all the same.
 */
internal fun markNearEnd(position: Float, last: Int, left: Int, over: Int, gone: Int?): Float {
    val from = position.coerceAtLeast(0f)
    val distance = if (gone == null) over else minOf(over, left + gone)
    if (distance <= 0 || left >= distance || last <= from) return position
    return from + (last - from) * (1f - left.coerceAtLeast(0) / distance.toFloat())
}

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

internal fun LazyListState.showStory(position: Float) {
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
