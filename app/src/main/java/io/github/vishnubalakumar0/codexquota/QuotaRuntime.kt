package io.github.vishnubalakumar0.codexquota

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.Executors
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicBoolean

internal class QuotaRuntime private constructor(private val app: Context) {
    val store = AccountStore(app)
    val settings = PollingSettings(app)
    private val ui = Handler(Looper.getMainLooper())
    private val background = Executors.newSingleThreadExecutor()
    private val queued = AtomicBoolean()
    private val active = AtomicInteger()
    val refreshing get() = active.get() > 0
    val observers = CopyOnWriteArraySet<() -> Unit>()
    val polling = ForegroundPolling(ui, { settings.intervalSeconds }, { settings.refreshOnOpen },
        ::request, ::redraw)
    val login = LoginCoordinator(store, ::redraw, connected = {
        if (settings.refreshOnOpen) request()
    })
    private val repository = QuotaRepository(store, notifyChange = ::redraw)
    private val history = app.getSharedPreferences("diagnostics", Context.MODE_PRIVATE)

    fun toggleAuto() {
        settings.toggleAuto()
        polling.reschedule(checkNow = true)
        redraw()
    }

    fun redraw() {
        ui.post {
            runCatching { MonitorQuotaWidget.renderAll(app, refreshing) }
            observers.forEach { it() }
        }
    }

    fun diagnostics() = history.getString("events", "").orEmpty()
    @Synchronized fun clearDiagnostics() = history.edit().clear().apply()

    @Synchronized
    private fun recordCheck(event: String) {
        val stamp = DateFormat.getTimeInstance(DateFormat.SHORT, java.util.Locale.US).format(Date())
        history.edit().putString("events", ("$stamp  $event\n" + diagnostics())
            .lineSequence().take(30).joinToString("\n")).apply()
    }

    private fun request() {
        if (!queued.compareAndSet(false, true)) return
        background.execute {
            try {
                if (polling.active) runCatching { checkBalances(false) { polling.active } }
            } finally {
                queued.set(false)
            }
        }
    }

    fun checkBalances(manual: Boolean, widgetAuto: Boolean = false, permitted: () -> Boolean) {
        active.incrementAndGet()
        redraw()
        try {
            repository.refreshAll(manual, permitted)
        } finally {
            active.decrementAndGet()
            recordCheck(when {
                widgetAuto -> "Widget Auto check finished"
                manual -> "Manual check finished"
                else -> "In-app check finished"
            })
            redraw()
        }
    }

    companion object {
        @android.annotation.SuppressLint("StaticFieldLeak") // Only the application context is retained.
        private var runtime: QuotaRuntime? = null
        @Synchronized fun get(context: Context): QuotaRuntime {
            val existing = runtime
            if (existing != null) return existing
            return QuotaRuntime(context.applicationContext).also { runtime = it }
        }
    }
}
