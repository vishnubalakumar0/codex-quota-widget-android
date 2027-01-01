package io.github.vishnubalakumar0.codexquota

import java.io.IOException
import java.net.BindException
import java.net.SocketTimeoutException
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

/** One user-initiated attempt at a time. A cancelled attempt cannot install a late result. */
internal class LoginCoordinator(
    private val vault: Vault,
    private val redraw: () -> Unit,
    private val worker: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor(),
    private val connected: () -> Unit = {}
) {
    @Volatile private var session: BrowserLogin? = null
    @Volatile private var ticket = 0L
    @Volatile var link: String? = null
        private set
    @Volatile var message: String? = null
        private set
    @Volatile var deviceActive = false
        private set
    val browserActive get() = session != null
    val busy get() = browserActive || deviceActive

    @Synchronized
    fun startBrowser(open: (String) -> Unit) {
        if (busy || vault.read().pending != null) return
        val login = BrowserLogin()
        session = login
        val id = ++ticket
        message = null
        redraw()
        worker.execute {
            val result = runCatching {
                login.use {
                    it.launch { url ->
                        synchronized(this) {
                            if (id != ticket) return@launch
                            link = url
                            open(url)
                            redraw()
                        }
                    }
                    it.awaitLogin()
                }
            }
            val failure = when (val error = result.exceptionOrNull()) {
                null -> null
                is BrowserLogin.Denied -> "Browser sign-in was not approved."
                is CodexHttp.HttpException -> "OpenAI could not finish browser sign-in (HTTP ${error.status}). Start a new sign-in."
                is BindException -> "The browser callback could not start. Close any other Codex sign-in attempt and try again."
                is SocketTimeoutException -> "Browser sign-in timed out. Start a new sign-in."
                is SSLException -> "The secure connection to OpenAI failed. Check your connection and try again."
                is IOException -> "Browser sign-in connection interrupted (${error::class.simpleName}: ${error.message ?: "no details"})."
                else -> "The tracker could not finish browser sign-in. Start a new sign-in."
            }
            finish(id, result.getOrNull(), failure)
        }
    }

    fun paste(address: String) = session?.submitCallback(address) ?: false

    @Synchronized
    fun startDevice() {
        if (busy) return
        deviceActive = true
        val id = ++ticket
        message = null
        redraw()
        worker.execute {
            val pending = runCatching { CodexAuth.deviceRequest() }.getOrNull()
            synchronized(this) {
                if (id != ticket) return@execute
                if (pending == null) {
                    finish(id, null, "Device sign-in unavailable. Check your connection and account policy.")
                } else {
                    runCatching { vault.change { it.copy(pending = pending) } }
                        .onSuccess { schedule(id, pending); redraw() }
                        .onFailure { finish(id, null, "Cannot save sign-in.") }
                }
            }
        }
    }

    @Synchronized
    fun resumePending() {
        if (busy) return
        val pending = vault.read().pending ?: return
        deviceActive = true
        schedule(++ticket, pending)
    }

    private fun schedule(id: Long, pending: DeviceAttempt) {
        if (id != ticket) return
        val left = pending.expires - System.currentTimeMillis()
        if (left <= 0) {
            finish(id, null, "Device code expired. Start again.")
            return
        }
        worker.schedule(poll@{
            if (ticket != id) return@poll
            if (System.currentTimeMillis() >= pending.expires) {
                finish(id, null, "Device code expired. Start again.")
                return@poll
            }
            try {
                val credentials = CodexAuth.deviceResult(pending)
                if (credentials == null) schedule(id, pending) else finish(id, credentials, null)
            } catch (e: CodexHttp.HttpException) {
                if (e.status == 429 || e.status >= 500) {
                    val seconds = maxOf(pending.delaySeconds.toLong(), e.retryAfterMs / 1000 + 1)
                    schedule(id, pending.copy(delaySeconds = seconds.coerceAtMost(900).toInt()))
                } else finish(id, null, "Approval failed. Start a new sign-in.")
            } catch (_: java.io.IOException) {
                schedule(id, pending)
            } catch (_: Exception) {
                finish(id, null, "Unable to complete sign-in.")
            }
        }, minOf(left, pending.delaySeconds * 1000L), TimeUnit.MILLISECONDS)
    }

    @Synchronized
    private fun finish(id: Long, result: CodexAuth.AuthState?, failure: String?) {
        if (ticket != id) return
        ticket++
        session?.close()
        session = null
        link = null
        deviceActive = false
        message = if (result == null) failure else null
        val saved = runCatching {
            vault.change { if (result != null) AccountStore.withAccount(it, result) else it.copy(pending = null) }
        }
        if (saved.isFailure) {
            runCatching { vault.change { it.copy(pending = null) } }
            message = "Check device storage or remove an account before adding a sixth."
        }
        redraw()
        if (saved.isSuccess && result != null) connected()
    }

    @Synchronized fun cancel() = finish(ticket, null, null)
}
