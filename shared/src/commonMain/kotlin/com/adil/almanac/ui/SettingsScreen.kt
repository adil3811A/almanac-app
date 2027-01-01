package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.alerts
import almanac.shared.generated.resources.alerts_note
import almanac.shared.generated.resources.and_more
import almanac.shared.generated.resources.back
import almanac.shared.generated.resources.how_note
import almanac.shared.generated.resources.how_title
import almanac.shared.generated.resources.interests
import almanac.shared.generated.resources.none_yet
import almanac.shared.generated.resources.privacy_note
import almanac.shared.generated.resources.privacy_policy
import almanac.shared.generated.resources.settings
import almanac.shared.generated.resources.show_stats
import almanac.shared.generated.resources.stories_a_day
import almanac.shared.generated.resources.summaries_coming
import almanac.shared.generated.resources.summaries_off
import almanac.shared.generated.resources.summaries_on
import almanac.shared.generated.resources.summaries_title
import almanac.shared.generated.resources.version
import almanac.shared.generated.resources.voice_coming
import almanac.shared.generated.resources.voice_title
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.adil.almanac.data.Settings
import com.adil.almanac.data.inPickerOrder
import com.adil.almanac.audio.VoiceState
import com.adil.almanac.audio.VoiceStep
import com.adil.almanac.model.ModelState
import org.jetbrains.compose.resources.stringResource

private const val PRIVACY_POLICY = "https://sites.google.com/view/almanacprivecypolicy/home"

/**
 * @param models null where summaries can't be written.
 * @param voice null where there is no natural voice.
 */
@Composable
fun SettingsScreen(
    settings: Settings,
    version: String,
    onVersion: (() -> Unit)?,
    onAlerts: (Boolean) -> Unit,
    onCount: (Int) -> Unit,
    onInterests: () -> Unit,
    models: ModelState?,
    onModels: () -> Unit,
    voice: VoiceState?,
    onVoice: () -> Unit,
    onHow: () -> Unit,
    onBack: () -> Unit,
) {
    var blocked by remember { mutableStateOf(false) }
    val permission = rememberAlertPermission { allowed, canAskAgain ->
        // The wish is kept, so the switch is on when the reader comes back from the phone's settings.
        onAlerts(allowed || !canAskAgain)
        blocked = !allowed && !canAskAgain
    }
    LaunchedEffect(blocked) {
        // Android won't show its box any more. Only the phone's settings can help.
        if (blocked) permission.openPhoneSettings()
        blocked = false
    }
    val alertsOn = settings.alerts && permission.allowed
    // Follows the finger. The list is only rebuilt when it lets go.
    var count by remember(settings.count) { mutableIntStateOf(settings.count) }

    BoxWithConstraints(Modifier.safeDrawingPadding()) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
            Arrangement.SpaceBetween,
        ) {
            Column {
                GlyphButton(Glyph.Back, stringResource(Res.string.back), onBack, Modifier.offset(x = (-12).dp))
                BasicText(
                    stringResource(Res.string.settings),
                    Modifier.padding(top = 12.dp, bottom = 20.dp).semantics { heading() },
                    style = type.date,
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .toggleable(alertsOn, role = Role.Switch) { on ->
                            when {
                                !on -> onAlerts(false)
                                permission.allowed -> onAlerts(true)
                                else -> permission.ask()
                            }
                        }
                        .padding(vertical = 18.dp),
                    Arrangement.spacedBy(20.dp),
                    Alignment.CenterVertically,
                ) {
                    Labels(stringResource(Res.string.alerts), stringResource(Res.string.alerts_note), Modifier.weight(1f))
                    Switch(alertsOn)
                }
                Line()
                Row(
                    Modifier.fillMaxWidth().padding(top = 18.dp),
                    Arrangement.SpaceBetween,
                    Alignment.CenterVertically,
                ) {
                    BasicText(stringResource(Res.string.stories_a_day), Modifier.weight(1f), style = type.setting)
                    RollingNumber(count, 30.dp, atEnd = true)
                }
                StoriesSlider(count, { count = it }, onCount, Modifier.padding(bottom = 14.dp))
                Line()
                Way(stringResource(Res.string.interests), summary(settings.interests), onInterests)
                Line()
                if (models != null) {
                    val note = when {
                        models.coming != null -> Res.string.summaries_coming
                        models.inUse != null -> Res.string.summaries_on
                        else -> Res.string.summaries_off
                    }
                    Way(stringResource(Res.string.summaries_title), stringResource(note), onModels)
                    Line()
                }
                if (voice != null) {
                    val note = when (voice.step) {
                        VoiceStep.None -> Res.string.summaries_off
                        VoiceStep.Ready -> Res.string.summaries_on
                        else -> Res.string.voice_coming
                    }
                    Way(stringResource(Res.string.voice_title), stringResource(note), onVoice)
                    Line()
                }
                Way(stringResource(Res.string.how_title), stringResource(Res.string.how_note), onHow)
            }
            Column {
                BasicText(
                    stringResource(Res.string.privacy_note),
                    Modifier.padding(top = 32.dp),
                    style = type.note,
                    color = { AlmanacColors.Small },
                )
                val browser = LocalUriHandler.current
                Box(
                    Modifier
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button) { runCatching { browser.openUri(PRIVACY_POLICY) } },
                    Alignment.CenterStart,
                ) {
                    BasicText(stringResource(Res.string.privacy_policy), style = type.note, color = { AlmanacColors.Gold })
                }
                BasicText(
                    stringResource(Res.string.version, version),
                    Modifier
                        .clickable(
                            enabled = onVersion != null,
                            onClickLabel = stringResource(Res.string.show_stats),
                            onClick = { onVersion?.invoke() },
                        )
                        .padding(vertical = 14.dp),
                    style = type.note,
                    color = { AlmanacColors.Small },
                )
            }
        }
    }
}

@Composable
private fun summary(interests: Set<String>): String {
    val names = inPickerOrder(interests)
    val first = names.take(3).joinToString(", ")
    return when {
        names.isEmpty() -> stringResource(Res.string.none_yet)
        names.size > 3 -> stringResource(Res.string.and_more, first, names.size - 3)
        else -> first
    }
}

/** Leads to another screen. */
@Composable
private fun Way(name: String, note: String, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(vertical = 18.dp),
    Arrangement.spacedBy(16.dp),
    Alignment.CenterVertically,
) {
    Labels(name, note, Modifier.weight(1f))
    GlyphIcon(Glyph.Forward, 20.dp, AlmanacColors.Small)
}

@Composable
private fun Labels(name: String, note: String, modifier: Modifier) = Column(modifier) {
    BasicText(name, style = type.setting)
    BasicText(note, Modifier.padding(top = 2.dp), style = type.note, color = { AlmanacColors.Small })
}

@Composable
private fun Line() = Spacer(Modifier.fillMaxWidth().height(1.dp).background(AlmanacColors.SelectedTopic))

@Composable
private fun Switch(on: Boolean) {
    val at = animateFloatAsState(if (on) 1f else 0f, almanacTween(260))
    val track = animateColorAsState(if (on) AlmanacColors.Gold else AlmanacColors.SwitchOff, almanacTween(260))
    val knob = animateColorAsState(if (on) AlmanacColors.Background else AlmanacColors.Soft, almanacTween(260))
    Box(
        Modifier.size(56.dp, 32.dp).drawBehind {
            drawRoundRect(track.value, cornerRadius = CornerRadius(size.height / 2))
            drawCircle(knob.value, 12.dp.toPx(), Offset((16 + 24 * at.value).dp.toPx(), size.height / 2))
        },
    )
}
