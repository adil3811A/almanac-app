package com.adil.almanac.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer

/**
 * The headline between the card and the full story. The two wrap differently, so every word glides
 * from its own place in one to its own place in the other. There is only ever one headline to read.
 *
 * The words are laid out once. Each frame only moves and scales them.
 */
@Composable
fun FlyingHeadline(
    progress: () -> Float,
    small: () -> TextLayoutResult?,
    large: () -> TextLayoutResult?,
    from: () -> Offset,
    to: () -> Offset,
) {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val smallStyle = type.headline
    val largeStyle = type.story
    Spacer(
        Modifier.fillMaxSize().drawWithCache {
            val start = small()
            val end = large()
            val growth = largeStyle.fontSize.toPx() / smallStyle.fontSize.toPx()
            val words = if (start == null || end == null) emptyList() else {
                pieces(end.layoutInput.text.text).map { (at, text) ->
                    Word(
                        measurer.measure(text, smallStyle, softWrap = false),
                        measurer.measure(text, largeStyle, softWrap = false),
                        start.baselineAt(at),
                        end.baselineAt(at),
                    )
                }
            }
            onDrawBehind {
                val p = progress()
                if (p >= 1f) return@onDrawBehind
                val scale = 1f / growth + (1f - 1f / growth) * p
                // Newsreader has a finer drawing for large sizes. They trade places early, in the same spot.
                val fine = ramp(p, 0f, 0.3f)
                val origin = from()
                val goal = to()
                for (word in words) {
                    val at = lerp(origin + word.from, goal + word.to, p)
                    if (fine < 1f) draw(word.small, at, scale * growth, 1f - fine * fine)
                    if (fine > 0f) draw(word.large, at, scale, fine)
                }
            }
        },
    )
}

private class Word(val small: TextLayoutResult, val large: TextLayoutResult, val from: Offset, val to: Offset)

private fun TextLayoutResult.baselineAt(index: Int) =
    Offset(getHorizontalPosition(index, usePrimaryDirection = true), getLineBaseline(getLineForOffset(index)))

private fun DrawScope.draw(text: TextLayoutResult, baseline: Offset, scale: Float, alpha: Float) = withTransform({
    translate(baseline.x, baseline.y)
    scale(scale, scale, Offset.Zero)
}) { drawText(text, topLeft = Offset(0f, -text.firstBaseline), alpha = alpha) }

/** The parts of a headline that never break across lines, each with its place in the text. */
internal fun pieces(text: String): List<Pair<Int, String>> =
    Regex("[^\\s\\-\u2013\u2014/]*[\\-\u2013\u2014/]+|[^\\s\\-\u2013\u2014/]+").findAll(text).map { it.range.first to it.value }.toList()
