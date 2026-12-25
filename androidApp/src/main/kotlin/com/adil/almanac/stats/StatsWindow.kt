package com.adil.almanac.stats

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
import android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
import android.widget.TextView
import com.adil.almanac.R
import java.util.Locale
import java.util.function.Consumer
import kotlin.math.ceil
import kotlin.math.roundToInt

private const val EVERY_MS = 500L

// Reading memory is the slowest of the three, so it is done less often.
private const val MEMORY_EVERY = 4

/**
 * FPS, CPU and memory in a small window of its own. Touches pass through it. Being separate, it never
 * makes the app's screen redraw, and its own frames are not in the count.
 */
class StatsWindow(private val activity: Activity) {
    private val density = activity.resources.displayMetrics.density
    private val cores = Runtime.getRuntime().availableProcessors()
    private val thread = HandlerThread("stats", Process.THREAD_PRIORITY_BACKGROUND)
    private lateinit var worker: Handler
    private val frames = FrameCounter()

    private val glass = GradientDrawable().apply { cornerRadius = 12 * density }
    private val text = TextView(activity).apply {
        typeface = Typeface.MONOSPACE
        textSize = 11f
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        maxLines = 1
        setPadding(dp(10), dp(6), dp(10), dp(6))
    }
    private val dialog = Dialog(activity, R.style.Theme_Stats)
    private val onBlurChange = Consumer<Boolean>(::tint)

    private var cpuAt = 0L
    private var wallAt = 0L
    private var ticks = 0
    private var memoryMb = 0

    fun show() {
        // A fixed width, so new numbers only repaint the text and never resize the window.
        val width = ceil(text.paint.measureText(line(120, 100, 1000))).toInt() + text.paddingLeft + text.paddingRight
        dialog.setContentView(text, WindowManager.LayoutParams(width, WRAP_CONTENT))
        dialog.window?.run {
            addFlags(FLAG_NOT_FOCUSABLE or FLAG_NOT_TOUCHABLE)
            setLayout(WRAP_CONTENT, WRAP_CONTENT)
            setGravity(Gravity.BOTTOM or Gravity.END)
            attributes = attributes.apply {
                x = dp(12)
                y = dp(12)
            }
            setBackgroundDrawable(glass)
            tint(blurred = false)
            if (Build.VERSION.SDK_INT >= 31) {
                setBackgroundBlurRadius(dp(20))
                // Called at once, and again when the phone turns blur on or off, as battery saver does.
                activity.windowManager.addCrossWindowBlurEnabledListener(onBlurChange)
            }
        }
        dialog.show()

        thread.start()
        worker = Handler(thread.looper)
        activity.window.addOnFrameMetricsAvailableListener(frames, worker)
        cpuAt = Process.getElapsedCpuTime()
        wallAt = SystemClock.elapsedRealtime()
        worker.post(sample)
    }

    fun close() {
        activity.window.removeOnFrameMetricsAvailableListener(frames)
        if (Build.VERSION.SDK_INT >= 31) activity.windowManager.removeCrossWindowBlurEnabledListener(onBlurChange)
        thread.quit()
        dialog.dismiss()
    }

    private val sample = object : Runnable {
        override fun run() {
            if (ticks++ % MEMORY_EVERY == 0) memoryMb = (Debug.getPss() / 1024).toInt()
            val cpu = Process.getElapsedCpuTime()
            val wall = SystemClock.elapsedRealtime()
            // 100% means every core is busy, as in Android Studio.
            val percent = (100.0 * (cpu - cpuAt) / ((wall - wallAt).coerceAtLeast(1) * cores)).roundToInt()
            cpuAt = cpu
            wallAt = wall
            val line = line(frames.take(), percent, memoryMb)
            text.post { text.text = line }
            worker.postDelayed(this, EVERY_MS)
        }
    }

    private fun line(fps: Int?, cpu: Int, ram: Int) =
        String.format(Locale.ROOT, "%4s FPS  CPU %3d%%  RAM %4d MB", fps ?: "idle", cpu, ram)

    /** Clear glass over a blur. Without one, nearly solid, so the numbers stay readable. */
    private fun tint(blurred: Boolean) = glass.setColor(if (blurred) 0x66303030 else 0xF2262625.toInt())

    private fun dp(value: Int) = (value * density).roundToInt()
}
