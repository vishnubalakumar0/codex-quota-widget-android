package io.github.vishnubalakumar0.codexquota

import android.content.Context
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Intent
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

internal object QuotaRefreshJob {
    const val MANUAL = "user-requested-usage"
    const val WIDGET_AUTO = "widget-auto-usage"
    const val WIDGET_TICK = "io.github.vishnubalakumar0.codexquota.WIDGET_TICK"
    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun request(context: Context) {
        val work = OneTimeWorkRequest.Builder(QuotaRefreshWorker::class.java).setConstraints(online).build()
        WorkManager.getInstance(context).enqueueUniqueWork(MANUAL, ExistingWorkPolicy.KEEP, work)
    }

    fun scheduleWidgetAuto(context: Context) {
        val seconds = PollingSettings(context).widgetIntervalSeconds.toLong()
        val alarm = context.getSystemService(AlarmManager::class.java)
        val at = System.currentTimeMillis() + seconds * 1_000L
        val pending = tickIntent(context)
        try {
            alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } catch (_: SecurityException) {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }
    }

    fun cancelWidgetAuto(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(tickIntent(context))
    }

    fun widgetTick(context: Context) {
        if (!PollingSettings(context).widgetAutoRefresh) return
        request(context)
        scheduleWidgetAuto(context)
    }

    private fun tickIntent(context: Context) =
        PendingIntent.getBroadcast(context, 17,
            Intent(context, CodexQuotaWidgetProvider::class.java).setAction(WIDGET_TICK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}

class QuotaRefreshWorker(context: Context, parameters: WorkerParameters) : Worker(context, parameters) {
    override fun doWork(): Result = runCatching {
        val widgetAuto = inputData.getBoolean(QuotaRefreshJob.WIDGET_AUTO, false)
        val runtime = QuotaRuntime.get(applicationContext)
        fun permitted() = !isStopped && (!widgetAuto || runtime.settings.widgetAutoRefresh)
        if (permitted()) runtime.checkBalances(manual = !widgetAuto, widgetAuto = widgetAuto, permitted = ::permitted)
        Result.success()
    }.getOrElse { Result.failure() }
}
