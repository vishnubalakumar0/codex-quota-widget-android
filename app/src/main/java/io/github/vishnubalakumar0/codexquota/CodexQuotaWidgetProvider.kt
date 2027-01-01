package io.github.vishnubalakumar0.codexquota

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast

class CodexQuotaWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_REFRESH -> QuotaRefreshJob.request(context)
            ACTION_AUTO -> {
                val settings = PollingSettings(context)
                settings.widgetAutoRefresh = !settings.widgetAutoRefresh
                if (settings.widgetAutoRefresh) {
                    QuotaRefreshJob.scheduleWidgetAuto(context)
                    QuotaRefreshJob.request(context)
                    Toast.makeText(context, R.string.widget_auto_enabled, Toast.LENGTH_LONG).show()
                } else {
                    QuotaRefreshJob.cancelWidgetAuto(context)
                }
                renderAll(context)
            }
            ACTION_DEVICE_STATS -> renderAll(context)
            ACTION_STYLE -> {
                val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
                if (id <= 0) return
                val prefs = PollingSettings(context)
                prefs.setStyle(id, prefs.style(id).next)
                renderAll(context)
            }
            Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED, "quota.toggle.foreground" -> renderAll(context)
            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
        if (widgetIds.isNotEmpty() && PollingSettings(context).widgetAutoRefresh) {
            QuotaRefreshJob.scheduleWidgetAuto(context)
        }
        renderAll(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager,
        appWidgetId: Int, newOptions: Bundle) = renderAll(context)

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach(PollingSettings(context)::removeWidget)
    }

    override fun onDisabled(context: Context) {
        PollingSettings(context).widgetAutoRefresh = false
        QuotaRefreshJob.cancelWidgetAuto(context)
    }

    companion object {
        const val ACTION_STYLE = "quota.change.layout"
        const val ACTION_AUTO = "quota.toggle.widget-auto"
        const val ACTION_REFRESH = "quota.check.now"
        const val ACTION_DEVICE_STATS = "quota.sample.device"
        fun renderAll(context: Context) {
            MonitorQuotaWidget.renderAll(context, QuotaRuntime.get(context).refreshing)
        }
    }
}
