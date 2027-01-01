package io.github.vishnubalakumar0.codexquota

import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.Chronometer
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : QuotaActivity() {
    private val runtime by lazy { QuotaRuntime.get(this) }
    private val login get() = runtime.login
    private val render: () -> Unit = { display() }
    private lateinit var content: LinearLayout
    private val expanded = mutableSetOf<String>()
    private val readings = mutableMapOf<Pair<String, String>, Int>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        content = page()
        setContentView(ScrollView(this).apply { addView(content) })
        content.enter()
    }

    override fun onStart() {
        super.onStart()
        runtime.observers.add(render)
        runCatching { login.resumePending() }
        display()
        runtime.polling.start()
    }

    override fun onStop() {
        runtime.observers.remove(render)
        if (runtime.observers.isEmpty()) runtime.polling.stop()
        super.onStop()
    }

    private fun display() = with(content) {
        removeAllViews()
        addView(row().apply {
            addView(ImageView(context).apply { setImageResource(R.mipmap.ic_launcher) }, dp(44), dp(44))
            part(label(getString(R.string.app_name), 22, ink, true), 12)
            addView(button("?", click = ::help).apply { contentDescription = "Help and diagnostics" }, dp(48), dp(48))
        })
        val state = runCatching { runtime.store.read() }.getOrElse {
            addView(label("Secure storage unavailable. Unlock your phone and reopen the app.", 16,
                getColor(R.color.quota_warning)))
            return@with
        }
        val accounts = state.accounts
        if (accounts.isNotEmpty()) {
            val interval = runtime.settings.intervalSeconds
            val mode = if (interval == 0) "Manual" else "Every ${interval}s while open"
            addView(label("${accounts.size} of 5 accounts  ·  $mode"))
            addView(row().apply {
                val busy = runtime.refreshing
                part(button(if (busy) "Refreshing…" else "Refresh", true) {
                    QuotaRefreshJob.request(applicationContext)
                    toast("Refresh requested")
                }.apply { isEnabled = !busy; alpha = if (busy) .65f else 1f })
                part(button("Add widget", click = ::pin), 8)
            })
            addView(button(if (interval == 0) "Turn on auto refresh" else "Turn off auto refresh") {
                runtime.toggleAuto()
            })
        }
        addView(connection(accounts.size, state.pending))
        accounts.forEach { addView(accountPanel(it)) }
        addView(button("Settings") { startActivity(Intent(this@MainActivity, WidgetSettingsActivity::class.java)) })
        addView(label("Usage comes directly from ChatGPT. Only sign in to accounts you control.", 13))
    }

    private fun connection(count: Int, pending: DeviceAttempt?) = card().apply {
        login.message?.let { addView(label(it, 14, getColor(R.color.quota_warning))) }
        when {
            pending != null -> {
                addView(label("Approve your device", 20, ink, true))
                addView(label("Enter this code on the OpenAI sign-in page. Keep the code private."))
                addView(label(pending.code, 28, accent).apply {
                    gravity = Gravity.CENTER
                    typeface = Typeface.MONOSPACE
                    setTextIsSelectable(true)
                })
                addView(button("Open verification page", true) { browse(CodexAuth.DEVICE_PAGE) })
                addView(label("Waiting for approval until ${stamp(pending.expires)}"))
            }
            login.browserActive -> {
                addView(label("Waiting for browser approval", 18, ink, true))
                addView(label("Use your own devices. Keep the sign-in link and final address private."))
                login.link?.let { address ->
                    addView(button("Open browser", true) { browse(address) })
                    addView(button("Share browser sign-in link") { share(address) })
                    addView(button("Paste callback link", click = ::paste))
                }
            }
            login.deviceActive -> addView(label("Requesting a device code…"))
            count == 0 -> {
                addView(label("Check your Codex limits", 22, ink, true))
                addView(label("See your five-hour and weekly allowance, with reset times for each workspace."))
                addView(button("Sign in with ChatGPT", true) { browser(false) })
                addView(button("Sign in on another phone") { browser(true) })
                addView(button("Use a device code instead") { login.startDevice() })
            }
            else -> addView(button(if (count == 5) "Reconnect" else "Add account", click = ::chooseLogin))
        }
        if (login.busy || pending != null) addView(button("Cancel sign-in") { login.cancel() })
    }

    private fun chooseLogin() {
        val options = arrayOf("Sign in with ChatGPT", "Sign in on another phone", "Use a device code instead")
        AlertDialog.Builder(this).setTitle("Connect a workspace").setItems(options) { _, i ->
            if (i == 2) login.startDevice() else browser(i == 1)
        }.show()
    }

    private fun browser(otherPhone: Boolean) {
        login.startBrowser { url ->
            runOnUiThread {
                if (!otherPhone && !isFinishing && !isDestroyed && login.link == url) browse(url)
            }
        }
    }

    private fun browse(url: String) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            .onFailure { toast("Open a browser to complete sign-in.") }
    }

    private fun share(url: String) {
        val message = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
        runCatching { startActivity(Intent.createChooser(message, "Send privately to your other device")) }
            .onFailure { toast("No sharing app available.") }
    }

    private fun paste() {
        val field = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            isSaveEnabled = false
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            filters = arrayOf(InputFilter.LengthFilter(16_384))
            hint = "Final browser address"
        }
        val dialog = AlertDialog.Builder(this).setTitle("Paste callback link")
            .setMessage("Paste the complete address from the browser you just used.")
            .setView(field).setNegativeButton("Cancel", null).setPositiveButton("Connect", null).create()
        dialog.setOnDismissListener { field.text.clear() }
        dialog.show()
        dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if (login.paste(field.text.toString())) dialog.dismiss()
            else field.error = "Use the final address for this sign-in attempt."
        }
    }

    private fun accountPanel(account: Account) = card().apply {
        val now = System.currentTimeMillis()
        val data = QuotaPresentation.card(account, now)
        addView(row().apply {
            part(label(account.name, 18, ink, true).apply {
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
            addView(button("⋯") { manage(account) }.apply {
                contentDescription = "Manage ${account.name}"
                textSize = 22f
            }, dp(48), dp(48))
        })
        val updated = if (account.fetchedAt == 0L) "No successful refresh" else "Updated ${stamp(account.fetchedAt)}"
        val status = when {
            account.authExpired -> "Sign in again"
            account.error != null && account.nextAttemptAt > now -> "${account.error} · Retry after ${stamp(account.nextAttemptAt)}"
            account.error != null -> account.error
            data.windows.any { it.expired } -> "Reset due · Refresh to check"
            account.fetchedAt > 0 && data.stale -> "Stale · Refresh to check"
            else -> null
        }
        addView(label(updated, 13).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        if (status != null) addView(label(status, 14, getColor(R.color.quota_warning)))
        if (data.windows.isEmpty()) {
            addView(label("Quota unavailable. Tap Refresh for a new reading."))
            return@apply
        }
        val main = data.windows.filter { it.label != "Month" }
        val stack = resources.configuration.screenWidthDp / resources.configuration.fontScale < 320
        if (stack) main.forEach { addView(metric(account, it, now)) }
        else if (main.isNotEmpty()) addView(row().apply {
            main.forEachIndexed { index, value -> part(metric(account, value, now), if (index == 0) 0 else 6) }
        })
        data.windows.find { it.label == "Month" }?.let { addView(metric(account, it, now)) }
        val details = label(data.windows.joinToString("\n\n") {
            "${it.label} · ${it.used}% used\n${it.forecastText}" + if (it.pace != null) "\n${it.paceText}" else ""
        }).apply { visibility = if (account.id in expanded) View.VISIBLE else View.GONE }
        addView(button("Usage forecast") {
            if (!expanded.add(account.id)) expanded.remove(account.id)
            details.visibility = if (account.id in expanded) View.VISIBLE else View.GONE
        })
        addView(details)
    }

    private fun metric(owner: Account, value: QuotaPresentation.Window, now: Long) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        val color = if (value.label == "5h") accent else getColor(R.color.quota_week)
        val name = when (value.label) { "5h" -> "5 hours"; "Week" -> "Weekly"; else -> "Monthly" }
        addView(label(name, 16, color, true))
        val from = readings.put(owner.id to value.label, value.remaining) ?: 0
        addView(UsageDial(context, owner.name, value, color, from), MATCH_PARENT, dp(126))
        val at = value.deadline
        if (at != null && !value.expired) {
            addView(Chronometer(context).apply {
                base = SystemClock.elapsedRealtime() + (at - now)
                isCountDown = true
                typeface = Typeface.MONOSPACE
                setTextColor(ink)
                includeFontPadding = false
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                    topMargin = dp(2)
                }
                setOnChronometerTickListener {
                    if (it.base <= SystemClock.elapsedRealtime()) {
                        it.stop()
                        it.text = "Reset due"
                    }
                }
                start()
            })
        } else addView(label(value.resetText, 14, ink).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        })
        if (at != null) addView(label(stamp(at), 13).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        })
    }

    private fun manage(account: Account) {
        AlertDialog.Builder(this).setTitle(account.name)
            .setItems(arrayOf("Rename", "Reconnect", "Remove")) { _, i ->
                when (i) {
                    0 -> {
                        val name = EditText(this).apply {
                            setSingleLine(true)
                            filters = arrayOf(InputFilter.LengthFilter(40))
                            setText(account.name)
                            selectAll()
                        }
                        AlertDialog.Builder(this).setTitle("Widget name").setView(name)
                            .setPositiveButton("Save") { _, _ -> update { rename(account.id, name.text.toString()) } }
                            .setNegativeButton("Cancel", null).show()
                    }
                    1 -> chooseLogin()
                    else -> AlertDialog.Builder(this).setTitle("Remove ${account.name}?")
                        .setMessage("This deletes the saved sign-in and usage from this device.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Remove") { _, _ -> update { forget(account.id) } }.show()
                }
            }.show()
    }

    private fun update(change: AccountStore.() -> Unit) {
        runCatching { runtime.store.change() }.onFailure { toast("Could not save changes.") }
        runtime.redraw()
    }

    private fun pin() {
        val widgets = AppWidgetManager.getInstance(this)
        val provider = ComponentName(this, CodexQuotaWidgetProvider::class.java)
        if (!widgets.isRequestPinAppWidgetSupported || !widgets.requestPinAppWidget(provider, null, null)) {
            toast("Long-press the home screen and choose Widgets → Codex Usage Tracker.")
        }
    }

    private fun help() {
        AlertDialog.Builder(this).setTitle("Reading your quota")
            .setMessage("The dials show your remaining allowance. Standby means the five-hour window reported zero usage. Refresh after a reset to check the new balance.\n\nThe dashboard refreshes once when you open it, then only refreshes while it is visible. Widget Auto is separate and can check in the background at the interval chosen in widget settings. Resize the widget vertically for more accounts.")
            .setPositiveButton("Close", null)
            .setNeutralButton("Diagnostics") { _, _ ->
                AlertDialog.Builder(this).setTitle("Diagnostics")
                    .setMessage(runtime.diagnostics().ifBlank { "No recent checks." })
                    .setPositiveButton("Close", null).setNeutralButton("Clear") { _, _ -> runtime.clearDiagnostics() }.show()
            }.show()
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    private fun stamp(at: Long) = SimpleDateFormat("d MMM, h:mm a", Locale.US).format(Date(at))
}
