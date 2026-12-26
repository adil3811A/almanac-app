package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.hanken_grotesk
import almanac.shared.generated.resources.newsreader
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.Font

object AlmanacColors {
    val Background = Color(0xFF000000)
    val Card = Color(0xFF1A1A19)
    val SelectedTopic = Color(0xFF262625)
    val HeldTopic = Color(0xFF3A3A38)
    val Field = Color(0xFF1F1F1E)
    val Player = Color(0xFF2A2A28)
    val SwitchOff = Color(0xFF3A3936)
    val Home = Color(0xFF3A424C)
    val HomeSlot = Color(0xFF333A43)
    val HomeIcon = Color(0xFF5F6975)
    val Text = Color(0xFFECEAE6)
    val Summary = Color(0xFFC9C6C0)
    val Body = Color(0xFFBDBAB4)
    val Soft = Color(0xFFA9A6A0)
    val Read = Color(0xFFA5A29C)
    val Small = Color(0xFF9A9791)
    val Rank = Color(0xFF8C8983)
    val UnreadLine = Color(0xFF454441)
    val EmptyBar = Color(0xFF5A5955)
    val Gold = Color(0xFFCDAE74)
}

/** One easing and one main duration for the whole app. */
val AlmanacEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
const val AlmanacMs = 420

fun <T> almanacTween(ms: Int = AlmanacMs, delay: Int = 0): FiniteAnimationSpec<T> = tween(ms, delay, AlmanacEase)

@Immutable
class AlmanacType(
    val date: TextStyle,
    val headline: TextStyle,
    val rank: TextStyle,
    val summary: TextStyle,
    val topic: TextStyle,
    val label: TextStyle,
    val small: TextStyle,
    val story: TextStyle,
    val opening: TextStyle,
    val body: TextStyle,
    val title: TextStyle,
    val number: TextStyle,
    val widget: TextStyle,
    val setting: TextStyle,
    val text: TextStyle,
    val note: TextStyle,
    val choice: TextStyle,
    val button: TextStyle,
    val alert: TextStyle,
    val playing: TextStyle,
    val listen: TextStyle,
)

private val LocalType = staticCompositionLocalOf<AlmanacType> { error("Wrap the screen in AlmanacTheme") }

val type: AlmanacType
    @Composable get() = LocalType.current

@Composable
fun AlmanacTheme(content: @Composable () -> Unit) {
    val display = newsreader(opticalSize = 40f)
    val text = newsreader(opticalSize = 21f)
    val sans = FontFamily(
        Font(Res.font.hanken_grotesk, FontWeight.Normal, variationSettings = weightOf(400)),
        Font(Res.font.hanken_grotesk, FontWeight.Medium, variationSettings = weightOf(500)),
        Font(Res.font.hanken_grotesk, FontWeight.SemiBold, variationSettings = weightOf(600)),
    )
    val styles = remember(display, text, sans) {
        AlmanacType(
            date = style(display, 40.sp, 44.sp).copy(letterSpacing = (-0.02).em),
            headline = style(text, 21.sp, 26.sp).copy(letterSpacing = (-0.01).em, lineBreak = LineBreak.Paragraph),
            rank = style(sans, 14.sp, 26.sp).copy(fontFeatureSettings = "tnum"),
            summary = style(sans, 16.sp, 24.sp).copy(lineBreak = LineBreak.Paragraph),
            topic = style(sans, 14.sp, 20.sp, FontWeight.Medium),
            label = style(sans, 14.sp, 20.sp),
            small = style(sans, 13.sp, 18.sp),
            story = style(display, 34.sp, 39.sp).copy(letterSpacing = (-0.02).em, lineBreak = LineBreak.Heading),
            opening = style(text, 21.sp, 31.sp).copy(lineBreak = LineBreak.Paragraph),
            body = style(text, 18.sp, 29.sp).copy(lineBreak = LineBreak.Paragraph),
            title = style(display, 36.sp, 41.sp).copy(letterSpacing = (-0.02).em, lineBreak = LineBreak.Heading),
            number = style(display, 168.sp, 1.2.em).copy(fontFeatureSettings = "lnum, tnum"),
            widget = style(text, 16.sp, 20.sp).copy(letterSpacing = (-0.01).em),
            setting = style(sans, 18.sp, 26.sp),
            text = style(sans, 17.sp, 26.sp),
            note = style(sans, 15.sp, 22.sp),
            choice = style(sans, 16.sp, 22.sp, FontWeight.Medium),
            button = style(sans, 17.sp, 24.sp, FontWeight.SemiBold),
            alert = style(sans, 16.sp, 22.sp, FontWeight.SemiBold),
            playing = style(text, 17.sp, 22.sp),
            listen = style(sans, 15.sp, 20.sp, FontWeight.Medium),
        )
    }
    CompositionLocalProvider(LocalType provides styles, LocalIndication provides PressGlow, content = content)
}

/** Newsreader draws finer strokes at larger sizes. This picks the drawing made for the given size. */
@Composable
private fun newsreader(opticalSize: Float) = FontFamily(
    Font(
        Res.font.newsreader,
        FontWeight.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(400),
            FontVariation.Setting("opsz", opticalSize),
        ),
    ),
)

private fun weightOf(weight: Int) = FontVariation.Settings(FontVariation.weight(weight))

private fun style(family: FontFamily, size: TextUnit, line: TextUnit, weight: FontWeight = FontWeight.Normal) =
    TextStyle(
        color = AlmanacColors.Text,
        fontFamily = family,
        fontWeight = weight,
        fontSize = size,
        lineHeight = line,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
