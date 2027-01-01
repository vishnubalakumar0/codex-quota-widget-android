package io.github.vishnubalakumar0.codexquota

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object MonitorQuotaWidget {
    private data class WindowSlot(val value: Int, val bar: Int, val clock: Int)
    private data class Slot(val root: Int, val name: Int, val status: Int,
        val primary: WindowSlot, val weekly: WindowSlot)
    private val slots = listOf(
        Slot(R.id.monitor_account_1, R.id.monitor_name_1, R.id.monitor_status_1,
            WindowSlot(R.id.monitor_primary_1, R.id.monitor_primary_bar_1, R.id.monitor_primary_clock_1),
            WindowSlot(R.id.monitor_weekly_1, R.id.monitor_weekly_bar_1, R.id.monitor_weekly_clock_1)),
        Slot(R.id.monitor_account_2, R.id.monitor_name_2, R.id.monitor_status_2,
            WindowSlot(R.id.monitor_primary_2, R.id.monitor_primary_bar_2, R.id.monitor_primary_clock_2),
            WindowSlot(R.id.monitor_weekly_2, R.id.monitor_weekly_bar_2, R.id.monitor_weekly_clock_2)),
        Slot(R.id.monitor_account_3, R.id.monitor_name_3, R.id.monitor_status_3,
            WindowSlot(R.id.monitor_primary_3, R.id.monitor_primary_bar_3, R.id.monitor_primary_clock_3),
            WindowSlot(R.id.monitor_weekly_3, R.id.monitor_weekly_bar_3, R.id.monitor_weekly_clock_3)),
        Slot(R.id.monitor_account_4, R.id.monitor_name_4, R.id.monitor_status_4,
            WindowSlot(R.id.monitor_primary_4, R.id.monitor_primary_bar_4, R.id.monitor_primary_clock_4),
            WindowSlot(R.id.monitor_weekly_4, R.id.monitor_weekly_bar_4, R.id.monitor_weekly_clock_4)),
        Slot(R.id.monitor_account_5, R.id.monitor_name_5, R.id.monitor_status_5,
            WindowSlot(R.id.monitor_primary_5, R.id.monitor_primary_bar_5, R.id.monitor_primary_clock_5),
            WindowSlot(R.id.monitor_weekly_5, R.id.monitor_weekly_bar_5, R.id.monitor_weekly_clock_5)),
    )
    private val largeArt = listOf(R.id.monitor_dials, R.id.monitor_dials_2, R.id.monitor_dials_3,
        R.id.monitor_dials_4, R.id.monitor_dials_5)
    private val smallArt = listOf(R.id.monitor_small_1, R.id.monitor_small_2, R.id.monitor_small_3,
        R.id.monitor_small_4, R.id.monitor_small_5)
    private val leftArt = listOf(R.id.monitor_left_1,R.id.monitor_left_2,R.id.monitor_left_3,R.id.monitor_left_4,R.id.monitor_left_5)
    private val rightArt = listOf(R.id.monitor_right_1,R.id.monitor_right_2,R.id.monitor_right_3,R.id.monitor_right_4,R.id.monitor_right_5)
    private val monthlyRows = listOf(R.id.monitor_monthly_row_1, R.id.monitor_monthly_row_2,
        R.id.monitor_monthly_row_3, R.id.monitor_monthly_row_4, R.id.monitor_monthly_row_5)
    private val monthlySlots = listOf(
        WindowSlot(R.id.monitor_monthly_1, R.id.monitor_monthly_bar_1, R.id.monitor_monthly_clock_1),
        WindowSlot(R.id.monitor_monthly_2, R.id.monitor_monthly_bar_2, R.id.monitor_monthly_clock_2),
        WindowSlot(R.id.monitor_monthly_3, R.id.monitor_monthly_bar_3, R.id.monitor_monthly_clock_3),
        WindowSlot(R.id.monitor_monthly_4, R.id.monitor_monthly_bar_4, R.id.monitor_monthly_clock_4),
        WindowSlot(R.id.monitor_monthly_5, R.id.monitor_monthly_bar_5, R.id.monitor_monthly_clock_5))

    fun renderAll(context: Context, refreshing: Boolean = false) {
        val manager = AppWidgetManager.getInstance(context)
        val state = runCatching { QuotaRuntime.get(context).store.read() }
        val ids = manager.getAppWidgetIds(ComponentName(context, CodexQuotaWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val device = DeviceUsage.read(context)
        ids.forEach { id ->
            val options = manager.getAppWidgetOptions(id)
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 164)
            manager.updateAppWidget(id, build(context, state.getOrNull()?.accounts.orEmpty(), height,
                storageError = state.isFailure, accountLimit = PollingSettings(context).accountLimit(id),
                widgetId = id, refreshing = refreshing,
                width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 315),
                device = device))
        }
    }

    internal fun build(context: Context, accounts: List<Account>, height: Int,
        now: Long = System.currentTimeMillis(), storageError: Boolean = false,
        accountLimit: Int = 5, widgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
        refreshing: Boolean = false, width: Int = 315,
        style: WidgetStyle = PollingSettings(context).style(widgetId),
        device: DeviceUsage = DeviceUsage.read(context)): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.monitor_widget)
        val aurora = style == WidgetStyle.AURORA
        val widgetAuto = PollingSettings(context).widgetAutoRefresh
        views.setContentDescription(R.id.monitor_style, "${style.title}. Switch to ${style.next.title}")
        views.setOnClickPendingIntent(R.id.monitor_style, PendingIntent.getBroadcast(context, widgetId,
            Intent(context, CodexQuotaWidgetProvider::class.java).setAction(CodexQuotaWidgetProvider.ACTION_STYLE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        val fontScale = context.resources.configuration.fontScale.coerceAtLeast(1f)
        val narrow = width < 264 * fontScale
        val autoValue = if (widgetAuto) "${QuotaRefreshJob.WIDGET_INTERVAL_MINUTES}m" else "off"
        views.setTextViewText(R.id.monitor_auto, if (narrow) "Auto\n$autoValue" else "Auto · $autoValue")
        views.setTextColor(R.id.monitor_auto, context.getColor(if (widgetAuto) R.color.monitor_mint else R.color.monitor_muted))
        views.setContentDescription(R.id.monitor_auto, if (widgetAuto) "Turn off widget Auto refresh" else
            "Check now and enable automatic widget refresh about every ${QuotaRefreshJob.WIDGET_INTERVAL_MINUTES} minutes")
        views.setOnClickPendingIntent(R.id.monitor_auto, PendingIntent.getBroadcast(context, 1,
            Intent(context,CodexQuotaWidgetProvider::class.java).setAction(CodexQuotaWidgetProvider.ACTION_AUTO),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        val capacity = capacity(height, context.resources.configuration.fontScale,
            accounts.any { it.quota?.monthly != null }).coerceAtMost(accountLimit.coerceIn(1, 5))
        views.setViewVisibility(R.id.monitor_spinner, if (refreshing) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.monitor_refresh, if (refreshing) View.GONE else View.VISIBLE)
        views.setOnClickPendingIntent(R.id.monitor_refresh, PendingIntent.getBroadcast(context, 0,
            Intent(context, CodexQuotaWidgetProvider::class.java).setAction(CodexQuotaWidgetProvider.ACTION_REFRESH),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        val openDashboard = PendingIntent.getActivity(context, 0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        // Clear the old root action even when a launcher reuses views from an earlier version.
        views.setOnClickPendingIntent(R.id.monitor_root, null)
        views.setOnClickPendingIntent(R.id.monitor_title, openDashboard)
        views.setOnClickPendingIntent(R.id.monitor_stamp, openDashboard)
        views.setOnClickPendingIntent(R.id.monitor_empty, openDashboard)
        views.setOnClickPendingIntent(R.id.monitor_settings, PendingIntent.getActivity(context, widgetId,
            Intent(context, WidgetSettingsActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        val extra = (accounts.size - capacity).coerceAtLeast(0)
        views.setContentDescription(R.id.monitor_title, if (extra > 0)
            "Open Codex Usage Tracker. Additional accounts: $extra." else "Open Codex Usage Tracker")
        val shortTitle = width < 218 * fontScale
        val tinyTitle = width < 200 * fontScale
        views.setViewVisibility(R.id.monitor_title, if (tinyTitle) View.INVISIBLE else View.VISIBLE)
        views.setTextViewText(R.id.monitor_title, when {
            shortTitle -> if (extra > 0) "+$extra ↓" else "Left"
            extra > 0 -> "Left +$extra ↓"
            else -> "Quota left"
        })
        views.setTextViewTextSize(R.id.monitor_title, TypedValue.COMPLEX_UNIT_SP, if (shortTitle) 12f else 14f)
        val displayed = accounts.take(capacity)
        val rowHeight = (height - 64 * fontScale) / displayed.size.coerceAtLeast(1)
        val dense = rowHeight < 99 * fontScale
        val timerSize = when {
            dense || width < 210 * fontScale -> 8.5f
            !narrow && rowHeight >= 145 * fontScale -> 11f
            else -> 10f
        }
        val oldest = displayed.minOfOrNull { it.fetchedAt } ?: 0
        val stamp = if (oldest > 0) timeOnly(oldest) else "never"
        val compactStats = width < 220 * fontScale
        val syncText = when {
            tinyTitle && extra > 0 -> "$stamp +$extra"
            compactStats -> stamp
            else -> "Sync: $stamp"
        }
        views.setTextViewText(R.id.monitor_stamp, syncText)
        val moreAccounts = if (tinyTitle && extra > 0) ". Additional accounts: $extra" else ""
        views.setContentDescription(R.id.monitor_stamp, "Last successful quota refresh: $stamp$moreAccounts")
        val ram = device.ramUsed?.let { "$it%" } ?: "—"
        val storage = device.storageUsed?.let { "$it%" } ?: "—"
        val storageLabel = if (compactStats) "Disk" else "Storage"
        views.setTextViewText(R.id.monitor_device_usage, "RAM $ram · $storageLabel $storage")
        views.setTextViewTextSize(R.id.monitor_device_usage, TypedValue.COMPLEX_UNIT_SP, if (compactStats) 9f else 10f)
        val ramDescription = device.ramUsed?.let { "$it percent used" } ?: "unavailable"
        val storageDescription = device.storageUsed?.let { "$it percent used" } ?: "unavailable"
        views.setContentDescription(R.id.monitor_device_usage,
            "Phone RAM: $ramDescription. Internal storage: $storageDescription. Tap to update device readings.")
        views.setOnClickPendingIntent(R.id.monitor_device_usage, PendingIntent.getBroadcast(context, 0,
            Intent(context, CodexQuotaWidgetProvider::class.java).setAction(CodexQuotaWidgetProvider.ACTION_DEVICE_STATS),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        views.setViewVisibility(R.id.monitor_empty, if (accounts.isEmpty() || storageError) View.VISIBLE else View.GONE)
        views.setTextViewText(R.id.monitor_empty, if (storageError) "Storage unavailable · open app"
            else context.getString(R.string.connect_accounts))
        slots.forEachIndexed { index, slot ->
            val account = displayed.getOrNull(index)
            views.setViewVisibility(slot.root, if (account == null) View.GONE else View.VISIBLE)
            views.setOnClickPendingIntent(slot.root, if (account == null) null else openDashboard)
            val large = largeArt[index]
            val small = smallArt[index]
            views.setViewVisibility(large,View.GONE)
            views.setViewVisibility(small,View.GONE)
            for (id in listOf(leftArt[index],rightArt[index],small)) views.setImageViewResource(id,0)
            if (account == null) return@forEachIndexed
            val card = QuotaPresentation.card(account, now)
            val monthly = card.windows.firstOrNull { it.label == "Month" }
            val artHeight = (rowHeight - (if (monthly == null) 100 else 150) * fontScale).toInt()
            val compact = artHeight < 40
            views.setInt(slot.root,"setBackgroundResource",if (aurora) R.drawable.aurora_panel else R.drawable.monitor_panel)
            views.setTextColor(slot.primary.value,context.getColor(if (aurora) R.color.aurora_mint else R.color.monitor_mint))
            views.setTextColor(slot.weekly.value,context.getColor(if (aurora) R.color.aurora_rose else R.color.monitor_blue))
            val xPad = if (narrow) 8 else 12
            val yPad = if (dense) 2 else if (compact) 4 else 8
            val density = context.resources.displayMetrics.density
            val px = kotlin.math.round(xPad * density).toInt()
            val py = kotlin.math.round(yPad * density).toInt()
            views.setViewPadding(slot.root, px,py,px,py)
            views.setTextViewTextSize(slot.name,TypedValue.COMPLEX_UNIT_SP,if (dense || shortTitle) 11f else 14f)
            views.setTextViewTextSize(slot.status,TypedValue.COMPLEX_UNIT_SP,if (dense) 9f else 10f)
            for (metric in listOf(slot.primary, slot.weekly, monthlySlots[index])) {
                views.setTextViewTextSize(metric.clock,TypedValue.COMPLEX_UNIT_SP,timerSize)
                val metricSize = when {
                    aurora && !compact -> 11f
                    aurora && !narrow -> 16f
                    dense -> 10f
                    style.staticReset && !narrow -> 15f
                    else -> 12f
                }
                views.setTextViewTextSize(metric.value,TypedValue.COMPLEX_UNIT_SP,metricSize)
            }
            val art = if (aurora && compact) null else style.artwork(context, card, if (compact) 72 else (width - 26 - xPad*2).coerceIn(120,600),
                if (compact) 32 else artHeight.coerceAtMost(240), displayed.size)
            if (art != null) {
                if (compact) {
                    views.setImageViewBitmap(small,art)
                    views.setViewVisibility(small,View.VISIBLE)
                } else {
                    val half = art.width / 2
                    views.setImageViewBitmap(leftArt[index],android.graphics.Bitmap.createBitmap(art,0,0,half,art.height))
                    views.setImageViewBitmap(rightArt[index],android.graphics.Bitmap.createBitmap(art,half,0,half,art.height))
                    views.setViewVisibility(large,View.VISIBLE)
                }
            }
            val accountStamp = if (account.fetchedAt > 0)
                timeOnly(account.fetchedAt) else "never"
            val status = when {
                account.authExpired || account.error == "Sign in again" -> "Sign in again"
                account.error == "Quota unavailable" -> "Quota unavailable · cached"
                account.error != null -> "Stale · ${account.error}"
                card.windows.isEmpty() -> "Quota unavailable"
                card.windows.any { it.expired } -> "Stale · reset due"
                card.stale -> "Stale"
                else -> "Cached"
            }
            views.setTextViewText(slot.name, account.name)
            val compactStatus = if (status == "Cached") accountStamp else status
            views.setTextViewText(slot.status, if (compact && shortTitle) compactStatus else "$status · $accountStamp")
            views.setTextColor(slot.status, context.getColor(
                if (status == "Cached") R.color.monitor_muted else R.color.monitor_warning))
            views.setContentDescription(slot.status, "$status. Last successful refresh: $accountStamp")
            window(views, slot.primary, "5h", card.windows.firstOrNull { it.label == "5h" }, now, style.staticReset)
            window(views, slot.weekly, "Week", card.windows.firstOrNull { it.label == "Week" }, now, style.staticReset)
            if (aurora && art != null) {
                views.setTextViewText(slot.primary.value,"5 HOURS")
                views.setTextViewText(slot.weekly.value,"WEEKLY")
            }
            views.setViewVisibility(monthlyRows[index], if (monthly == null) View.GONE else View.VISIBLE)
            window(views, monthlySlots[index], "Month", monthly, now, style.staticReset)
        }
        return views
    }

    private fun window(views: RemoteViews, slot: WindowSlot, label: String,
        window: QuotaPresentation.Window?, now: Long, staticReset: Boolean) {
        val resetAt = window?.deadline
        views.setTextViewText(slot.value, if (window == null) "$label —" else
            "$label ${window.remaining}%${if (window.expired) "*" else ""}")
        views.setContentDescription(slot.value, if (window == null) "$label quota unavailable"
            else "$label ${window.remaining}% left${if (window.expired) ", last known before reset" else ""}")
        views.setProgressBar(slot.bar, 100, window?.remaining ?: 0, false)
        views.setViewVisibility(slot.bar, when {
            staticReset -> View.GONE
            window == null -> View.INVISIBLE
            else -> View.VISIBLE
        })
        if (staticReset) {
            val text = when {
                window == null -> "Unavailable"
                resetAt == null -> window.resetText
                window.expired -> "Reset due\n${timestamp(resetAt)}"
                else -> "Resets\n${timestamp(resetAt)}"
            }
            views.setChronometer(slot.clock, SystemClock.elapsedRealtime(), "%s", false)
            views.setTextViewText(slot.clock, text)
            views.setContentDescription(slot.clock, text)
            return
        }
        // Launcher Chronometers tick locally, even when this process is dead.
        val running = window != null && resetAt != null && resetAt > now
        val format = if (resetAt == null) "%s" else "%s\n${timestamp(resetAt)}"
        views.setString(slot.clock, "setFormat", format)
        views.setChronometerCountDown(slot.clock, true)
        views.setChronometer(slot.clock, SystemClock.elapsedRealtime() + ((resetAt ?: now) - now), format, running)
        if (!running) views.setTextViewText(slot.clock, if (window == null) "Unavailable"
            else if (resetAt == null) window.resetText else "Reset due\n${timestamp(resetAt)}")
        views.setContentDescription(slot.clock, if (running) "Reset countdown; negative means overdue"
            else if (resetAt == null) window?.resetText ?: "Unavailable" else "Reset due; refresh for current quota")
    }

    internal fun capacity(height: Int, fontScale: Float, monthly: Boolean): Int {
        val scale = fontScale.coerceAtLeast(1f)
        val available = height / scale - 64
        if (!monthly && available in 164f..200f) return 2
        return (available / (if (monthly) 144 else 100)).toInt().coerceIn(1, 5)
    }

    private fun timestamp(at: Long): String =
        SimpleDateFormat("d/M h:mma", Locale.US).format(Date(at))
    private fun timeOnly(at: Long): String =
        SimpleDateFormat("h:mm a", Locale.US).format(Date(at))
}
