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
 * The headline between the card and the full story. The two wrap differently. Words on lines that
 * begin alike glide to their new place. The others fade out, and only then fade in where they belong,
 * so no word is ever doubled or crosses another.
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
                        glides = start.sameLineAs(end, at),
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
                // The headline's corner moves for all words alike. Gliding words also spread along their line.
                val corner = lerp(origin, goal, p)
                val leaving = 1f - ramp(p, 0f, 0.3f)
                val arriving = ramp(p, 0.4f, 0.8f)
                for (word in words) {
                    if (!word.glides) {
                        if (leaving > 0f) draw(word.small, corner + word.from * (scale * growth), scale * growth, leaving)
                        if (arriving > 0f) draw(word.large, corner + word.to * scale, scale, arriving)
                        continue
                    }
                    val at = corner + lerp(word.from, word.to, p)
                    if (fine < 1f) draw(word.small, at, scale * growth, 1f - fine * fine)
                    if (fine > 0f) draw(word.large, at, scale, fine)
                }
            }
        },
    )
}

private class Word(
    val small: TextLayoutResult,
    val large: TextLayoutResult,
    val from: Offset,
    val to: Offset,
    val glides: Boolean,
)

private fun TextLayoutResult.baselineAt(index: Int) =
    Offset(getHorizontalPosition(index, usePrimaryDirection = true), getLineBaseline(getLineForOffset(index)))

/** True when the line holding this word is the same one, with the same first word, in both. */
private fun TextLayoutResult.sameLineAs(other: TextLayoutResult, index: Int): Boolean {
    val line = getLineForOffset(index)
    return line == other.getLineForOffset(index) && getLineStart(line) == other.getLineStart(line)
}

private fun DrawScope.draw(text: TextLayoutResult, baseline: Offset, scale: Float, alpha: Float) = withTransform({
    translate(baseline.x, baseline.y)
    scale(scale, scale, Offset.Zero)
}) { drawText(text, topLeft = Offset(0f, -text.firstBaseline), alpha = alpha) }

/** The parts of a headline that never break across lines, each with its place in the text. */
internal fun pieces(text: String): List<Pair<Int, String>> =
    Regex("[^\\s\\-\u2013\u2014/]*[\\-\u2013\u2014/]+|[^\\s\\-\u2013\u2014/]+").findAll(text).map { it.range.first to it.value }.toList()
