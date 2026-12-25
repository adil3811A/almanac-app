package com.adil.almanac.stats

import android.os.Build
import android.view.FrameMetrics
import android.view.Window
import kotlin.math.roundToInt

private const val PAUSE_NS = 100_000_000L

/**
 * Counts the frames the app really drew. Time when nothing moved is left out, so a still screen
 * doesn't look like a slow one. Only used from the stats thread.
 */
class FrameCounter : Window.OnFrameMetricsAvailableListener {
    private var lastStart = 0L
    private var lastLength = 0L
    private var frames = 0
    private var movingNs = 0L

    override fun onFrameMetricsAvailable(window: Window, metrics: FrameMetrics, missedReports: Int) {
        val start = if (Build.VERSION.SDK_INT >= 26) {
            metrics.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP)
        } else {
            System.nanoTime()
        }
        val gap = start - lastStart
        // A long gap after a long frame is a stutter and counts. After a short frame it is a pause.
        if (lastStart != 0L && gap in 1..lastLength + PAUSE_NS) {
            frames += 1 + missedReports
            movingNs += gap
        }
        lastStart = start
        lastLength = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
    }

    /** Frames per second since the last call, or null if the screen was still. */
    fun take(): Int? {
        val fps = if (frames >= 3) (frames * 1e9 / movingNs).roundToInt() else null
        frames = 0
        movingNs = 0
        return fps
    }
}
