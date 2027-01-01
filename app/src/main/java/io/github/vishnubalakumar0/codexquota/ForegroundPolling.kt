package io.github.vishnubalakumar0.codexquota

import android.os.Handler

/** Activity visibility owns polling, not the lifetime of an executor or browser login. */
internal class ForegroundPolling(
    private val handler: Handler,
    private val intervalSeconds: () -> Int,
    private val refreshOnOpen: () -> Boolean,
    private val refresh: () -> Unit,
    private val clock: () -> Unit,
) {
    @Volatile var active = false; private set
    private val poll = object : Runnable {
        override fun run() {
            if (!active) return
            refresh()
            scheduleNext()
        }
    }
    private val tick = object : Runnable {
        override fun run() {
            if (!active) return
            clock()
            handler.postDelayed(this, 60_000)
        }
    }
    fun start() {
        stop()
        active = true
        if (refreshOnOpen()) refresh()
        scheduleNext()
        handler.postDelayed(tick, 60_000)
    }
    fun stop() {
        active = false
        handler.removeCallbacks(poll)
        handler.removeCallbacks(tick)
    }
    fun reschedule(checkNow: Boolean = false) {
        handler.removeCallbacks(poll)
        if (!active) return
        if (checkNow && intervalSeconds() > 0) refresh()
        scheduleNext()
    }
    private fun scheduleNext() {
        val interval = intervalSeconds()
        if (active && interval > 0) handler.postDelayed(poll, interval * 1000L)
    }
}
