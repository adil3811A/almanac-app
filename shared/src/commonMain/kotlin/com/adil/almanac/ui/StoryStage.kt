package com.adil.almanac.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/**
 * Moves one story between its card in the list and the full screen.
 *
 * Everything on screen is a function of [progress]: 0 is the card, 1 is the full story. The story is
 * laid out once, at full size, and only drawn differently on the way. So nothing is measured or
 * composed during the movement, and a tap or a back swipe can turn it round at any point.
 */
@Stable
class StoryStage(private val scope: CoroutineScope, private val onRead: (Long) -> Unit) {
    val progress = Animatable(0f)
    /** The expanded picture, above the open story. */
    val pictures = PictureStage(scope)
    var story by mutableStateOf<StoryItem?>(null)
        private set
    /** True as soon as a story is opened, false as soon as it is closed. */
    var isOpen by mutableStateOf(false)
        private set
    /** Counts openings. Swiping to another story stays within the same one. */
    var visit by mutableIntStateOf(0)
        private set
    /** The stories to swipe through. Fixed on opening, so a new edition can't move the pages. */
    var pages by mutableStateOf<List<StoryItem>>(emptyList())
        private set
    /** The story last swiped to, null while the reader is still on the one that was opened. */
    var turned by mutableStateOf<Long?>(null)
        private set
    private var from by mutableStateOf<CardPlace?>(null)

    // Filled in by the list while it is laid out. Only read at the start of a movement.
    private val cards = HashMap<Long, LayoutCoordinates>()
    var list: LayoutCoordinates? = null
    var pinned: LayoutCoordinates? = null
    /** The stories of the chosen topic, in order. */
    var shown: List<StoryItem> = emptyList()

    fun placed(id: Long, card: LayoutCoordinates) {
        cards[id] = card
    }

    fun open(item: StoryItem) {
        val same = story?.id == item.id && progress.value > 0f
        val previous = item.id != story?.id
        story = item
        isOpen = true
        if (!same) {
            from = find(item.id)
            visit++
            begin(item)
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (previous) progress.snapTo(0f)
            try {
                // The story is laid out in this frame. The clock starts after it, so nothing is skipped.
                withFrameNanos { }
                progress.animateTo(1f, almanacTween())
            } finally {
                // Only now, so the list isn't rebuilt during the movement.
                onRead(item.id)
            }
        }
    }

    /** Brings a story back after a rotation, without the movement. */
    fun restore(item: StoryItem, visit: Int) {
        this.visit = visit
        begin(item)
        story = item
        isOpen = true
        scope.launch(start = CoroutineStart.UNDISPATCHED) { progress.snapTo(1f) }
    }

    /** Opens a story asked for from outside the app. Over another open story, it takes its place at once. */
    fun show(item: StoryItem) {
        if (!isOpen) return open(item)
        if (item.id == story?.id) return
        from = null
        restore(item, visit + 1)
        onRead(item.id)
    }

    private fun begin(item: StoryItem) {
        pages = if (shown.any { it.id == item.id }) shown else listOf(item)
        turned = null
    }

    /** The reader has swiped to another story. */
    fun turnTo(item: StoryItem) {
        if (!isOpen || item.id == story?.id) return
        story = item
        turned = item.id
        onRead(item.id)
    }

    fun close() {
        findAgain()
        isOpen = false
        scope.launch {
            progress.animateTo(0f, almanacTween())
            story = null
        }
    }

    /** Follows a back swipe, from 0 to 1. */
    fun pull(by: Float) {
        findAgain()
        scope.launch(start = CoroutineStart.UNDISPATCHED) { progress.snapTo(1f - SWIPE_PULL / 2 * by) }
    }

    fun letGo() {
        scope.launch { progress.animateTo(1f, almanacTween()) }
    }

    /** False when the card can't be found, for example after a rotation. The story then just fades. */
    val hasCard: Boolean get() = from != null

    /** The visible shape on the way. */
    fun frame(full: Size): Rect {
        val whole = Rect(Offset.Zero, full)
        val start = from?.visible ?: whole.deflate(full.width * 0.04f)
        return lerp(start, whole, progress.value)
    }

    val card: Rect get() = from?.card ?: Rect.Zero

    // At full screen the card may be looked up again without a jump. Halfway it may not.
    private fun findAgain() {
        if (progress.value == 1f) story?.let { from = find(it.id) }
    }

    private fun find(id: Long): CardPlace? {
        val list = list?.takeIf { it.isAttached } ?: return null
        val card = cards[id]?.takeIf { it.isAttached } ?: return null
        val place = list.localBoundingBoxOf(card, clipBounds = false)
        // The part under the pinned bar or off the screen isn't visible.
        val top = pinned?.takeIf { it.isAttached }?.let { list.localBoundingBoxOf(it, clipBounds = false).bottom } ?: 0f
        val visible = Rect(
            place.left, maxOf(place.top, top), place.right, minOf(place.bottom, list.size.height.toFloat()),
        )
        return if (visible.height > 0f) CardPlace(place, visible) else null
    }

    private class CardPlace(val card: Rect, val visible: Rect)
}

/** 0 before [start], 1 after [end], and a straight line between. */
fun ramp(at: Float, start: Float, end: Float) = ((at - start) / (end - start)).coerceIn(0f, 1f)
