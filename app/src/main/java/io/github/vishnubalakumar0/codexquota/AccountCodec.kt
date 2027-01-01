package io.github.vishnubalakumar0.codexquota

import org.json.JSONArray
import org.json.JSONObject

internal data class DeviceAttempt(val code: String, val handle: String, val delaySeconds: Int, val expires: Long) {
    override fun toString() = "DeviceAttempt(redacted)"
}

internal data class Account(
    val id: String,
    val name: String,
    val auth: CodexAuth.AuthState,
    val quota: Quota? = null,
    val fetchedAt: Long = 0,
    val nextAttemptAt: Long = 0,
    val failureCount: Int = 0,
    val authExpired: Boolean = false,
    val error: String? = null
)

internal data class AccountState(
    val accounts: List<Account> = emptyList(),
    val pending: DeviceAttempt? = null
)

internal object AccountCodec {
    private fun WindowQuota.json() = JSONObject().put("used", used).put("reset", reset)
        .put("until", deadline).put("seconds", seconds)

    private fun JSONObject.window(key: String) = optJSONObject(key)?.let { item ->
        WindowQuota(item.getInt("used"), item.optString("reset"),
            item.optLong("until").takeIf { it > 0 }, item.optLong("seconds").takeIf { it > 0 })
    }

    fun encode(state: AccountState): String {
        val records = JSONArray()
        for (account in state.accounts) {
            val row = JSONObject()
            with(account) {
                row.put("key", id).put("label", name).put("sampled", fetchedAt)
                row.put("until", nextAttemptAt).put("failures", failureCount)
                row.put("reconnect", authExpired).put("notice", error)
                row.put("access", auth.accessToken).put("rotation", auth.refreshToken)
                row.put("user", auth.subject).put("space", auth.accountId)
                row.put("mail", auth.email).put("restricted", auth.regulated)
                quota?.let {
                    row.put("tier", it.plan).put("short", it.primary?.json())
                        .put("week", it.weekly?.json()).put("month", it.monthly?.json())
                }
            }
            records.put(row)
        }
        val document = JSONObject().put("schema", 1).put("profiles", records)
        state.pending?.let {
            document.put("device", JSONObject().put("code", it.code).put("handle", it.handle)
                .put("expires", it.expires).put("interval", it.delaySeconds))
        }
        return document.toString()
    }

    fun decode(text: String): AccountState {
        val document = JSONObject(text)
        require(document.getInt("schema") == 1)
        val profiles = document.getJSONArray("profiles")
        val accounts = List(profiles.length()) { i ->
            val row = profiles.getJSONObject(i)
            val session = CodexAuth.AuthState(row.getString("access"), row.getString("rotation"),
                row.string("space"), row.string("user"), row.string("mail"), row.optBoolean("restricted"))
            val quota = row.string("tier")?.let {
                Quota(it, row.window("short"), row.window("week"), row.window("month"))
            }
            Account(row.getString("key"), row.getString("label"), session, quota,
                row.getLong("sampled"), row.getLong("until"), row.getInt("failures"),
                row.getBoolean("reconnect"), row.string("notice"))
        }
        val attempt = document.optJSONObject("device")?.let {
            DeviceAttempt(it.getString("code"), it.getString("handle"), it.getInt("interval"), it.getLong("expires"))
        }
        return AccountState(accounts, attempt)
    }
}
