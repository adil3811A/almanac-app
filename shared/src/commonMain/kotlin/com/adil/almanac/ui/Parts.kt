package com.adil.almanac.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The design's icons, drawn on a square of [box] units. Without a [stroke] they are filled. */
enum class Glyph(val box: Float, val stroke: Float, data: String) {
    Settings(22f, 1.7f, "M3 7h8M17 7h2M3 15h2M11 15h8M11.4 7a2.6 2.6 0 1 0 5.2 0a2.6 2.6 0 1 0 -5.2 0M5.4 15a2.6 2.6 0 1 0 5.2 0a2.6 2.6 0 1 0 -5.2 0"),
    Down(20f, 1.6f, "M5 8l5 5 5-5"),
    Back(20f, 1.6f, "M12 5l-5 5 5 5"),
    Forward(20f, 1.6f, "M8 5l5 5-5 5"),
    Out(18f, 1.6f, "M5 13l8-8M6.5 5H13v6.5"),
    Search(20f, 1.6f, "M3.5 9a5.5 5.5 0 1 0 11 0a5.5 5.5 0 1 0 -11 0M13.2 13.2L17 17"),
    Clear(20f, 1.6f, "M5 5l10 10M15 5L5 15"),
    Bars(22f, 1.8f, "M3 14v4M7 9v9M11 4v9M15 9v9M19 14v4"),
    /** The logo in two colours: the bars at the sides, and the tall one in the middle. */
    SideBars(22f, 1.8f, "M3 14v4M7 9v9M15 9v9M19 14v4"),
    MiddleBar(22f, 1.8f, "M11 4v14"),
    /** Round arrows, open in the middle for the number of seconds. */
    JumpBack(24f, 1.7f, "M12 4.5a8 8 0 1 1 -8 8M15 1.5l-3 3 3 3"),
    JumpForward(24f, 1.7f, "M12 4.5a8 8 0 1 0 8 8M9 1.5l3 3-3 3"),
    Next(20f, 0f, "M4 4l9 6-9 6zM14 4h2v12h-2z");

    val path = PathParser().parsePathString(data).toPath()
}

@Composable
fun GlyphIcon(glyph: Glyph, size: Dp, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        scale(this.size.width / glyph.box, Offset.Zero) {
            val style = if (glyph.stroke == 0f) Fill else Stroke(glyph.stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawPath(glyph.path, color, style = style)
        }
    }
}

@Composable
fun GlyphButton(
    glyph: Glyph,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    color: Color = AlmanacColors.Text,
    fill: Color = Color.Transparent,
) {
    Box(
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(fill)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        Alignment.Center,
    ) { GlyphIcon(glyph, size, color) }
}

@Composable
fun GoldButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(CircleShape)
            .background(AlmanacColors.Gold)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        Alignment.Center,
    ) { BasicText(label, style = type.button, color = { AlmanacColors.Background }) }
}

@Composable
fun QuietButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        Alignment.Center,
    ) { BasicText(label, style = type.choice, color = { AlmanacColors.Soft }) }
}
