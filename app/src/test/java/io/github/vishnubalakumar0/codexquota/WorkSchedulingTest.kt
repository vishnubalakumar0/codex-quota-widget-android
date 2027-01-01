package io.github.vishnubalakumar0.codexquota

import android.content.Context
import android.content.Intent
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Assert.*
import org.junit.Before
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkSchedulingTest {
    @After fun closeDatabase() { WorkManagerTestInitHelper.closeWorkDatabase() }
    private val context: Context get() = RuntimeEnvironment.getApplication()
    @Before fun initialize() {
        context.getSharedPreferences("polling", Context.MODE_PRIVATE).edit().clear().commit()
        WorkManagerTestInitHelper.initializeTestWorkManager(context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build())
    }
    @Test fun freshInstallUsesManualModeWithOneRefreshOnOpenAndNoPeriodicWork() {
        val settings = PollingSettings(context)
        assertEquals(0, settings.intervalSeconds)
        assertTrue(settings.refreshOnOpen)
        val manager = WorkManager.getInstance(context)
        assertTrue(manager.getWorkInfosByTag(QuotaRefreshWorker::class.java.name).get().isEmpty())
        assertTrue(manager.getWorkInfosForUniqueWork(QuotaRefreshJob.MANUAL).get().isEmpty())
    }

    @Test fun widgetRefreshEnqueuesUniqueNetworkConstrainedWorkWithoutLaunchingApp() {
        val intent = Intent(context, CodexQuotaWidgetProvider::class.java)
            .setAction(CodexQuotaWidgetProvider.ACTION_REFRESH)
        repeat(2) { CodexQuotaWidgetProvider().onReceive(context, intent) }
        val work = WorkManager.getInstance(context).getWorkInfosForUniqueWork(QuotaRefreshJob.MANUAL).get()
        assertEquals(1, work.count { !it.state.isFinished })
        assertEquals(WorkInfo.State.ENQUEUED, work.single().state)
    }

    @Test fun widgetDeviceUpdateDoesNotEnqueueQuotaWork() {
        val provider = CodexQuotaWidgetProvider()
        provider.onReceive(context, Intent(context, CodexQuotaWidgetProvider::class.java)
            .setAction(CodexQuotaWidgetProvider.ACTION_DEVICE_STATS))
        val manager = WorkManager.getInstance(context)
        provider.onUpdate(context, manager = android.appwidget.AppWidgetManager.getInstance(context),
            widgetIds = intArrayOf())
        assertTrue(manager.getWorkInfosByTag(QuotaRefreshWorker::class.java.name).get().isEmpty())
        assertTrue(manager.getWorkInfosForUniqueWork(QuotaRefreshJob.MANUAL).get().isEmpty())
    }

    @Test fun enablingAutoFromHomeScreenRequestsOneRefreshWithoutStartingPeriodicWork() {
        val provider = CodexQuotaWidgetProvider()
        val action = Intent(context, CodexQuotaWidgetProvider::class.java)
            .setAction(CodexQuotaWidgetProvider.ACTION_AUTO)
        val runtime = QuotaRuntime.get(context)
        runtime.polling.stop()
        runtime.settings.intervalSeconds = 60
        val manager = WorkManager.getInstance(context)
        provider.onReceive(context, action)
        assertEquals(0, runtime.settings.intervalSeconds)
        assertTrue(manager.getWorkInfosForUniqueWork(QuotaRefreshJob.MANUAL).get().isEmpty())

        provider.onReceive(context, action)
        assertEquals(60, runtime.settings.intervalSeconds)
        assertFalse(runtime.polling.active)
        val queued = manager.getWorkInfosForUniqueWork(QuotaRefreshJob.MANUAL).get().single()
        assertEquals(WorkInfo.State.ENQUEUED, queued.state)
        assertNull(queued.periodicityInfo)
    }

    @Test fun settingsAndAccountCountSurviveRecreation() {
        PollingSettings(context).apply {
            intervalSeconds = 10
            refreshOnOpen = false
            setAccountLimit(42, 3)
        }
        val restored = PollingSettings(context)
        assertEquals(10, restored.intervalSeconds)
        assertFalse(restored.refreshOnOpen)
        assertEquals(3, restored.accountLimit(42))
        assertEquals(5, restored.accountLimit(43))
        assertThrows(IllegalArgumentException::class.java) { restored.intervalSeconds = 1 }
    }
}
