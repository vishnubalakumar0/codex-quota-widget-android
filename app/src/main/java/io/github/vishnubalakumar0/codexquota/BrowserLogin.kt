package io.github.vishnubalakumar0.codexquota

import java.io.Closeable
import java.io.IOException
import java.net.BindException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.SocketException
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.TimeUnit

/** One system-browser OAuth attempt. No cookies, verifier or callback URL are persisted. */
internal class BrowserLogin(
    private val exchange: (String, String, String) -> CodexAuth.AuthState = CodexAuth::exchangeCode,
) : Closeable {
    private val server = ServerSocket()
    private val random = SecureRandom()
    private val encoder = Base64.getUrlEncoder().withoutPadding()
    private fun nonce() = encoder.encodeToString(ByteArray(32).also(random::nextBytes))
    private val state = nonce()
    private val verifier = nonce()
    private val host get() = "127.0.0.1:${server.localPort}"
    private val redirect get() = "http://$host/auth/callback"
    private var submittedCode: String? = null
    private var claimed = false

    @Synchronized fun submitCallback(url: String): Boolean {
        if (claimed || server.isClosed || !server.isBound || url.length > 16_384) return false
        val prefix = "$redirect?"
        val link = url.trim()
        if (!link.startsWith(prefix) || '#' in link) return false
        val params = runCatching { parseQuery(link.removePrefix(prefix)) }.getOrNull() ?: return false
        val code = params["code"]
        if (params["state"] != state || "error" in params || code.isNullOrBlank()) return false
        claimed = true
        submittedCode = code
        close()
        return true
    }

    fun launch(open: (String) -> Unit) {
        val loopback = InetAddress.getByName("127.0.0.1")
        try {
            server.bind(java.net.InetSocketAddress(loopback, 1455))
        } catch (_: BindException) {
            server.bind(java.net.InetSocketAddress(loopback, 1457))
        }
        val challenge = encoder.encodeToString(MessageDigest.getInstance("SHA-256")
            .digest(verifier.toByteArray(Charsets.US_ASCII)))
        open(CodexAuth.browserUrl(redirect, state, challenge))
    }

    fun awaitLogin(timeoutMs: Long = 600_000): CodexAuth.AuthState {
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)
        val uri = redirect
        while (true) {
            val remaining = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime())
            if (remaining <= 0) throw SocketTimeoutException()
            val socket = try {
                server.soTimeout = remaining.toInt()
                server.accept()
            } catch (e: SocketException) {
                val pasted = synchronized(this) { submittedCode } ?: throw e
            return exchangeWithRetry(pasted, uri, verifier)
            }
            val code = socket.use {
                val params = runCatching { readCallback(socket, deadline) }.getOrNull()
                if (params == null || params["state"] != state) {
                    reply(socket, false, "Invalid callback. Return to the original sign-in tab.")
                    return@use null
                }
                val result = params["code"]
                if ("error" in params || result.isNullOrBlank()) {
                    reply(socket, false, "Sign-in was not approved. Return to Codex Usage Tracker.")
                    throw Denied()
                }
                reply(socket, true, "Approval received. Return to Codex Usage Tracker to check your account.")
                result
            } ?: continue
            val accepted = synchronized(this) {
                submittedCode ?: run {
                    check(!server.isClosed)
                    claimed = true
                    close()
                    code
                }
            }
            return exchangeWithRetry(accepted, uri, verifier)
        }
    }

    private fun exchangeWithRetry(code: String, redirect: String, verifier: String): CodexAuth.AuthState {
        var last: IOException? = null
        repeat(3) { attempt ->
            try {
                return exchange(code, redirect, verifier)
            } catch (error: IOException) {
                last = error
                if (attempt < 2) Thread.sleep(1_000L)
            }
        }
        throw last ?: IOException("Token exchange failed")
    }

    private fun readCallback(socket: Socket, deadline: Long): Map<String, String>? {
        socket.soTimeout = 2_000
        val input = socket.getInputStream().buffered()
        val request = StringBuilder()
        val end = minOf(deadline, System.nanoTime() + TimeUnit.SECONDS.toNanos(2))
        while (!request.endsWith("\r\n\r\n")) {
            if (request.length >= 16_384 || System.nanoTime() >= end) return null
            val byte = input.read()
            if (byte < 0) return null
            request.append(byte.toChar())
        }
        val lines = request.toString().split("\r\n")
        val authority = lines.drop(1).singleOrNull { it.startsWith("Host:", true) }
            ?.substringAfter(':')?.trim()
        if (authority != host) return null
        val query = Regex("""GET /auth/callback\?([^ ]+) HTTP/1\.[01]""")
            .matchEntire(lines.first())?.groupValues?.get(1) ?: return null
        return parseQuery(query)
    }

    private fun parseQuery(query: String): Map<String, String>? {
        val params = mutableMapOf<String, String>()
        for (part in query.split('&')) {
            val key = URLDecoder.decode(part.substringBefore('='), "UTF-8")
            if (key in params) return null
            params[key] = URLDecoder.decode(part.substringAfter('=', ""), "UTF-8")
        }
        return params
    }

    private fun reply(socket: Socket, ok: Boolean, message: String) {
        val status = if (ok) "200 OK" else "400 Bad Request"
        val response = "HTTP/1.1 $status\r\nContent-Type: text/plain; charset=utf-8\r\n" +
            "Cache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nConnection: close\r\n\r\n$message"
        runCatching { socket.getOutputStream().write(response.toByteArray()) }
    }

    override fun close() = server.close()
    class Denied : Exception()
}
