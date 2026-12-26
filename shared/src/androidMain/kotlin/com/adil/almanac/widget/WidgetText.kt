package com.adil.almanac.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.adil.almanac.shared.R
import kotlin.math.ceil

/** Draws words in Newsreader, the way the app shows them. */
internal class WidgetText(context: Context) {
    private val resources = context.resources
    private val density = resources.displayMetrics.density
    private val newsreader: Typeface =
        if (Build.VERSION.SDK_INT >= 26) resources.getFont(R.font.widget_newsreader) else Typeface.SERIF

    /** The reader's text size, up to what a widget can hold. */
    val scale = resources.configuration.fontScale.coerceAtMost(1.3f)

    class Picture(val picture: Bitmap, val heightDp: Int)

    fun px(dp: Float) = (dp * density).toInt()

    fun headline(text: String, sp: Float, widthDp: Int, maxLines: Int): Picture {
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG or TextPaint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = newsreader
            textSize = sp * density * scale
            color = 0xFFECEAE6.toInt()
            letterSpacing = -0.01f
            if (Build.VERSION.SDK_INT >= 26) fontVariationSettings = "'opsz' $sp"
        }
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, px(widthDp.toFloat()).coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
        val picture = Bitmap.createBitmap(layout.width, layout.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        picture.density = resources.displayMetrics.densityDpi
        layout.draw(Canvas(picture))
        return Picture(picture, ceil(layout.height / density).toInt())
    }
}
