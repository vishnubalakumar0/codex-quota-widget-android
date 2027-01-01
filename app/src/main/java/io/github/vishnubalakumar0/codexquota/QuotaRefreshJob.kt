package io.github.vishnubalakumar0.codexquota

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters

internal object QuotaRefreshJob {
    const val MANUAL = "user-requested-usage"
    fun request(context: Context) {
        val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val work = OneTimeWorkRequest.Builder(QuotaRefreshWorker::class.java).setConstraints(online).build()
        WorkManager.getInstance(context).enqueueUniqueWork(MANUAL, ExistingWorkPolicy.KEEP, work)
    }
}

class QuotaRefreshWorker(context: Context, parameters: WorkerParameters) : Worker(context, parameters) {
    override fun doWork(): Result = runCatching {
        QuotaRuntime.get(applicationContext).checkBalances(true) { !isStopped }
        Result.success()
    }.getOrElse { Result.failure() }
}
