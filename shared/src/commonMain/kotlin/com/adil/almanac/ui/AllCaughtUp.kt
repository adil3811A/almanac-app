package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.caught_up
import almanac.shared.generated.resources.next_edition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource

/** The end of the list, once every story has been read. */
@Composable
fun AllCaughtUp(stories: Int, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 96.dp, bottom = 24.dp)) {
        Canvas(Modifier.fillMaxWidth().height(32.dp)) {
            val width = 2.dp.toPx()
            val gap = if (stories > 1) (size.width - width) / (stories - 1) else 0f
            repeat(stories) { i ->
                val height = if (i % 10 == 0 || i == stories - 1) size.height else 18.dp.toPx()
                drawRoundRect(
                    AlmanacColors.Gold,
                    Offset(i * gap, size.height - height),
                    Size(width, height),
                    CornerRadius(width / 2),
                )
            }
        }
        BasicText(
            stringResource(Res.string.caught_up),
            Modifier.padding(top = 32.dp).semantics { heading() },
            style = type.date,
        )
        BasicText(
            stringResource(Res.string.next_edition),
            Modifier.padding(top = 12.dp),
            style = type.summary,
            color = { AlmanacColors.Small },
        )
    }
}
