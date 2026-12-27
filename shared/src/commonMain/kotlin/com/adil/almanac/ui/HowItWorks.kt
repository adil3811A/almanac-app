package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.back
import almanac.shared.generated.resources.how_checks
import almanac.shared.generated.resources.how_checks_text
import almanac.shared.generated.resources.how_choose
import almanac.shared.generated.resources.how_choose_text
import almanac.shared.generated.resources.how_code
import almanac.shared.generated.resources.how_collect
import almanac.shared.generated.resources.how_collect_text
import almanac.shared.generated.resources.how_mistakes
import almanac.shared.generated.resources.how_open
import almanac.shared.generated.resources.how_open_text
import almanac.shared.generated.resources.how_title
import almanac.shared.generated.resources.how_writes
import almanac.shared.generated.resources.how_writes_text
import almanac.shared.generated.resources.maker_link
import almanac.shared.generated.resources.maker_text
import almanac.shared.generated.resources.maker_title
import almanac.shared.generated.resources.tech_check
import almanac.shared.generated.resources.tech_deliver
import almanac.shared.generated.resources.tech_read
import almanac.shared.generated.resources.tech_robots
import almanac.shared.generated.resources.tech_title
import almanac.shared.generated.resources.tech_voice
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource

/** The app's own code. The backend isn't on GitHub yet. */
private const val CODE = "https://github.com/adil3811A/almanac-app"
private const val MAKER = "https://github.com/adil3811A"

private val Steps = listOf(
    Res.string.how_collect to Res.string.how_collect_text,
    Res.string.how_choose to Res.string.how_choose_text,
    Res.string.how_writes to Res.string.how_writes_text,
    Res.string.how_checks to Res.string.how_checks_text,
    Res.string.how_open to Res.string.how_open_text,
)

private val Details = listOf(
    Res.string.tech_read, Res.string.tech_robots, Res.string.tech_check, Res.string.tech_voice, Res.string.tech_deliver,
)

/** Where the news comes from and what AI does. Say only what the backend really does. */
@Composable
fun HowItWorks(onBack: () -> Unit) {
    // The parts rise one after another. One number moves them all, and only while drawing.
    var seen by rememberSaveable { mutableStateOf(false) }
    val arrival = remember { Animatable(if (seen) 1f else 0f) }
    LaunchedEffect(Unit) {
        arrival.animateTo(1f, almanacTween(900))
        seen = true
    }
    fun Modifier.rises(place: Int) = graphicsLayer {
        val p = ramp(arrival.value, place * 0.08f, place * 0.08f + 0.44f)
        alpha = p
        translationY = (1f - p) * 24.dp.toPx()
    }

    Column(
        Modifier
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 32.dp),
    ) {
        GlyphButton(Glyph.Back, stringResource(Res.string.back), onBack, Modifier.offset(x = (-12).dp))
        BasicText(
            stringResource(Res.string.how_title),
            Modifier.padding(top = 12.dp, bottom = 12.dp).semantics { heading() },
            style = type.title,
        )
        Steps.forEachIndexed { i, (name, text) ->
            Row(Modifier.rises(i).padding(top = 20.dp).semantics(mergeDescendants = true) {}) {
                BasicText("${i + 1}", Modifier.width(30.dp), style = type.setting, color = { AlmanacColors.Gold })
                Column {
                    BasicText(stringResource(name), style = type.setting)
                    BasicText(
                        stringResource(text), Modifier.padding(top = 2.dp),
                        style = type.summary, color = { AlmanacColors.Summary },
                    )
                }
            }
        }
        BasicText(
            stringResource(Res.string.how_mistakes),
            Modifier
                .rises(Steps.size)
                .padding(top = 32.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(AlmanacColors.Card)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            style = type.summary,
        )
        Column(Modifier.rises(Steps.size + 1)) {
            BasicText(
                stringResource(Res.string.maker_title),
                Modifier.padding(top = 40.dp, bottom = 10.dp).semantics { heading() },
                style = type.headline,
            )
            BasicText(stringResource(Res.string.maker_text), style = type.summary, color = { AlmanacColors.Summary })
            Link(stringResource(Res.string.maker_link), MAKER)
        }
        Column(Modifier.rises(Steps.size + 2)) {
            BasicText(
                stringResource(Res.string.tech_title),
                Modifier.padding(top = 40.dp, bottom = 4.dp).semantics { heading() },
                style = type.headline,
            )
            Details.forEach {
                BasicText(
                    stringResource(it), Modifier.padding(top = 10.dp),
                    style = type.note, color = { AlmanacColors.Small },
                )
            }
            Link(stringResource(Res.string.how_code), CODE)
        }
    }
}

@Composable
private fun Link(label: String, url: String) {
    val browser = LocalUriHandler.current
    Row(
        Modifier
            .padding(top = 20.dp)
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(AlmanacColors.Card)
            // A phone without a browser must not crash the app.
            .clickable(role = Role.Button) { runCatching { browser.openUri(url) } }
            .padding(horizontal = 20.dp, vertical = 12.dp),
        Arrangement.SpaceBetween,
        Alignment.CenterVertically,
    ) {
        BasicText(label, style = type.choice, color = { AlmanacColors.Gold })
        GlyphIcon(Glyph.Out, 18.dp, AlmanacColors.Gold)
    }
}
