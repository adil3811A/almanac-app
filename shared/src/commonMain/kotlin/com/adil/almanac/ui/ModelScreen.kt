package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.back
import almanac.shared.generated.resources.cancel
import almanac.shared.generated.resources.model_amount
import almanac.shared.generated.resources.model_best
import almanac.shared.generated.resources.model_change
import almanac.shared.generated.resources.model_checking
import almanac.shared.generated.resources.model_checking_note
import almanac.shared.generated.resources.model_delete
import almanac.shared.generated.resources.model_delete_sure
import almanac.shared.generated.resources.model_download
import almanac.shared.generated.resources.model_here
import almanac.shared.generated.resources.model_import
import almanac.shared.generated.resources.model_imported
import almanac.shared.generated.resources.model_intro
import almanac.shared.generated.resources.model_keep
import almanac.shared.generated.resources.model_no_space
import almanac.shared.generated.resources.model_no_work
import almanac.shared.generated.resources.model_percent
import almanac.shared.generated.resources.model_ready
import almanac.shared.generated.resources.model_ready_intro
import almanac.shared.generated.resources.model_ready_note
import almanac.shared.generated.resources.model_remove
import almanac.shared.generated.resources.model_stopped
import almanac.shared.generated.resources.model_use
import almanac.shared.generated.resources.model_waiting
import almanac.shared.generated.resources.model_wifi
import almanac.shared.generated.resources.model_wrong_file
import almanac.shared.generated.resources.summaries_title
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.adil.almanac.model.Model
import com.adil.almanac.model.ModelState
import com.adil.almanac.model.Problem
import com.adil.almanac.model.Summaries
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private enum class ModelStep { Choose, Download, Check, Ready }

