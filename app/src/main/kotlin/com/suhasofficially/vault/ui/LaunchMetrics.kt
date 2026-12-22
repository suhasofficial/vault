package com.suhasofficially.vault.ui

import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.FrameMetrics
import android.view.Window
import androidx.core.view.doOnAttach
import androidx.core.view.doOnDetach

/** Debug-only Logcat summary for the launch and the first two seconds on Home.
 * Records elapsed time and frame counts only. No storage or network access. */
internal fun Window.observeHomeLaunch(target: LaunchTarget, started: Long) {
    decorView.doOnAttach { root ->
        if (!root.isHardwareAccelerated) return@doOnAttach
        var frames = 0
        var late = 0
        var worst = 0L
        var dropped = 0
        var stopped = false
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, skipped ->
            dropped += skipped
            if (metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 0L) {
                val total = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
                val deadline = metrics.getMetric(FrameMetrics.DEADLINE)
                if (total > 0 && deadline > 0) {
                    frames++
                    if (total >= deadline) late++
                    worst = maxOf(worst, total)
                }
            }
        }
        try {
            addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper()))
        } catch (_: IllegalStateException) {
            // The window can lose its renderer between attachment and registration.
            return@doOnAttach
        }
        fun elapsed(at: Long) = if (at == 0L) "n/a" else "${at - started}ms"
        val finish = Runnable {
            if (!stopped) {
                stopped = true
                // A window being destroyed may already have discarded the listener.
                runCatching { removeOnFrameMetricsAvailableListener(listener) }
                Log.d("VaultPerf", "From Activity start: swirl=${elapsed(target.overlayAt)} " +
                    "data=${elapsed(target.dataReadyAt)} home=${elapsed(target.revealedAt)} " +
                    "lateFrames=$late/$frames worst=${worst / 1_000_000}ms missedSamples=$dropped")
            }
        }
        // A cancellation or background transition can bypass the normal handoff.
        root.postDelayed(finish, 10_000L)
        target.afterReveal = {
            root.removeCallbacks(finish)
            if (!stopped) root.postDelayed(finish, 2_000L)
        }
        root.doOnDetach {
            root.removeCallbacks(finish)
            target.afterReveal = null
            finish.run()
        }
    }
}
