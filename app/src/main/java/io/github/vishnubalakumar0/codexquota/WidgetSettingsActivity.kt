package io.github.vishnubalakumar0.codexquota

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Switch

/** Opening widget settings never starts the main screen's usage polling. */
class WidgetSettingsActivity : QuotaActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val settings = PollingSettings(this)
        val root = page()
        root.addView(label("Settings", 28, ink, true))
        fun picker(items: List<String>, selection: Int) = Spinner(this).apply {
            adapter = ArrayAdapter(this@WidgetSettingsActivity, android.R.layout.simple_spinner_item, items).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            minimumHeight = dp(48)
            setSelection(selection)
        }
        val intervals = picker(PollingSettings.INTERVALS.map { if (it == 0) "Manual" else "Every $it seconds" },
            PollingSettings.INTERVALS.indexOf(settings.intervalSeconds))
        val onOpen = Switch(this).apply {
            setText(R.string.refresh_on_open)
            setTextColor(ink)
            isChecked = settings.refreshOnOpen
            minHeight = dp(48)
        }
        root.addView(card().apply {
            addView(label("Refresh", 18, ink, true))
            addView(label("All accounts · main screen only", 13))
            addView(intervals)
            addView(onOpen)
            addView(label("These settings apply only to the dashboard. Retry delays may apply.", 13))
        })
        val count = if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) null else
            picker((1..5).map { if (it == 1) "1 account" else "Up to $it accounts" }, settings.accountLimit(widgetId) - 1)
        val style = count?.let { picker(WidgetStyle.entries.map { it.title }, settings.style(widgetId).ordinal) }
        val widgetInterval = picker(PollingSettings.WIDGET_INTERVALS.map { "Every $it minutes" },
            PollingSettings.WIDGET_INTERVALS.indexOf(settings.widgetIntervalMinutes))
        root.addView(card().apply {
            addView(label("Home screen widget", 18, ink, true))
            addView(label("Auto refresh interval", 13))
            addView(widgetInterval)
            if (style != null) {
                addView(label("Layout", 13))
                addView(style)
            }
            addView(label("Tap the grid icon to switch layouts. Aurora and Liquid show reset times without countdowns.", 13))
            if (count != null) {
                addView(label("Accounts in app order", 13))
                addView(count)
            }
            addView(label("Tap Auto on the widget to refresh in the background. This is off by default. Resize vertically for more accounts.", 13))
            addView(label("A negative timer means the reset is overdue. Refresh to check the new balance.", 13))
        })
        root.addView(label("It’s unclear whether checking usage starts the five-hour window. For manual tests, choose Manual, turn off refresh on open, and turn off widget Auto.", 13).apply {
            setPadding(dp(4), dp(16), dp(4), dp(4))
        })
        root.addView(button("Save settings", true) {
            val previousInterval = settings.intervalSeconds
            val previousWidgetInterval = settings.widgetIntervalMinutes
            settings.intervalSeconds = PollingSettings.INTERVALS[intervals.selectedItemPosition]
            settings.refreshOnOpen = onOpen.isChecked
            settings.widgetIntervalMinutes = PollingSettings.WIDGET_INTERVALS[widgetInterval.selectedItemPosition]
            if (settings.intervalSeconds != previousInterval) {
                QuotaRuntime.get(this).polling.reschedule(checkNow = true)
            }
            if (settings.widgetAutoRefresh && settings.widgetIntervalMinutes != previousWidgetInterval) {
                QuotaRefreshJob.cancelWidgetAuto(this)
                QuotaRefreshJob.scheduleWidgetAuto(this)
            }
            if (count != null) settings.setAccountLimit(widgetId, count.selectedItemPosition + 1)
            if (style != null) settings.setStyle(widgetId, WidgetStyle.entries[style.selectedItemPosition])
            CodexQuotaWidgetProvider.renderAll(this)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
            finish()
        })
        root.addView(button("Manage accounts") {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        })
        setContentView(ScrollView(this).apply { addView(root) })
        root.enter()
    }
}
