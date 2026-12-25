package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.stories_a_day
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.adil.almanac.data.MAX_STORIES
import com.adil.almanac.data.MIN_STORIES
import com.adil.almanac.data.STORIES_STEP
import kotlin.math.abs
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

private const val ROLL_MS = 520

/**
 * A number from 0 to 99. Each place is a column of digits that slides to the new one. The ten digits
 * are laid out once, so rolling only moves finished drawings. For black backgrounds.
 *
 * @param atEnd keeps the last digit against the right edge instead of centring.
 */
@Composable
fun RollingNumber(value: Int, size: Dp, modifier: Modifier = Modifier, atEnd: Boolean = false) {
    val measurer = rememberTextMeasurer(cacheSize = 10)
    // Sized in dp: it is a picture of the number, and TalkBack reads it from the slider.
    val style = type.number.copy(fontSize = with(LocalDensity.current) { size.toSp() })
    val digits = remember(measurer, style) { List(10) { measurer.measure(it.toString(), style) } }
    val tens = animateFloatAsState((value / 10).toFloat(), almanacTween(ROLL_MS))
    val ones = animateFloatAsState((value % 10).toFloat(), almanacTween(ROLL_MS))
    val tensShown = animateFloatAsState(if (value > 9) 1f else 0f, almanacTween(ROLL_MS))

    Canvas(modifier.size(size * 1.2f, size * 1.2f)) {
        val cell = this.size.width / 2
        val tensWidth = cell * tensShown.value
        val left = (this.size.width - cell - tensWidth) * if (atEnd) 1f else 0.5f
        if (tensWidth > 0f) column(digits, tens.value, left, tensWidth, cell, tensShown.value)
        column(digits, ones.value, left + tensWidth, cell, cell, 1f)
        // Soft edges: digits melt into the background instead of being cut.
        val edge = this.size.height * 0.09f
        drawRect(
            Brush.verticalGradient(listOf(AlmanacColors.Background, Color.Transparent), 0f, edge),
            size = Size(this.size.width, edge),
        )
        drawRect(
            Brush.verticalGradient(
                listOf(Color.Transparent, AlmanacColors.Background), this.size.height - edge, this.size.height,
            ),
            topLeft = Offset(0f, this.size.height - edge),
            size = Size(this.size.width, edge),
        )
    }
}

private fun DrawScope.column(
    digits: List<TextLayoutResult>, at: Float, left: Float, width: Float, cell: Float, alpha: Float,
) = clipRect(left, 0f, left + width, size.height) {
    val first = at.toInt()
    for (digit in first..first + 1) {
        val text = digits.getOrNull(digit) ?: continue
        val y = (digit - at) * size.height + (size.height - text.size.height) / 2
        drawText(text, topLeft = Offset(left + (cell - text.size.width) / 2, y), alpha = alpha)
    }
}

/**
 * Fifty bars, gold up to the chosen number. The tall bar rolls through the others to its new place.
 *
 * @param onChange called on every step while the finger moves. @param onDone called when it lets go.
 */
@Composable
fun StoriesSlider(count: Int, onChange: (Int) -> Unit, onDone: (Int) -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(Res.string.stories_a_day)
    val haptics = LocalHapticFeedback.current
    val now by rememberUpdatedState(count)
    val change by rememberUpdatedState(onChange)
    val done by rememberUpdatedState(onDone)
    val mark = animateFloatAsState(count.toFloat(), almanacTween(200))

    fun move(to: Int) {
        if (to == now) return
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        change(to)
    }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(64.dp)
            .semantics {
                contentDescription = label
                stateDescription = count.toString()
                progressBarRangeInfo = ProgressBarRangeInfo(
                    count.toFloat(),
                    MIN_STORIES.toFloat()..MAX_STORIES.toFloat(),
                    (MAX_STORIES - MIN_STORIES) / STORIES_STEP - 1,
                )
                setProgress {
                    val to = nearestStep(it)
                    change(to)
                    done(to)
                    true
                }
            }
            .pointerInput(Unit) {
                detectTapGestures {
                    val to = nearestStep(it.x / size.width * MAX_STORIES)
                    move(to)
                    done(to)
                }
            }
            .pointerInput(Unit) {
                var last = 0
                detectHorizontalDragGestures(
                    onDragStart = { last = now },
                    onDragEnd = { done(last) },
                    onDragCancel = { done(last) },
                ) { finger, _ ->
                    finger.consume()
                    last = nearestStep(finger.position.x / size.width * MAX_STORIES)
                    move(last)
                }
            },
    ) {
        val width = 3.dp.toPx()
        val gap = (size.width - width) / (MAX_STORIES - 1)
        for (bar in 1..MAX_STORIES) {
            val gold = (mark.value - bar + 1f).coerceIn(0f, 1f)
            val peak = (1f - abs(mark.value - bar)).coerceAtLeast(0f)
            val rest = 16f + 12f * gold
            val height = (rest + (52f - rest) * peak).dp.toPx()
            drawRoundRect(
                lerp(AlmanacColors.EmptyBar, AlmanacColors.Gold, gold),
                Offset((bar - 1) * gap, (size.height - height) / 2),
                Size(width, height),
                CornerRadius(width / 2),
            )
        }
    }
}

fun nearestStep(at: Float): Int =
    ((at / STORIES_STEP).roundToInt() * STORIES_STEP).coerceIn(MIN_STORIES, MAX_STORIES)