/** Choosing, downloading and removing the model that writes summaries. The drawing never changes its place. */
@Composable
fun ModelScreen(summaries: Summaries, state: ModelState, onBack: () -> Unit) {
    val models = state.models
    // The reader looks at the choices again, although a model is installed.
    var choosing by rememberSaveable { mutableStateOf(false) }
    var picked by rememberSaveable {
        mutableStateOf<String?>(null)
    }
    val pick = models.find { it.id == picked } ?: state.inUse ?: models.find { it.best } ?: models.firstOrNull()
    LaunchedEffect(state.coming) {
        if (state.coming != null) {
            choosing = false
            picked = null
        }
    }
    // The reason stands beside the choices, so that is where a failure leads.
    LaunchedEffect(state.problem) { if (state.problem != null) choosing = true }
    val step = when {
        state.coming != null -> if (state.checking) ModelStep.Check else ModelStep.Download
        state.inUse != null && !choosing -> ModelStep.Ready
        else -> ModelStep.Choose
    }
    // The last one stays readable while its words fade out.
    var shown by remember { mutableStateOf(state.coming ?: state.inUse) }
    (state.coming ?: state.inUse)?.let { if (it != shown) shown = it }
    val arrived = summaries.arrived.collectAsStateWithLifecycle()
    val latest by rememberUpdatedState(step)
    val total by rememberUpdatedState(state.coming?.bytes ?: 0L)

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
                    stringResource(Res.string.summaries_title),
                    Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp).semantics { heading() },
                    style = type.title,
                )
                Fading(step == ModelStep.Ready, Modifier.fillMaxWidth().heightIn(min = 72.dp), Alignment.TopStart) { ready ->
                    BasicText(
                        stringResource(if (ready) Res.string.model_ready_intro else Res.string.model_intro),
                        style = type.summary,
                        color = { AlmanacColors.Summary },
                    )
                }
                OneLine(
                    progress = {
                        when (latest) {
                            ModelStep.Choose -> 0f
                            ModelStep.Download -> if (total > 0) arrived.value.toFloat() / total else 0f
                            else -> 1f
                        }
                    },
                    Modifier.padding(top = 16.dp, bottom = 20.dp).width(250.dp),
                    busy = step == ModelStep.Check,
                )
                Fading(step, Modifier.fillMaxWidth(), Alignment.TopCenter) { at ->
                    when (at) {
                        ModelStep.Choose -> Column(Modifier.selectableGroup(), Arrangement.spacedBy(10.dp)) {
                            models.forEach { model ->
                                key(model.id) {
                                    ModelCard(
                                        model, model.id == pick?.id, noneHere = state.inUse == null,
                                        onPick = { picked = model.id }, onRemove = { summaries.remove(model) },
                                    )
                                }
                            }
                        }
                        ModelStep.Download -> {
                            val percent by remember {
                                derivedStateOf { if (total > 0) (arrived.value * 100 / total).toInt().coerceIn(0, 100) else 0 }
                            }
                            // Written again only when the words change.
                            val amount by remember { derivedStateOf { sizeOf(arrived.value, like = total) } }
                            Status(
                                stringResource(Res.string.model_percent, percent),
                                if (state.waiting) stringResource(Res.string.model_waiting)
                                else stringResource(Res.string.model_amount, amount, sizeOf(shown?.bytes ?: 0)),
                            )
                        }
                        ModelStep.Check -> Status(
                            stringResource(Res.string.model_checking), stringResource(Res.string.model_checking_note),
                        )
                        ModelStep.Ready -> shown?.let {
                            Status(
                                stringResource(Res.string.model_ready),
                                stringResource(Res.string.model_ready_note, it.name, sizeOf(it.bytes)),
                            )
                        }
                    }
                }
            }
            // Downloading and checking share one Cancel button, which stays where it is.
            Fading(
                if (step == ModelStep.Check) ModelStep.Download else step,
                Modifier.fillMaxWidth().padding(top = 24.dp), Alignment.BottomCenter,
            ) { at ->
                Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                    when (at) {
                        ModelStep.Choose -> {
                            if (pick != null) {
                                val kept = pick.id == state.inUse?.id
                                GoldButton(
                                    when {
                                        kept -> stringResource(Res.string.model_keep, pick.name)
                                        pick.here -> stringResource(Res.string.model_use, pick.name)
                                        else -> stringResource(Res.string.model_download, pick.name, sizeOf(pick.bytes))
                                    },
                                    onClick = {
                                        if (pick.here) choosing = false
                                        if (pick.here) summaries.use(pick) else summaries.download(pick)
                                    },
                                )
                            }
                            TextButton(stringResource(Res.string.model_import), gold = true, summaries::import)
                            val problem = state.problem
                            BasicText(
                                stringResource(
                                    when (problem) {
                                        null -> Res.string.model_wifi
                                        Problem.NoSpace -> Res.string.model_no_space
                                        Problem.Stopped -> Res.string.model_stopped
                                        Problem.WrongFile -> Res.string.model_wrong_file
                                        Problem.DoesNotWork -> Res.string.model_no_work
                                    },
                                ),
                                Modifier.semantics { if (problem != null) liveRegion = LiveRegionMode.Polite },
                                style = type.label.copy(textAlign = TextAlign.Center),
                                color = { if (problem == null) AlmanacColors.Small else AlmanacColors.Text },
                            )
                        }
                        ModelStep.Download, ModelStep.Check -> CardButton(stringResource(Res.string.cancel), summaries::cancel)
                        ModelStep.Ready -> {
                            CardButton(stringResource(Res.string.model_change)) {
                                picked = state.inUse?.id
                                choosing = true
                            }
                            var sure by rememberSure()
                            TextButton(
                                if (sure) stringResource(Res.string.model_delete_sure)
                                else stringResource(Res.string.model_remove, sizeOf(shown?.bytes ?: 0)),
                                gold = false,
                            ) {
                                if (sure) state.inUse?.let(summaries::remove) else sure = true
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Swaps its content with a crossfade. */
@Composable
internal fun <T> Fading(target: T, modifier: Modifier, place: Alignment, content: @Composable (T) -> Unit) =
    AnimatedContent(
        target,
        modifier,
        transitionSpec = { fadeIn(almanacTween(delay = 90)) togetherWith fadeOut(almanacTween(200)) using null },
        contentAlignment = place,
    ) { content(it) }

@Composable
private fun ModelCard(model: Model, on: Boolean, noneHere: Boolean, onPick: () -> Unit, onRemove: () -> Unit) {
    val at = animateFloatAsState(if (on) 1f else 0f, almanacTween(320))
    val back = animateColorAsState(if (on) AlmanacColors.SelectedTopic else AlmanacColors.Card, almanacTween(320))
    val mark = animateColorAsState(if (on) AlmanacColors.Gold else AlmanacColors.Rank, almanacTween(320))
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .clip(RoundedCornerShape(18.dp))
            .drawBehind {
                drawRect(back.value)
                val ring = 1.5.dp.toPx()
                drawRoundRect(
                    AlmanacColors.Gold, Offset(ring / 2, ring / 2), Size(size.width - ring, size.height - ring),
                    CornerRadius(18.dp.toPx() - ring / 2), Stroke(ring), alpha = at.value,
                )
            }
            .selectable(on, role = Role.RadioButton, onClick = onPick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(20.dp).drawBehind {
                val ring = (1.5f + 4.5f * at.value).dp.toPx()
                drawCircle(mark.value, (size.width - ring) / 2, style = Stroke(ring))
            },
        )
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                BasicText(
                    model.name, Modifier.weight(1f), style = type.setting.copy(fontWeight = FontWeight.Medium),
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                BasicText(sizeOf(model.bytes), style = type.label, color = { AlmanacColors.Soft })
            }
            val note = model.note.ifEmpty { stringResource(Res.string.model_imported) }
            val tag = when {
                model.here -> stringResource(Res.string.model_here)
                noneHere && model.best -> stringResource(Res.string.model_best)
                else -> ""
            }
            BasicText(
                buildAnnotatedString {
                    append(note)
                    withStyle(SpanStyle(AlmanacColors.Gold)) { append(tag) }
                },
                Modifier.padding(top = 2.dp),
                style = type.label.copy(color = AlmanacColors.Soft),
            )
            if (model.here) Remove(onRemove)
        }
    }
}

@Composable
internal fun Status(big: String, small: String) = Column(Modifier.fillMaxWidth()) {
    BasicText(
        big,
        Modifier.fillMaxWidth(),
        style = type.title.copy(
            fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.01).em,
            textAlign = TextAlign.Center, fontFeatureSettings = "lnum, tnum",
        ),
    )
    BasicText(
        small,
        Modifier.fillMaxWidth().padding(top = 6.dp),
        style = type.label.copy(textAlign = TextAlign.Center, fontFeatureSettings = "tnum"),
        color = { AlmanacColors.Small },
    )
}

@Composable
internal fun CardButton(label: String, onClick: () -> Unit) = Box(
    Modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .clip(CircleShape)
        .background(AlmanacColors.Card)
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 24.dp, vertical = 12.dp),
    Alignment.Center,
) { BasicText(label, style = type.choice.copy(textAlign = TextAlign.Center)) }

