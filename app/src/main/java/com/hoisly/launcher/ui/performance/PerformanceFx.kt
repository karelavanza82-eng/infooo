package com.hoisly.launcher.ui.performance

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.os.Handler
import android.os.Looper
import android.view.animation.LinearInterpolator
import androidx.compose.runtime.mutableLongStateOf
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Process-wide clock of the Performance mode switch-on effect. The launcher, the settings, the island
 * overlay and the status bar overlay (an accessibility window) all live in one process, so they share it:
 * each one reads [elapsedMs] and asks [PerformanceTimeline] what its own frame looks like.
 */
object PerformanceFx {
    private val clock = mutableLongStateOf(-1L)
    private var animator: ValueAnimator? = null
    private val main = Handler(Looper.getMainLooper())

    /** Plain views (the status bar) cannot read Compose state; they redraw from here on every frame. */
    val listeners = CopyOnWriteArraySet<Runnable>()

    /** Milliseconds since the effect started, -1 while it is not running. Read it in draw / layer blocks only. */
    val elapsedMs: Long get() = clock.longValue

    val running: Boolean get() = clock.longValue >= 0L

    /** Starts the effect from the beginning (a running one is restarted). Safe to call from any thread. */
    fun play() {
        if (Looper.myLooper() == Looper.getMainLooper()) start() else main.post { start() }
    }

    private fun start() {
        animator?.cancel()
        val next = ValueAnimator.ofFloat(0f, PerformanceTimeline.TOTAL_MS.toFloat()).apply {
            duration = PerformanceTimeline.TOTAL_MS
            interpolator = LinearInterpolator()
            addUpdateListener {
                clock.longValue = (it.animatedValue as Float).toLong()
                notifyListeners()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) = finish(animation)
                override fun onAnimationCancel(animation: Animator) = finish(animation)
            })
        }
        animator = next
        clock.longValue = 0L
        next.start()
    }

    private fun finish(ended: Animator) {
        // A restart cancels the old animator after the new one is stored: only the current one may reset the clock.
        if (animator !== ended) return
        animator = null
        clock.longValue = -1L
        notifyListeners()
    }

    private fun notifyListeners() {
        for (l in listeners) l.run()
    }
}
