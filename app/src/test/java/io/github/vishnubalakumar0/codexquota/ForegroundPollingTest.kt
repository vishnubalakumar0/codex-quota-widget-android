package io.github.vishnubalakumar0.codexquota

import android.os.Handler
import android.os.Looper
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@LooperMode(LooperMode.Mode.PAUSED)
class ForegroundPollingTest {
    @Test fun opensImmediatelyPollsEveryThirtySecondsAndStopsOnBackground() {
        var refreshes = 0
        var clocks = 0
        val polling = ForegroundPolling(Handler(Looper.getMainLooper()), { 30 }, { true }, { refreshes++ }, { clocks++ })
        polling.start()
        assertEquals(1, refreshes)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(29))
        assertEquals(1, refreshes)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(31))
        assertEquals(3, refreshes)
        assertEquals(1, clocks)
        polling.stop()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(2))
        assertEquals(3, refreshes)
        assertEquals(1, clocks)
        polling.start()
        assertEquals(4, refreshes)
        polling.stop()
    }

    @Test fun optOutSuppressesOpenAndPeriodicFetchesButNotLocalClock() {
        var refreshes = 0
        var clocks = 0
        val polling = ForegroundPolling(Handler(Looper.getMainLooper()), { 0 }, { false }, { refreshes++ }, { clocks++ })
        polling.start()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(2))
        assertEquals(0, refreshes)
        assertEquals(2, clocks)
        polling.stop()
    }

    @Test fun repeatedStartDoesNotMultiplyTimers() {
        var refreshes = 0
        val polling = ForegroundPolling(Handler(Looper.getMainLooper()), { 30 }, { true }, { refreshes++ }, {})
        polling.start()
        polling.start()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(30))
        assertEquals(3, refreshes)
        polling.stop()
    }

    @Test fun manualDefaultRefreshesOnlyOnceOnOpen() {
        var refreshes = 0
        val polling = ForegroundPolling(Handler(Looper.getMainLooper()), { 0 }, { true }, { refreshes++ }, {})
        polling.start()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(10))
        assertEquals(1, refreshes)
        polling.stop()
    }

    @Test fun allOptionalIntervalsAreHonored() {
        listOf(5, 10, 30, 60, 300).forEach { interval ->
            var refreshes = 0
            val polling = ForegroundPolling(Handler(Looper.getMainLooper()), { interval }, { true }, { refreshes++ }, {})
            polling.start()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(interval * 2L))
            assertEquals("Interval $interval", 3, refreshes)
            polling.stop()
        }
    }

    @Test fun enablingAutoWhileVisibleChecksImmediatelyAndDisablingStopsIt() {
        var interval = 0
        var checks = 0
        val polling = ForegroundPolling(Handler(Looper.getMainLooper()), { interval }, { false }, { checks++ }, {})
        polling.start()
        interval = 5
        polling.reschedule(checkNow = true)
        assertEquals(1, checks)
        val looper = shadowOf(Looper.getMainLooper())
        looper.idleFor(Duration.ofSeconds(5))
        assertEquals(2, checks)
        interval = 0
        polling.reschedule(checkNow = true)
        looper.idleFor(Duration.ofSeconds(10))
        assertEquals(2, checks)
        polling.stop()
        interval = 5
        polling.reschedule(checkNow = true)
        assertEquals(2, checks)
    }
}
