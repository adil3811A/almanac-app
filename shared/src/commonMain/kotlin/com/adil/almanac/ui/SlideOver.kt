package com.adil.almanac.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/** How far a back swipe pulls a screen away before the finger lets go. */
const val SWIPE_PULL = 0.3f

/**
 * A screen that fades in while sliding 48 from the right. It can turn round halfway.
 *
 * @param covered another screen lies on top and takes the back swipe.
 */
@Composable
fun SlideOver(visible: Boolean, onBack: () -> Unit, covered: Boolean = false, content: @Composable () -> Unit) {
    val shown = remember { Animatable(if (visible) 1f else 0f) }
    val gone by remember { derivedStateOf { shown.value == 0f } }
    val scope = rememberCoroutineScope()
    LaunchedEffect(visible) { shown.animateTo(if (visible) 1f else 0f, almanacTween()) }
    if (!visible && gone) return

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = shown.value
                translationX = (1f - shown.value) * 48.dp.toPx()
            }
            .background(AlmanacColors.Background)
            // While it leaves, touches already belong to the screen below.
            .then(if (visible) Modifier.pointerInput(Unit) {} else Modifier),
    ) { content() }

    BackSwipe(
        enabled = visible && !covered,
        onProgress = { scope.launch(start = CoroutineStart.UNDISPATCHED) { shown.snapTo(1f - SWIPE_PULL * it) } },
        onCancel = { scope.launch { shown.animateTo(1f, almanacTween()) } },
        onBack = onBack,
    )
}
