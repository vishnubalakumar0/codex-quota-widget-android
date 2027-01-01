package io.github.vishnubalakumar0.codexquota

import android.graphics.drawable.AdaptiveIconDrawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.security.KeyStore
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class DeviceAcceptanceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test fun vaultPersistsEncryptedAccountsWithoutTouchingRealStorage() {
        val alias = "device-test-${UUID.randomUUID()}"
        val file = File(context.noBackupFilesDir, "$alias.bin")
        val credentials = CodexAuth.AuthState("sample-access", "sample-refresh", "workspace", "sample-user")
        try {
            val store = AccountStore(context, alias)
            store.change { AccountStore.withAccount(it, credentials) }
            assertEquals(store.read(), AccountStore(context, alias).read())
            assertFalse(String(file.readBytes(), Charsets.ISO_8859_1).contains(credentials.refreshToken))
        } finally {
            file.delete()
            KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry(alias) }
        }
    }

    @Test fun eachWidgetLayoutInflatesWithSeparateAccountsAndAdaptiveIcon() {
        val now = System.currentTimeMillis()
        val samples = (1..5).map { index ->
            val auth = CodexAuth.AuthState("sample", "sample", "$index", "sample-user")
            Account("$index", "Workspace $index", auth, Quota("business",
                WindowQuota(index, deadline = now + 600_000), WindowQuota(index + 1)), now)
        }
        instrumentation.runOnMainSync {
            val icon = context.getDrawable(R.mipmap.ic_launcher) as AdaptiveIconDrawable
            if (Build.VERSION.SDK_INT >= 33) assertNotNull(icon.monochrome)
            val parent = FrameLayout(context)
            for (style in WidgetStyle.entries) {
                val widget = MonitorQuotaWidget.build(context, samples, 700, now = now, style = style,
                    device = DeviceUsage(62, 48))
                    .apply(context, parent) as ViewGroup
                assertEquals("Workspace 1", widget.findViewById<TextView>(R.id.monitor_name_1).text.toString())
                assertEquals("Workspace 5", widget.findViewById<TextView>(R.id.monitor_name_5).text.toString())
                val stats = widget.findViewById<TextView>(R.id.monitor_device_usage)
                assertTrue(stats.text.contains("RAM 62%"))
                assertTrue(stats.text.contains("48%"))
            }
        }
    }

    @Test fun narrowWidgetHeaderKeepsVisibleControlsApart() {
        instrumentation.runOnMainSync {
            val widget = MonitorQuotaWidget.build(context, emptyList(), 164, width = 180)
                .apply(context, FrameLayout(context))
            val density = context.resources.displayMetrics.density
            fun exact(dp: Int) = View.MeasureSpec.makeMeasureSpec((dp * density).toInt(), View.MeasureSpec.EXACTLY)
            widget.measure(exact(180), exact(164))
            widget.layout(0, 0, widget.measuredWidth, widget.measuredHeight)
            val buttons = listOf(R.id.monitor_style, R.id.monitor_auto, R.id.monitor_settings, R.id.monitor_refresh)
                .map { widget.findViewById<View>(it) }
            for ((index, pair) in buttons.zipWithNext().withIndex()) {
                val (left, right) = pair
                val gap = if (index == 0) 10 else 12
                assertTrue(right.left - left.right >= (gap * density).toInt())
            }
            assertFalse(widget.performClick())
        }
    }
}
