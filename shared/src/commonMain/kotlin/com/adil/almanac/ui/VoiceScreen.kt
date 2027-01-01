package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.back
import almanac.shared.generated.resources.cancel
import almanac.shared.generated.resources.model_amount
import almanac.shared.generated.resources.model_checking
import almanac.shared.generated.resources.model_checking_note
import almanac.shared.generated.resources.model_delete_sure
import almanac.shared.generated.resources.model_percent
import almanac.shared.generated.resources.model_ready
import almanac.shared.generated.resources.model_remove
import almanac.shared.generated.resources.model_stopped
import almanac.shared.generated.resources.model_waiting
import almanac.shared.generated.resources.model_wifi
import almanac.shared.generated.resources.voice_download
import almanac.shared.generated.resources.voice_intro
import almanac.shared.generated.resources.voice_name
import almanac.shared.generated.resources.voice_no_space
import almanac.shared.generated.resources.voice_no_work
import almanac.shared.generated.resources.voice_ready_intro
import almanac.shared.generated.resources.voice_title
import almanac.shared.generated.resources.voice_too_slow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.adil.almanac.audio.NaturalVoice
import com.adil.almanac.audio.VoiceProblem
import com.adil.almanac.audio.VoiceState
import com.adil.almanac.audio.VoiceStep
import org.jetbrains.compose.resources.stringResource

/** Downloading and removing the natural voice. Built like [ModelScreen], with nothing to choose. */
@Composable
fun VoiceScreen(voice: NaturalVoice, state: VoiceState, onBack: () -> Unit) {
    val step = state.step
    val latest by rememberUpdatedState(step)
    val arrived = voice.arrived.collectAsStateWithLifecycle()
    val total = voice.bytes
    BoxWithConstraints(Modifier.safeDrawingPadding()) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
            Arrangement.SpaceBetween,
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                GlyphButton(
                    Glyph.Back, stringResource(Res.string.back), onBack,
                    Modifier.align(Alignment.Start).offset(x = (-12).dp),
                )
                BasicText(
                    stringResource(Res.string.voice_title),
                    Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp).semantics { heading() },
                    style = type.title,
                )
                Fading(step == VoiceStep.Ready, Modifier.fillMaxWidth().heightIn(min = 72.dp), Alignment.TopStart) { ready ->
                    BasicText(
                        stringResource(if (ready) Res.string.voice_ready_intro else Res.string.voice_intro),
                        style = type.summary,
                        color = { AlmanacColors.Summary },
                    )
                }
                OneLine(
                    progress = {
                        when (latest) {
                            VoiceStep.None -> 0f
                            VoiceStep.Download -> arrived.value.toFloat() / total
                            else -> 1f
                        }
                    },
                    Modifier.padding(top = 16.dp, bottom = 20.dp).width(250.dp),
                    busy = step == VoiceStep.Check,
                )
                Fading(step, Modifier.fillMaxWidth(), Alignment.TopCenter) { at ->
                    when (at) {
                        VoiceStep.None -> Spacer(Modifier.fillMaxWidth())
                        VoiceStep.Download -> {
                            val percent by remember { derivedStateOf { (arrived.value * 100 / total).toInt().coerceIn(0, 100) } }
                            val amount by remember { derivedStateOf { sizeOf(arrived.value, like = total) } }
                            Status(
                                stringResource(Res.string.model_percent, percent),
                                if (state.waiting) stringResource(Res.string.model_waiting)
                                else stringResource(Res.string.model_amount, amount, sizeOf(total)),
                            )
                        }
                        VoiceStep.Check -> Status(
                            stringResource(Res.string.model_checking), stringResource(Res.string.model_checking_note),
                        )
                        VoiceStep.Ready -> Status(
                            stringResource(Res.string.model_ready), stringResource(Res.string.voice_name, sizeOf(total)),
                        )
                    }
                }
            }
            // Downloading and checking share one Cancel button, which stays where it is.
            Fading(
                if (step == VoiceStep.Check) VoiceStep.Download else step,
                Modifier.fillMaxWidth().padding(top = 24.dp), Alignment.BottomCenter,
            ) { at ->
                Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                    when (at) {
                        VoiceStep.None -> {
                            GoldButton(stringResource(Res.string.voice_download, sizeOf(total)), onClick = voice::download)
                            val problem = state.problem
                            BasicText(
                                stringResource(
                                    when (problem) {
                                        null -> Res.string.model_wifi
                                        VoiceProblem.NoSpace -> Res.string.voice_no_space
                                        VoiceProblem.Stopped -> Res.string.model_stopped
                                        VoiceProblem.DoesNotWork -> Res.string.voice_no_work
                                        VoiceProblem.TooSlow -> Res.string.voice_too_slow
                                    },
                                ),
                                Modifier.semantics { if (problem != null) liveRegion = LiveRegionMode.Polite },
                                style = type.label.copy(textAlign = TextAlign.Center),
                                color = { if (problem == null) AlmanacColors.Small else AlmanacColors.Text },
                            )
                        }
                        VoiceStep.Download, VoiceStep.Check -> CardButton(stringResource(Res.string.cancel), voice::cancel)
                        VoiceStep.Ready -> {
                            var sure by rememberSure()
                            TextButton(
                                if (sure) stringResource(Res.string.model_delete_sure)
                                else stringResource(Res.string.model_remove, sizeOf(total)),
                                gold = false,
                            ) { if (sure) voice.remove() else sure = true }
                        }
                    }
                }
            }
        }
    }
}
