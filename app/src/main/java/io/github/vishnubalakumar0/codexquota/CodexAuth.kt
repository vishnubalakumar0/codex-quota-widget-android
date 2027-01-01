package io.github.vishnubalakumar0.codexquota

import java.util.Base64
import org.json.JSONObject

/** Public OAuth client identifier. User credentials only come from the token endpoint. */
internal object CodexAuth : QuotaClient {
    private const val CLIENT = "app_EMoamEEZ73f0CkXaXp7hrann"
    const val DEVICE_PAGE = "https://auth.openai.com/codex/device"

    data class AuthState(
        val accessToken: String,
        val refreshToken: String,
        val accountId: String?,
        val subject: String?,
        val email: String? = null,
        val regulated: Boolean = false
    ) {
        val identity get() = accountId to subject
        override fun toString() = "AuthState(redacted)"
    }

    fun browserUrl(redirect: String, state: String, challenge: String): String =
        "https://auth.openai.com/oauth/authorize?" + CodexHttp.form(mapOf(
            "client_id" to CLIENT,
            "response_type" to "code",
            "code_challenge_method" to "S256",
            "code_challenge" to challenge,
            "state" to state,
            "redirect_uri" to redirect,
            "scope" to "openid profile email offline_access",
            "codex_cli_simplified_flow" to "true",
            "id_token_add_organizations" to "true"
        ))

    fun exchangeCode(code: String, redirect: String, verifier: String) = tokens(mapOf(
        "code_verifier" to verifier, "code" to code, "redirect_uri" to redirect,
        "grant_type" to "authorization_code"
    ))

    override fun refresh(auth: AuthState) = tokens(mapOf(
        "refresh_token" to auth.refreshToken, "grant_type" to "refresh_token"
    ), auth)

    private fun tokens(form: Map<String, String>, previous: AuthState? = null): AuthState {
        val reply = CodexHttp.authorize("oauth/token", form + ("client_id" to CLIENT))
        return credentials(reply, previous)
    }

    fun credentials(reply: JSONObject, previous: AuthState? = null): AuthState {
        val access = requireNotNull(reply.string("access_token"))
        val refresh = requireNotNull(reply.string("refresh_token") ?: previous?.refreshToken)
        // Profile hints from the HTTPS token response are used for labels and account isolation.
        val claims = listOfNotNull(reply.string("id_token"), access).mapNotNull { token ->
            runCatching {
                val encoded = token.split('.', limit = 3)[1]
                JSONObject(String(Base64.getUrlDecoder().decode(encoded), Charsets.UTF_8))
            }.getOrNull()
        }
        val profile = claims.firstNotNullOfOrNull { it.optJSONObject("https://api.openai.com/auth") }
        val workspace = profile?.string("chatgpt_account_id") ?: previous?.accountId
        val person = profile?.string("chatgpt_user_id")
            ?: claims.firstNotNullOfOrNull { it.string("sub") } ?: previous?.subject
        require(workspace != null || person != null)
        return AuthState(access, refresh, workspace, person,
            claims.firstNotNullOfOrNull { it.string("email") } ?: previous?.email,
            profile?.optBoolean("chatgpt_account_is_fedramp", previous?.regulated ?: false)
                ?: previous?.regulated ?: false)
    }

    fun deviceRequest(): DeviceAttempt {
        val data = CodexHttp.authorize("api/accounts/deviceauth/usercode", mapOf("client_id" to CLIENT))
        return DeviceAttempt(
            requireNotNull(data.string("user_code") ?: data.string("usercode")),
            requireNotNull(data.string("device_auth_id") ?: data.string("deviceAuthId")),
            data.optInt("interval", 5).coerceIn(1, 60), System.currentTimeMillis() + 900_000
        )
    }

    fun deviceResult(attempt: DeviceAttempt): AuthState? {
        val granted = try {
            CodexHttp.authorize("api/accounts/deviceauth/token",
                mapOf("user_code" to attempt.code, "device_auth_id" to attempt.handle))
        } catch (error: CodexHttp.HttpException) {
            if (error.status == 403 || error.status == 404) return null
            throw error
        }
        return exchangeCode(granted.getString("authorization_code"),
            "https://auth.openai.com/deviceauth/callback", granted.getString("code_verifier"))
    }

    override fun fetch(auth: AuthState): Quota {
        val response = CodexHttp.usage(auth)
        val workspace = response.string("account_id")
        require(workspace == null || auth.accountId == null || workspace == auth.accountId)
        return parseQuota(response)
    }
}
