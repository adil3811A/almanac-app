package com.adil.almanac.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/** One line per story, taller every tenth. All drawn in one canvas. A line fades to gold when its story is read. */
@Composable
fun ProgressLines(read: List<Boolean>, modifier: Modifier = Modifier) {
    var before by remember { mutableStateOf(read) }
    var target by remember { mutableStateOf(read) }
    val fade = remember { Animatable(1f) }

    LaunchedEffect(read) {
        if (read == target) return@LaunchedEffect
        before = target
        target = read
        fade.snapTo(0f)
        fade.animateTo(1f, almanacTween())
    }

    Canvas(modifier.fillMaxWidth().height(16.dp)) {
        val width = 2.dp.toPx()
        val gap = if (target.size > 1) (size.width - width) / (target.size - 1) else 0f
        target.forEachIndexed { i, isRead ->
            val from = if (before.getOrElse(i) { false }) 1f else 0f
            val to = if (isRead) 1f else 0f
            val gold = from + (to - from) * fade.value
            val height = if (i % 10 == 0 || i == target.lastIndex) size.height else 9.dp.toPx()
            drawRoundRect(
                color = lerp(AlmanacColors.UnreadLine, AlmanacColors.Gold, gold),
                topLeft = Offset(i * gap, size.height - height),
                size = Size(width, height),
                cornerRadius = CornerRadius(width / 2),
            )
        }
    }
}
