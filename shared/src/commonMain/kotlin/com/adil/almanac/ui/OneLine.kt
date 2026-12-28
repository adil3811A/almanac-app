package com.adil.almanac.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest

private const val WIDTH = 364f
private const val HEIGHT = 320f

/** A phone, lines of text and a star, drawn without lifting the pen. It must stay one single line. */
internal const val ONE_LINE =
    "M6 236 C30 236 34 204 52 206 S62 246 78 240 S84 200 98 206 S106 236 124 232 " +
        "L124 82 Q124 58 148 58 L216 58 Q240 58 240 82 L240 252 Q240 276 216 276 L148 276 Q124 276 124 252 " +
        "C124 240 136 236 150 236 L208 236 C222 236 222 214 208 214 L156 214 C142 214 142 192 156 192 L204 192 " +
        "C232 192 230 134 214 130 Q187 134 182 164 Q177 134 150 130 Q177 126 182 96 Q187 126 214 130 " +
        "C244 136 250 118 268 108 C292 96 288 70 274 76 S266 122 296 122 S318 90 306 86 S294 130 326 130 S346 118 358 118"

/**
 * Real progress, from 0 to 1, as a pen drawing one line. A download reports in steps, so the pen glides
 * from one to the next. It never runs ahead: if the download stops, so does the line.
 *
 * @param busy the finished line glows softly, for work without a known end.
 */
@Composable
fun OneLine(progress: () -> Float, modifier: Modifier = Modifier, busy: Boolean = false) {
    val latest by rememberUpdatedState(progress)
    val drawn = remember { Animatable(progress().coerceIn(0f, 1f)) }
    LaunchedEffect(Unit) {
        snapshotFlow { latest().coerceIn(0f, 1f) }.collectLatest { drawn.animateTo(it, tween(600, easing = LinearEasing)) }
    }
    val moving by remember { derivedStateOf { drawn.value > 0f && drawn.value < 1f } }
    // Only while there is something to show, so a resting line costs nothing.
    val pulse = if (moving || busy) {
        rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse))
    } else null
    Box(
        modifier
            .aspectRatio(WIDTH / HEIGHT)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(latest().coerceIn(0f, 1f), 0f..1f) }
            .drawWithCache {
                val whole = PathParser().parsePathString(ONE_LINE).toPath()
                whole.transform(Matrix().apply { scale(size.width / WIDTH, size.height / HEIGHT) })
                val measure = PathMeasure().apply { setPath(whole, false) }
                val part = Path()
                val faint = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val gold = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                onDrawBehind {
                    val p = drawn.value
                    if (p < 1f) drawPath(whole, AlmanacColors.HeldTopic, style = faint)
                    if (p <= 0f) return@onDrawBehind
                    val end = measure.length * p
                    part.rewind()
                    measure.getSegment(0f, end, part, true)
                    drawPath(part, AlmanacColors.Gold, if (busy && p == 1f) 1f - 0.5f * (pulse?.value ?: 0f) else 1f, gold)
                    // The pen is lifted at the end.
                    if (p < 1f) drawCircle(
                        AlmanacColors.Text,
                        (4.5f + (pulse?.value ?: 0f)).dp.toPx() * (1f - ramp(p, 0.98f, 1f)),
                        measure.getPosition(end),
                    )
                }
            },
    )
}
