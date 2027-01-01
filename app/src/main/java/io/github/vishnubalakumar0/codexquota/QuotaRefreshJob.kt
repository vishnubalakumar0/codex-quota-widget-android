package io.github.vishnubalakumar0.codexquota

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

internal object QuotaRefreshJob {
    const val MANUAL = "user-requested-usage"
    const val WIDGET_AUTO = "widget-auto-usage"
    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun request(context: Context) {
        val work = OneTimeWorkRequest.Builder(QuotaRefreshWorker::class.java).setConstraints(online).build()
        WorkManager.getInstance(context).enqueueUniqueWork(MANUAL, ExistingWorkPolicy.KEEP, work)
    }

    fun scheduleWidgetAuto(context: Context) {
        val minutes = PollingSettings(context).widgetIntervalMinutes.toLong()
        val work = PeriodicWorkRequestBuilder<QuotaRefreshWorker>(minutes, TimeUnit.MINUTES)
            .setInitialDelay(minutes, TimeUnit.MINUTES)
            .setConstraints(online)
            .setInputData(workDataOf(WIDGET_AUTO to true))
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WIDGET_AUTO, ExistingPeriodicWorkPolicy.UPDATE, work)
    }

    fun cancelWidgetAuto(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WIDGET_AUTO)
    }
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
