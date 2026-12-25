package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.stories_slider
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import kotlin.math.exp
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

/**
 * One line per story, taller every tenth, all drawn in one canvas. A line fades to gold when its
 * story is read. The line of the story at the top of the list is bright, and dragging moves the list.
 *
 * @param lines the line of each story in the current topic.
 * @param onLand called with the place, among the shown stories, where the finger let go.
 */
@Composable
fun ProgressLines(
    read: List<Boolean>,
    lines: List<Int>,
    scrubber: Scrubber,
    onLand: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var before by remember { mutableStateOf(read) }
    var target by remember { mutableStateOf(read) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(read) {
        if (read == target) return@LaunchedEffect
        before = target
        target = read
        fade.snapTo(0f)
        fade.animateTo(1f, almanacTween())
    }

    val haptics = LocalHapticFeedback.current
    val label = stringResource(Res.string.stories_slider)
    val shown by rememberUpdatedState(lines)
    val land by rememberUpdatedState(onLand)
    val current by remember(scrubber) { derivedStateOf { scrubber.mark.roundToInt() } }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .ownsEdgeSwipes()
            .semantics {
                contentDescription = label
                val last = shown.lastIndex.coerceAtLeast(0)
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current.coerceIn(0, last).toFloat(), 0f..last.toFloat(), (last - 1).coerceAtLeast(0),
                )
                setProgress { to ->
                    if (shown.isEmpty()) return@setProgress false
                    scrubber.moveTo(to)
                    land(scrubber.release())
                    true
                }
            }
            .pointerInput(scrubber, read.size) {
                fun at(x: Float) = positionAt(x / size.width * (read.size - 1), shown)
                detectTapGestures { finger ->
                    if (shown.isNotEmpty()) {
                        scrubber.moveTo(at(finger.x))
                        land(scrubber.release())
                    }
                }
            }
            .pointerInput(scrubber, read.size) {
                fun at(x: Float) = positionAt(x / size.width * (read.size - 1), shown)
                var story = -1
                val finish = { if (shown.isNotEmpty()) land(scrubber.release()) }
                detectHorizontalDragGestures(
                    onDragStart = { if (shown.isNotEmpty()) scrubber.grab(at(it.x)) },
                    onDragEnd = finish,
                    onDragCancel = finish,
                ) { change, _ ->
                    change.consume()
                    if (shown.isEmpty()) return@detectHorizontalDragGestures
                    val to = at(change.position.x)
                    scrubber.moveTo(to)
                    if (to.roundToInt() != story) {
                        story = to.roundToInt()
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                    }
                }
            },
    ) {
        val width = 2.dp.toPx()
        val gap = if (target.size > 1) (size.width - width) / (target.size - 1) else 0f
        val bottom = 40.dp.toPx()
        val mark = lineAt(scrubber.mark, shown)
        val lift = scrubber.lift.value
        target.forEachIndexed { i, isRead ->
            val from = if (before.getOrElse(i) { false }) 1f else 0f
            val to = if (isRead) 1f else 0f
            val away = i - mark
            val bright = if (shown.isEmpty()) 0f else exp(-away * away * 2f)
            val swell = exp(-away * away / 14f) * lift
            val rest = if (i % 10 == 0 || i == target.lastIndex) 16.dp.toPx() else 9.dp.toPx()
            val calm = rest + (16.dp.toPx() - rest) * bright
            val height = calm + (34.dp.toPx() - calm) * swell
            val color = lerp(AlmanacColors.UnreadLine, AlmanacColors.Gold, from + (to - from) * fade.value)
            drawRoundRect(
                color = lerp(color, AlmanacColors.Text, bright),
                topLeft = Offset(i * gap, bottom - height),
                size = Size(width, height),
                cornerRadius = CornerRadius(width / 2),
            )
        }
    }
}
