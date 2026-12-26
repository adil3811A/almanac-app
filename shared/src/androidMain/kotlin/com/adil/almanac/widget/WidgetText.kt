package com.adil.almanac.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.adil.almanac.shared.R
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Draws words in the app's own fonts. */
internal class WidgetText(context: Context) {
    private val resources = context.resources
    private val density = resources.displayMetrics.density

    /** The reader's text size, up to what a widget can hold. */
    val scale = resources.configuration.fontScale.coerceAtMost(1.3f)

    class Picture(val picture: Bitmap, val heightDp: Int)

    fun px(dp: Float) = (dp * density).toInt()

    /** In Newsreader. [lineDp] is the height of each line. */
    fun headline(text: String, sp: Float, lineDp: Int, widthDp: Int, maxLines: Int, tracking: Float = -0.01f) = draw(
        text, lineDp, px(widthDp.toFloat()), maxLines,
        paint(sp, 0xFFECEAE6.toInt(), R.font.widget_newsreader, Typeface.SERIF, "'opsz' $sp").apply { letterSpacing = tracking },
    )

    /** One short piece in Hanken Grotesk. */
    fun small(text: String, sp: Float, lineDp: Int, color: Int): Picture {
        val paint = paint(sp, color, R.font.widget_hanken, Typeface.SANS_SERIF, null)
        return draw(text, lineDp, ceil(paint.measureText(text)).toInt() + 1, 1, paint)
    }

    /** The day's progress, 12 high, with a taller line at each end. True is gold. */
    fun lines(gold: List<Boolean>): Bitmap {
        val picture = Bitmap.createBitmap(px(5f * gold.size - 2f).coerceAtLeast(1), px(12f), Bitmap.Config.ARGB_8888)
        picture.density = resources.displayMetrics.densityDpi
        val canvas = Canvas(picture)
        canvas.scale(density, density)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 2f
            strokeCap = Paint.Cap.ROUND
        }
        for (i in gold.indices) {
            paint.color = if (gold[i]) 0xFFCDAE74.toInt() else 0xFF6B6964.toInt()
            val x = 1.5f + 5f * i
            canvas.drawLine(x, if (i == 0 || i == gold.lastIndex) 1f else 5f, x, 11f, paint)
        }
        return picture
    }

    private fun paint(sp: Float, ink: Int, font: Int, otherwise: Typeface, axes: String?): TextPaint {
        // Worked out here, because a paint has a density of its own.
        val size = sp * density * scale
        return TextPaint(TextPaint.ANTI_ALIAS_FLAG or TextPaint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = if (Build.VERSION.SDK_INT >= 26) resources.getFont(font) else otherwise
            textSize = size
            color = ink
            if (Build.VERSION.SDK_INT >= 26 && axes != null) fontVariationSettings = axes
        }
    }

    private fun draw(text: String, lineDp: Int, width: Int, maxLines: Int, paint: TextPaint): Picture {
        val line = (lineDp * density * scale).roundToInt()
        val extra = line - paint.fontMetricsInt.let { it.descent - it.ascent }
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setLineSpacing(extra.toFloat(), 1f)
            .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .apply { if (Build.VERSION.SDK_INT >= 28) setUseLineSpacingFromFallbacks(false) }
            .build()
        // Only as wide as its words, so that it can be centred.
        val widest = (0 until layout.lineCount).maxOf { ceil(layout.getLineWidth(it)).toInt() }
        val picture = Bitmap.createBitmap(widest.coerceIn(1, layout.width), line * layout.lineCount, Bitmap.Config.ARGB_8888)
        picture.density = resources.displayMetrics.densityDpi
        layout.draw(Canvas(picture).apply { translate(0f, extra / 2f) })
        return Picture(picture, ceil(picture.height / density).toInt())
    }
}
