package io.github.vishnubalakumar0.codexquota

import android.content.Context

internal class PollingSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("polling", Context.MODE_PRIVATE)
    var intervalSeconds: Int
        get() = prefs.getInt("foreground_seconds", 0).takeIf { it in INTERVALS } ?: 0
        set(value) {
            require(value in INTERVALS)
            val edit = prefs.edit().putInt("foreground_seconds", value)
            if (value > 0 || intervalSeconds > 0) edit.putInt("last_interval", if (value > 0) value else intervalSeconds)
            check(edit.commit())
        }
    fun toggleAuto() {
        intervalSeconds = if (intervalSeconds > 0) 0 else prefs.getInt("last_interval", 30)
    }
    // Separate opt-out makes observation of server-side window activation possible.
    var refreshOnOpen: Boolean
        get() = prefs.getBoolean("refresh_on_open", true)
        set(value) { check(prefs.edit().putBoolean("refresh_on_open", value).commit()) }

    var widgetAutoRefresh: Boolean
        get() = prefs.getBoolean("widget_auto_refresh", false)
        set(value) { check(prefs.edit().putBoolean("widget_auto_refresh", value).commit()) }

    var widgetIntervalMinutes: Int
        get() = prefs.getInt("widget_interval_minutes", 15).takeIf { it in WIDGET_INTERVALS } ?: 15
        set(value) {
            require(value in WIDGET_INTERVALS)
            check(prefs.edit().putInt("widget_interval_minutes", value).commit())
        }

    fun accountLimit(widgetId: Int): Int = prefs.getInt("accounts_$widgetId", 5).coerceIn(1, 5)
    fun setAccountLimit(widgetId: Int, count: Int) {
        require(count in 1..5)
        check(prefs.edit().putInt("accounts_$widgetId", count).commit())
    }
    fun style(widgetId: Int): WidgetStyle {
        val saved = prefs.getString("style_$widgetId", null)
        return WidgetStyle.entries.find { it.name == saved } ?: WidgetStyle.GAUGES
    }
    fun setStyle(widgetId: Int, style: WidgetStyle) {
        prefs.edit().putString("style_$widgetId", style.name).apply()
    }
    fun removeWidget(widgetId: Int) {
        prefs.edit().remove("accounts_$widgetId").remove("style_$widgetId").apply()
    }

    companion object {
        val INTERVALS = listOf(0, 5, 10, 30, 60, 300)
        val WIDGET_INTERVALS = listOf(5, 10, 15)
    }
}