@Composable
internal fun TextButton(label: String, gold: Boolean, onClick: () -> Unit) = Box(
    Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .clip(CircleShape)
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 24.dp, vertical = 8.dp),
    Alignment.Center,
) {
    BasicText(
        label, style = type.choice.copy(textAlign = TextAlign.Center),
        color = { if (gold) AlmanacColors.Gold else AlmanacColors.Soft },
    )
}

/** Whether the reader has tapped Remove once. Gigabytes only go with a second tap, within 4 seconds. */
@Composable
internal fun rememberSure(): MutableState<Boolean> {
    val sure = remember { mutableStateOf(false) }
    LaunchedEffect(sure.value) {
        if (!sure.value) return@LaunchedEffect
        delay(4000)
        sure.value = false
    }
    return sure
}

@Composable
private fun Remove(onRemove: () -> Unit) {
    var sure by rememberSure()
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button) { if (sure) onRemove() else sure = true },
        Alignment.CenterStart,
    ) {
        BasicText(
            stringResource(if (sure) Res.string.model_delete_sure else Res.string.model_delete),
            style = type.topic, color = { AlmanacColors.Gold },
        )
    }
}

/** "487 MB" or "2.5 GB". With [like], a part of it: "0.9" of 2.5 GB, or "185" of 487 MB. */
internal fun sizeOf(bytes: Long, like: Long? = null): String {
    val whole = like ?: bytes
    val number = if (whole >= 1_000_000_000) {
        val tenths = (bytes + 50_000_000) / 100_000_000
        "${tenths / 10}.${tenths % 10}"
    } else "${(bytes + 500_000) / 1_000_000}"
    return if (like != null) number else number + if (whole >= 1_000_000_000) " GB" else " MB"
}
