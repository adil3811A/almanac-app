package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.audio_slider
import almanac.shared.generated.resources.cant_play
import almanac.shared.generated.resources.jump_back
import almanac.shared.generated.resources.jump_forward
import almanac.shared.generated.resources.next_story
import almanac.shared.generated.resources.now_playing
import almanac.shared.generated.resources.pause
import almanac.shared.generated.resources.resume
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adil.almanac.audio.Heard
import com.adil.almanac.audio.Listening
import com.adil.almanac.audio.NowPlaying
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** Space the lists leave at their end while the bar is up. */
val PlayerBarSpace = 140.dp

private val BarShape = RoundedCornerShape(22.dp)
private const val PROGRESS_EVERY_MS = 100L
private const val PAUSED_EVERY_MS = 500L
private const val JUMP_MS = 10_000L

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

    var heard by remember { mutableStateOf(Heard()) }
    // Where the finger holds the line. It is only heard from there once the finger lets go.
    var held by remember { mutableStateOf<Heard?>(null) }
    LaunchedEffect(now?.track?.id, now?.playing) {
        // Also while paused, because the lock screen can move it too.
        while (now != null) {
            heard = listening.heard()
            delay(if (now.playing) PROGRESS_EVERY_MS else PAUSED_EVERY_MS)
        }
    }
    LaunchedEffect(now?.track?.id) { held = null }
    val jump = { to: Heard ->
        // Shown at once, before the player answers.
        heard = to
        listening.jump(to.at)
    }
    // Changes once a second, not with every step of the line.
    val time by remember { derivedStateOf { (held ?: heard).let { if (it.length > 0) "${clock(it.at)} / ${clock(it.length)}" else "" } } }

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
        Column(
            Modifier
                .fillMaxWidth()
                .clip(BarShape)
                .background(AlmanacColors.Player)
                // A tap between the buttons must not reach the story underneath.
                .pointerInput(Unit) {}
                .semantics {
                    isTraversalGroup = true
                    contentDescription = label
                }
                .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Row(Modifier.heightIn(min = 60.dp).padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    BasicText(shown.track.title, style = type.playing, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(Modifier.padding(top = 2.dp, end = 8.dp), Arrangement.spacedBy(10.dp)) {
                        BasicText(
                            if (shown.failed) stringResource(Res.string.cant_play) else shown.track.source,
                            Modifier.weight(1f),
                            style = type.small,
                            color = { AlmanacColors.Soft },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!shown.failed) BasicText(
                            time,
                            // The slider says it.
                            Modifier.clearAndSetSemantics {},
                            style = type.small.copy(fontFeatureSettings = "tnum"),
                            color = { AlmanacColors.Soft },
                            maxLines = 1,
                        )
                    }
                }
                PlayPauseButton(
                    shown.playing,
                    stringResource(if (shown.playing) Res.string.pause else Res.string.resume),
                    listening::toggle,
                )
                GlyphButton(Glyph.Next, stringResource(Res.string.next_story), listening::next)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                JumpButton(Glyph.JumpBack, stringResource(Res.string.jump_back)) {
                    listening.heard().let { if (it.length > 0) jump(it.jumpedTo(it.at - JUMP_MS)) }
                }
                AudioSlider(
                    heard = { held ?: heard },
                    held = held != null,
                    time = { time },
                    onHold = { held = it },
                    // Null when the next story began under a still finger. That one isn't moved.
                    onLetGo = { held?.let(jump); held = null },
                    onJump = jump,
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                )
                JumpButton(Glyph.JumpForward, stringResource(Res.string.jump_forward)) {
                    listening.heard().let { if (it.length > 0) jump(it.jumpedTo(it.at + JUMP_MS)) }
                }
            }
        }
    }
}

@Composable
private fun JumpButton(glyph: Glyph, label: String, onClick: () -> Unit) = Box(contentAlignment = Alignment.Center) {
    GlyphButton(glyph, label, onClick, size = 26.dp)
    // Part of the icon, so it doesn't grow with the phone's text size.
    val size = with(LocalDensity.current) { 8.5.dp.toSp() }
    BasicText(
        "10",
        Modifier.clearAndSetSemantics {},
        style = type.button.copy(fontSize = size, lineHeight = size, color = AlmanacColors.Text),
    )
}

/** The line of the story being heard. Tap anywhere on it, or drag. Only drawn again on the way. */
@Composable
private fun AudioSlider(
    heard: () -> Heard,
    held: Boolean,
    time: () -> String,
    onHold: (Heard) -> Unit,
    onLetGo: () -> Unit,
    onJump: (Heard) -> Unit,
    modifier: Modifier,
) {
    val label = stringResource(Res.string.audio_slider)
    val lift = animateFloatAsState(if (held) 1f else 0f, almanacTween(200))
    val hold by rememberUpdatedState(onHold)
    val letGo by rememberUpdatedState(onLetGo)
    val jump by rememberUpdatedState(onJump)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .semantics {
                contentDescription = label
                stateDescription = time()
                progressBarRangeInfo = ProgressBarRangeInfo(heard().share, 0f..1f)
                setProgress { to ->
                    val all = heard()
                    if (all.length > 0) jump(all.jumpedTo((all.length * to).toLong()))
                    all.length > 0
                }
            }
            .pointerInput(Unit) {
                // Null until the length is known.
                fun at(x: Float) = heard().takeIf { it.length > 0 }?.let {
                    val edge = Knob.toPx()
                    val share = ((x - edge) / (size.width - 2 * edge)).coerceIn(0f, 1f)
                    it.jumpedTo((it.length * share).toLong())
                }
                detectSlide(
                    onStart = { at(it.x)?.let(hold) },
                    onMove = { at(it.position.x)?.let(hold) },
                    onEnd = { letGo() },
                    onTap = { at(it.x)?.let(jump) },
                )
            },
    ) {
        val edge = Knob.toPx()
        val thick = (3f + 2f * lift.value).dp.toPx()
        val full = size.width - 2 * edge
        val gold = full * heard().share
        val top = (size.height - thick) / 2
        drawRoundRect(AlmanacColors.EmptyBar, Offset(edge, top), Size(full, thick), CornerRadius(thick / 2))
        drawRoundRect(AlmanacColors.Gold, Offset(edge, top), Size(gold, thick), CornerRadius(thick / 2))
        drawCircle(AlmanacColors.Gold, (5f + 4f * lift.value).dp.toPx(), Offset(edge + gold, size.height / 2))
    }
}

/** The knob at its largest. The line ends this far from the sides, so the knob is never cut off. */
private val Knob = 9.dp

/** Minutes and seconds: 1:07. */
internal fun clock(ms: Long): String = (ms / 1000).let { "${it / 60}:${(it % 60).toString().padStart(2, '0')}" }
