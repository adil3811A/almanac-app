package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.got_it
import almanac.shared.generated.resources.swipe_hint
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Tells a reader once that there are stories to both sides. The page also leans over a little and
 * comes back, so the next story shows. The story underneath can be used all the time.
 */
@Composable
fun SwipeHint(pager: PagerState, visible: Boolean, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val shown = animateFloatAsState(if (visible) 1f else 0f, almanacTween())
    val gone by remember { derivedStateOf { shown.value == 0f } }
    val lean = with(LocalDensity.current) { 56.dp.toPx() }
    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        delay(500)
        // Not needed when the phone's animations are off. A finger on the page always wins.
        if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f || pager.isScrollInProgress) return@LaunchedEffect
        val last = pager.currentPage == pager.pageCount - 1
        pager.animateScrollBy(if (last) -lean else lean, almanacTween(520))
        pager.animateScrollToPage(pager.currentPage, animationSpec = almanacTween(620))
    }
    if (!visible && gone) return

    val scope = rememberCoroutineScope()
    Row(
        modifier
            .graphicsLayer {
                alpha = shown.value
                translationY = (1f - shown.value) * 24.dp.toPx()
            }
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(AlmanacColors.Text)
            // A swipe that starts on the card turns the page too.
            .pointerInput(pager) {
                fun settle() {
                    val turned = pager.currentPageOffsetFraction
                    val to = pager.currentPage + if (turned > 0.12f) 1 else if (turned < -0.12f) -1 else 0
                    scope.launch {
                        pager.animateScrollToPage(to.coerceIn(0, pager.pageCount - 1), animationSpec = almanacTween())
                    }
                }
                detectHorizontalDragGestures(onDragEnd = ::settle, onDragCancel = ::settle) { change, by ->
                    change.consume()
                    pager.dispatchRawDelta(-by)
                }
            }
            .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        BasicText(
            stringResource(Res.string.swipe_hint),
            Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            style = type.summary,
            color = { AlmanacColors.Background },
        )
        Choice(stringResource(Res.string.got_it), main = true, onDone)
    }
}
