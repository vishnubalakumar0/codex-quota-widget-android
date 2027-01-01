package io.github.vishnubalakumar0.codexquota

import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetTest {
    private val context = RuntimeEnvironment.getApplication()
    private val now = 2_000_000_000_000L

    @Test fun refreshAndResizeHideRemovedAccountsInAllSixLayouts() {
        val parent = FrameLayout(context)
        val accounts = (1..5).map { account("$it", now) }
        for (style in WidgetStyle.entries) {
            val widget = MonitorQuotaWidget.build(context, accounts, 700, now = now, style = style)
                .apply(context, parent)
            assertEquals("Workspace 5", widget.findViewById<TextView>(R.id.monitor_name_5).text.toString())
            MonitorQuotaWidget.build(context, accounts.take(2), 228, width = 210, now = now, style = style)
                .reapply(context, widget)
            assertEquals(View.VISIBLE, widget.findViewById<View>(R.id.monitor_account_2).visibility)
            assertEquals(View.GONE, widget.findViewById<View>(R.id.monitor_account_3).visibility)
            assertEquals(View.GONE, widget.findViewById<View>(R.id.monitor_account_5).visibility)
        }
    }

    @Test fun dashboardStartsWithoutExistingAccounts() {
        Robolectric.buildActivity(MainActivity::class.java).setup().use { activity ->
            fun containsText(view: View, text: String): Boolean {
                if (view is TextView && view.text.toString() == text) return true
                if (view !is android.view.ViewGroup) return false
                return (0 until view.childCount).any { containsText(view.getChildAt(it), text) }
            }
            assertTrue(containsText(activity.get().window.decorView, "Sign in with ChatGPT"))
        }
    }

    @Test fun narrowHeaderLeavesNonClickableGapsBetweenControls() {
        val density = context.resources.displayMetrics.density
        val width = (180 * density).toInt()
        val height = (164 * density).toInt()
        val settings = PollingSettings(context)
        settings.widgetAutoRefresh = true
        val widget = try {
            MonitorQuotaWidget.build(context, listOf(account("1", now), account("2", now)), 164, width = 180)
                .apply(context, FrameLayout(context))
        } finally {
            settings.widgetAutoRefresh = false
        }
        widget.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        widget.layout(0, 0, width, height)
        val buttons = listOf(R.id.monitor_style, R.id.monitor_auto, R.id.monitor_settings, R.id.monitor_refresh)
            .map { widget.findViewById<View>(it) }
        for ((index, pair) in buttons.zipWithNext().withIndex()) {
            val (left, right) = pair
            val gap = if (index == 0) 10 else 12
            assertTrue("Expected at least ${gap}dp between buttons", right.left - left.right >= (gap * density).toInt())
        }
        assertTrue(buttons.last().right <= width - (8 * density).toInt())
        assertEquals("Auto\n15s", widget.findViewById<TextView>(R.id.monitor_auto).text.toString())
        assertTrue(widget.findViewById<TextView>(R.id.monitor_stamp).text.toString().endsWith("+1"))
        assertFalse("Widget background must not open the dashboard", widget.performClick())
    }
}
