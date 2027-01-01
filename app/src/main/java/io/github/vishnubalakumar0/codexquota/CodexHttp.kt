package io.github.vishnubalakumar0.codexquota

import java.net.URL
import java.net.URLEncoder
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.net.HttpURLConnection
import java.net.InetAddress
import org.json.JSONObject

internal object CodexHttp {
    class HttpException(val status: Int, val retryAfterMs: Long = 0) : Exception()

    fun retryAfter(header: String?, now: Long = System.currentTimeMillis()): Long {
        val value = header?.trim() ?: return 0
        value.toLongOrNull()?.let { return it.coerceIn(0, Long.MAX_VALUE / 1000) * 1000 }
        return runCatching {
            val at = ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME)
            (at.toInstant().toEpochMilli() - now).coerceAtLeast(0)
        }.getOrDefault(0)
    }

    fun form(fields: Map<String, String>) = fields.entries.joinToString("&") {
        it.key + "=" + URLEncoder.encode(it.value, "UTF-8")
    }

    fun usage(credentials: CodexAuth.AuthState): JSONObject {
        val request = open("https://chatgpt.com/backend-api/wham/usage")
        request.setRequestProperty("Authorization", "Bearer ${credentials.accessToken}")
        credentials.accountId?.let { request.setRequestProperty("ChatGPT-Account-Id", it) }
        if (credentials.regulated) request.setRequestProperty("X-OpenAI-Fedramp", "true")
        return execute(request)
    }

    fun authorize(path: String, fields: Map<String, String>): JSONObject {
        val request = open("https://auth.openai.com/$path")
        val asForm = path == "oauth/token"
        val data = if (asForm) form(fields) else JSONObject(fields).toString()
        request.setRequestProperty("Content-Type", if (asForm) "application/x-www-form-urlencoded" else "application/json")
        request.requestMethod = "POST"
        return execute(request, data.toByteArray())
    }

    private fun open(endpoint: String) = (URL(endpoint).openConnection() as HttpURLConnection).apply {
        resolveHost(URL(endpoint).host)
        connectTimeout = 12_000
        readTimeout = 18_000
        instanceFollowRedirects = false
        setRequestProperty("User-Agent", "codex-quota-widget/1.0")
    }

    private fun resolveHost(host: String) {
        var failure: Exception? = null
        repeat(5) { attempt ->
            try {
                InetAddress.getAllByName(host)
                return
            } catch (error: Exception) {
                failure = error
                if (attempt < 4) Thread.sleep(1_000L)
            }
        }
        throw failure ?: java.net.UnknownHostException(host)
    }

    private fun execute(request: HttpURLConnection, payload: ByteArray? = null): JSONObject = try {
        if (payload != null) {
            request.doOutput = true
            request.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            request.outputStream.use { it.write(payload) }
        }
        val code = request.responseCode
        val stream = if (code in 200..299) request.inputStream else request.errorStream
        val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        if (code !in 200..299) throw HttpException(code, retryAfter(request.getHeaderField("Retry-After")))
        JSONObject(body)
    } finally {
        request.disconnect()
    }
}
