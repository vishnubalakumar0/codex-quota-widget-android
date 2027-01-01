package io.github.vishnubalakumar0.codexquota

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class QuotaTest {
    private val now = 2_000_000_000_000L

    @Test fun weeklyOnlyAndExplicitMonthlyWindowsDoNotFabricateFiveHourQuota() {
        val response = JSONObject("""
            {
              "plan_type": "business",
              "rate_limit": {
                "primary_window": {
                  "used_percent": 32.4, "limit_window_seconds": 604800, "reset_at": 2000014400
                },
                "monthly_window": {"used_percent": 19, "reset_after_seconds": 120}
              }
            }
        """.trimIndent())
        val quota = parseQuota(response, now)
        assertNull(quota.primary)
        assertEquals(32, quota.weekly?.used)
        assertEquals(now + 14_400_000L, quota.weekly?.deadline)
        assertEquals(now + 120_000L, quota.monthly?.deadline)

        response.getJSONObject("rate_limit").remove("monthly_window")
        assertNull(parseQuota(response, now).monthly)
    }

    @Test fun standbyAndExpiredWindowsAreShownWithoutPredictingARefill() {
        val quota = Quota("business", WindowQuota(0, deadline = now + 600_000),
            WindowQuota(35, deadline = now - 1))
        val sample = account(now = now - 120_000).copy(quota = quota)
        val windows = QuotaPresentation.card(sample, now).windows
        assertEquals("Standby", windows.first().resetText)
        assertNull(windows.first().deadline)
        assertEquals(65, windows.last().remaining)
        assertTrue(windows.last().expired)
        assertNull(windows.last().pace)
        assertTrue(QuotaPresentation.card(sample, now + 604_800_000L).windows.isEmpty())
    }

    @Test fun reconnectPreservesEachWorkspacesIndependentSnapshot() {
        var state = AccountState()
        for (id in 1..5) state = AccountStore.withAccount(state, auth("$id"))
        val first = state.accounts.first().copy(name = "Personal label",
            quota = Quota("business", null, WindowQuota(18)), fetchedAt = now, authExpired = true)
        state = state.copy(accounts = listOf(first) + state.accounts.drop(1))
        assertThrows(IllegalArgumentException::class.java) { AccountStore.withAccount(state, auth("six")) }
        val rotated = auth("1").copy(accessToken = "sample-new-access")
        val reconnected = AccountStore.withAccount(state, rotated)
        assertEquals(state.accounts.drop(1), reconnected.accounts.drop(1))
        assertEquals(first.copy(auth = rotated, authExpired = false), reconnected.accounts.first())
        assertEquals(reconnected, AccountCodec.decode(AccountCodec.encode(reconnected)))
    }
}
