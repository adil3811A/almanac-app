package com.adil.almanac.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/** A loaded picture. The same one is drawn in the story and expanded, so it never changes halfway. */
class Picture(val storyId: Long, val painter: Painter) {
    val size: Size get() = painter.intrinsicSize
}

/**
 * Moves one picture between its place in the story and the middle of the screen.
 *
 * Works like [StoryStage]: everything on screen is a function of [progress], where 0 is the picture's
 * place in the story and 1 is expanded. So a tap or a back swipe can turn it round at any point.
 */
@Stable
class PictureStage(private val scope: CoroutineScope) {
    val progress = Animatable(0f)
    /** Stays until the picture is back in its place. */
    var picture by mutableStateOf<Picture?>(null)
        private set
    /** True as soon as it is tapped, false as soon as it is on its way back. */
    var isOpen by mutableStateOf(false)
        private set
    /** Its place in the story. The story can't scroll while the picture is out, so it stays right. */
    var from = Rect.Zero
        private set

    fun open(picture: Picture, from: Rect) {
        // Still on its way back. Turn round.
        if (this.picture == null) {
            this.picture = picture
            this.from = from
        }
        isOpen = true
        scope.launch(start = CoroutineStart.UNDISPATCHED) { progress.animateTo(1f, almanacTween()) }
    }

    fun close() {
        isOpen = false
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            progress.animateTo(0f, almanacTween())
            picture = null
        }
    }

    /** Without the movement, when its story leaves the screen. */
    fun putBack() {
        isOpen = false
        picture = null
        scope.launch(start = CoroutineStart.UNDISPATCHED) { progress.snapTo(0f) }
    }

    fun toggle() {
        val picture = picture ?: return
        if (isOpen) close() else open(picture, from)
    }

    /** Follows a back swipe, from 0 to 1. */
    fun pull(by: Float) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) { progress.snapTo(1f - SWIPE_PULL * by) }
    }

    fun letGo() {
        scope.launch { progress.animateTo(1f, almanacTween()) }
    }
}

/** The largest place inside [room] that shows a whole [picture], in the middle. */
fun expandedPlace(picture: Size, room: Rect): Rect {
    val scale = minOf(room.width / picture.width, room.height / picture.height)
    val size = Size(picture.width * scale, picture.height * scale)
    return Rect(room.center - Offset(size.width / 2, size.height / 2), size)
}

/** How to draw a picture that is laid out at its expanded place, so that it fills [frame]. */
class PictureFrame(from: Rect, private val to: Rect, progress: Float) {
    private val frame = lerp(from, to, progress)
    /** The picture always covers the frame. Its edges come into view as the frame takes its shape. */
    val scale = maxOf(frame.width / to.width, frame.height / to.height)
    val shift: Offset get() = frame.center - to.center

    /** The visible part, for a layer that is scaled by [scale]. */
    fun shape(radius: Float): Shape = CentredFrame(Size(frame.width / scale, frame.height / scale), radius / scale)
}

private data class CentredFrame(val frame: Size, val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val left = (size.width - frame.width) / 2
        val top = (size.height - frame.height) / 2
        return Outline.Rounded(
            RoundRect(left, top, left + frame.width, top + frame.height, CornerRadius(radius)),
        )
    }
}
