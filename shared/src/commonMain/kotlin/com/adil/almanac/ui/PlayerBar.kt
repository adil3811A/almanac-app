package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.cant_play
import almanac.shared.generated.resources.next_story
import almanac.shared.generated.resources.now_playing
import almanac.shared.generated.resources.pause
import almanac.shared.generated.resources.resume
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adil.almanac.audio.Listening
import com.adil.almanac.audio.NowPlaying
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** Space the lists leave at their end while the bar is up. */
val PlayerBarSpace = 92.dp

private val BarShape = RoundedCornerShape(22.dp)
private const val PROGRESS_EVERY_MS = 100L

/**
 * The story being read aloud. Slides up when listening starts and down when it ends.
 *
 * @param covered from 0 to 1, how far something else has pushed it off the screen.
 */
@Composable
fun PlayerBar(listening: Listening, now: NowPlaying?, modifier: Modifier = Modifier, covered: () -> Float = { 0f }) {
    // Kept while the bar slides away, so it doesn't go empty first.
    var last by remember { mutableStateOf(now) }
    if (now != null && now != last) last = now
    val away = animateFloatAsState(if (now == null) 1f else 0f, almanacTween())
    val shown = last ?: return

    var heard by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(now?.track?.id, now?.playing) {
        heard = if (now == null) heard else listening.progress()
        while (now?.playing == true) {
            heard = listening.progress()
            delay(PROGRESS_EVERY_MS)
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .graphicsLayer {
                val gone = maxOf(away.value, covered())
                translationY = size.height * gone
                alpha = if (gone == 1f) 0f else 1f
            }
            // The list ends behind the bar instead of showing underneath it.
            .drawBehind {
                val top = 30.dp.toPx()
                drawRect(AlmanacColors.Background, Offset(0f, top), Size(size.width, size.height - top))
            }
            .padding(start = 8.dp, end = 8.dp, top = 8.dp)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = 8.dp),
    ) {
        val label = stringResource(Res.string.now_playing)
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .clip(BarShape)
                .background(AlmanacColors.Player)
                .drawWithContent {
                    drawContent()
                    val line = 2.dp.toPx()
                    drawRect(AlmanacColors.Gold, Offset(0f, size.height - line), Size(size.width * heard, line))
                }
                // A tap between the buttons must not reach the story underneath.
                .pointerInput(Unit) {}
                .semantics {
                    isTraversalGroup = true
                    contentDescription = label
                }
                .padding(start = 18.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                BasicText(shown.track.title, style = type.playing, maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicText(
                    if (shown.failed) stringResource(Res.string.cant_play) else shown.track.source,
                    Modifier.padding(top = 2.dp),
                    style = type.small,
                    color = { AlmanacColors.Soft },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            PlayPauseButton(
                shown.playing,
                stringResource(if (shown.playing) Res.string.pause else Res.string.resume),
                listening::toggle,
            )
            GlyphButton(Glyph.Next, stringResource(Res.string.next_story), listening::next)
        }
    }
}
