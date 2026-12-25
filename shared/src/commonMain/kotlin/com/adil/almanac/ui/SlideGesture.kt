package com.adil.almanac.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUp
import kotlin.math.abs

private const val HOLD_MS = 120L

private enum class Touch { Slide, Tap, Other }

/**
 * A slider inside a scrolling list. Moving sideways or holding still for a moment picks it up.
 * From then on it keeps the finger until it lifts, also when the finger moves up or down, so the
 * list can't start scrolling. A quick swipe up or down is left to the list.
 */
suspend fun PointerInputScope.detectSlide(
    onStart: (Offset) -> Unit,
    onMove: (PointerInputChange) -> Unit,
    onEnd: () -> Unit,
    onTap: ((Offset) -> Unit)? = null,
) = awaitEachGesture {
    // A slider can also be a button, like a topic. The button claims the touch first, and that is fine.
    val down = awaitFirstDown(requireUnconsumed = false)
    val touch = withTimeoutOrNull(HOLD_MS) { awaitKind(down) } ?: Touch.Slide
    if (touch == Touch.Tap) onTap?.invoke(down.position)
    if (touch != Touch.Slide) return@awaitEachGesture

    onStart(down.position)
    try {
        while (true) {
            val change = awaitPointerEvent().changes.find { it.id == down.id } ?: break
            change.consume()
            if (!change.pressed) break
            onMove(change)
        }
    } finally {
        onEnd()
    }
}

private suspend fun AwaitPointerEventScope.awaitKind(down: PointerInputChange): Touch {
    while (true) {
        val change = awaitPointerEvent().changes.find { it.id == down.id } ?: return Touch.Other
        if (change.isConsumed) return Touch.Other
        if (change.changedToUp()) return Touch.Tap
        val moved = change.position - down.position
        if (moved.getDistance() > viewConfiguration.touchSlop) {
            if (abs(moved.x) <= abs(moved.y)) return Touch.Other
            change.consume()
            return Touch.Slide
        }
    }
}
