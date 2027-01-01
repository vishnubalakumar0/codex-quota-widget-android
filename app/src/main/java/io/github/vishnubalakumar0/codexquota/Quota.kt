package io.github.vishnubalakumar0.codexquota

import org.json.JSONObject
import kotlin.math.roundToInt

internal data class WindowQuota(
    val used: Int,
    val reset: String = "",
    val deadline: Long? = null,
    val seconds: Long? = null
)

internal data class Quota(
    val plan: String,
    val primary: WindowQuota?,
    val weekly: WindowQuota?,
    val monthly: WindowQuota? = null
)

internal class QuotaUnavailableException : Exception()

internal fun JSONObject.string(key: String): String? =
    (opt(key) as? String)?.trim()?.takeIf(String::isNotEmpty)

/** The service sometimes returns a weekly-only account in primary_window. */
internal fun parseQuota(payload: JSONObject, received: Long = System.currentTimeMillis()): Quota {
    val limits = payload.optJSONObject("rate_limit") ?: payload.optJSONObject("rateLimit") ?: payload
    fun decode(json: JSONObject?): WindowQuota? {
        json ?: return null
        val usage = json.optDouble("used_percent", json.optDouble("usedPercent", Double.NaN))
        if (!usage.isFinite() || usage !in 0.0..100.0) return null
        val epoch = json.optLong("reset_at",
            json.optLong("resets_at", json.optLong("resetsAt", json.optLong("resetAt"))))
        val relative = json.optLong("reset_after_seconds", -1L)
        val deadline = when {
            epoch in 1L..9_999_999_999L -> epoch * 1000
            epoch in 10_000_000_000L..253_402_300_799_999L -> epoch
            relative in 0L..31_622_400L -> received + relative * 1000
            else -> null
        }
        val seconds = json.optLong("limit_window_seconds", json.optLong("window_duration_seconds"))
        val minutes = json.optLong("windowDurationMins", json.optLong("window_duration_mins"))
        return WindowQuota(usage.roundToInt(), deadline = deadline,
            seconds = seconds.takeIf { it > 0 } ?: minutes.takeIf { it in 1..527_040 }?.times(60))
    }

    var short: WindowQuota? = null
    var week = decode(limits.optJSONObject("weekly_window") ?: limits.optJSONObject("weeklyWindow"))
    for ((snake, camel) in listOf("primary_window" to "primary", "secondary_window" to "secondary")) {
        val item = decode(limits.optJSONObject(snake) ?: limits.optJSONObject(camel)) ?: continue
        val duration = item.seconds
        val belongsToWeek = when {
            duration != null -> duration > 86_400
            camel == "secondary" -> true
            else -> (item.deadline ?: received) - received > 28_800_000
        }
        if (belongsToWeek) {
            if (week == null) week = item
        } else if (short == null) short = item
    }
    val month = decode(limits.optJSONObject("monthly_window") ?: limits.optJSONObject("monthlyWindow"))
        ?: decode(payload.optJSONObject("monthly_window") ?: payload.optJSONObject("monthlyWindow"))
        ?: decode(payload.optJSONObject("monthly_rate_limit")?.optJSONObject("primary_window"))
    if (short == null && week == null && month == null) throw QuotaUnavailableException()
    return Quota(payload.string("plan_type") ?: payload.string("planType") ?: "Codex", short, week, month)
}

internal object QuotaPresentation {
    data class Pace(val expectedUsed: Double, val projected: Double)
    data class Window(
        val label: String,
        val used: Int,
        val deadline: Long?,
        val expired: Boolean,
        val resetText: String,
        val pace: Pace?
    ) {
        val remaining get() = 100 - used
        val text get() = "$remaining% remaining"
        val forecastText get() = pace?.let { "Projected use: ${it.projected.roundToInt()}%" }
            ?: "Forecast unavailable"
        val paceText get() = pace?.let { "Even pace: ${it.expectedUsed.roundToInt()}% used" }.orEmpty()
    }

    data class Card(val windows: List<Window>, val stale: Boolean)

    fun card(account: Account, now: Long = System.currentTimeMillis()): Card {
        val age = now - account.fetchedAt
        val data = account.quota?.takeIf { account.fetchedAt > 0 && age <= 604_800_000L }
        fun present(label: String, entry: WindowQuota?, fallbackSeconds: Long?): Window? {
            entry ?: return null
            val idle = label == "5h" && entry.used == 0
            val deadline = entry.deadline?.takeUnless { idle }
            val overdue = deadline != null && deadline <= now
            val status = when {
                idle -> "Standby"
                overdue -> "Reset due"
                deadline == null -> "Reset unknown"
                else -> "Resets"
            }
            val duration = entry.seconds ?: fallbackSeconds
            val pace = if (!overdue && duration != null && duration > 0 && deadline != null) {
                val fraction = 1 - (deadline - account.fetchedAt) / (duration * 1000.0)
                if (fraction > 0 && fraction < 1) Pace(100 * fraction, entry.used / fraction) else null
            } else null
            return Window(label, entry.used, deadline, overdue, status, pace)
        }
        return Card(listOfNotNull(
            present("5h", data?.primary, 18_000),
            present("Week", data?.weekly, 604_800),
            present("Month", data?.monthly, null)
        ), age >= 3_600_000L || account.error != null || account.authExpired)
    }
}
