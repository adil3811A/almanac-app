package com.adil.almanac.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.LocalIndication
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp

private const val BOX = 20f

// Each half of the triangle becomes one bar: four corners, x then y. The halves overlap a little, so
// no seam shows between them.
private val PlayLeft = floatArrayOf(6f, 3.5f, 11.6f, 6.81f, 11.6f, 13.19f, 6f, 16.5f)
private val PauseLeft = floatArrayOf(5f, 4f, 8.5f, 4f, 8.5f, 16f, 5f, 16f)
private val PlayRight = floatArrayOf(11.5f, 6.75f, 17f, 10f, 17f, 10f, 11.5f, 13.25f)
private val PauseRight = floatArrayOf(11.5f, 4f, 15f, 4f, 15f, 16f, 11.5f, 16f)

/** The play triangle, which splits into the two pause bars and joins up again. */
@Composable
fun PlayPauseIcon(playing: Boolean, size: Dp, color: Color, modifier: Modifier = Modifier) {
    val pause = animateFloatAsState(if (playing) 1f else 0f, almanacTween(320))
    val path = remember { Path() }
    // Only drawn again on the way, never measured or composed.
    Canvas(modifier.size(size)) {
        path.rewind()
        path.addCorners(PlayLeft, PauseLeft, pause.value)
        path.addCorners(PlayRight, PauseRight, pause.value)
        scale(this.size.width / BOX, Offset.Zero) { drawPath(path, color) }
    }
}

/** A round button that also gives a little under the finger. */
@Composable
fun PlayPauseButton(
    playing: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    color: Color = AlmanacColors.Text,
    fill: Color = Color.Transparent,
) {
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val press = animateFloatAsState(if (pressed) 0.92f else 1f, almanacTween(if (pressed) 120 else 320))
    Box(
        modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = press.value
                scaleY = press.value
            }
            .clip(CircleShape)
            .background(fill)
            .clickable(touch, LocalIndication.current, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        Alignment.Center,
    ) { PlayPauseIcon(playing, size, color) }
}

private fun Path.addCorners(from: FloatArray, to: FloatArray, at: Float) {
    moveTo(lerp(from[0], to[0], at), lerp(from[1], to[1], at))
    for (i in 2 until from.size step 2) lineTo(lerp(from[i], to[i], at), lerp(from[i + 1], to[i + 1], at))
    close()
}
