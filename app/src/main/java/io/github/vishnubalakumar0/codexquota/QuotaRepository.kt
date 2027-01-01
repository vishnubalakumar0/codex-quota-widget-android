package io.github.vishnubalakumar0.codexquota

import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.Semaphore
import kotlin.time.Duration.Companion.hours

internal interface QuotaClient {
    fun fetch(auth: CodexAuth.AuthState): Quota
    fun refresh(auth: CodexAuth.AuthState): CodexAuth.AuthState
}

internal class QuotaRepository(
    private val vault: Vault,
    private val api: QuotaClient = CodexAuth,
    private val clock: () -> Long = System::currentTimeMillis,
    private val notifyChange: () -> Unit = {}
) {
    private val gate = Semaphore(1)

    private fun find(id: String) = vault.read().accounts.find { it.id == id }

    /** Compare login and profile ID again after every network round trip. */
    private fun replace(owner: Account, edit: (Account) -> Account) {
        vault.change { current ->
            current.copy(accounts = current.accounts.map { row ->
                if (row.id == owner.id && row.auth == owner.auth) edit(row) else row
            })
        }
    }

    fun refreshAll(waitForRunning: Boolean = false, allowed: () -> Boolean = { true }): Boolean {
        val start = clock()
        val queued = !gate.tryAcquire()
        if (queued && !waitForRunning) return false
        if (queued) gate.acquire()
        var transientFailure = false
        try {
            for (id in vault.read().accounts.map { it.id }) {
                if (!allowed() || Thread.currentThread().isInterrupted) break
                val row = find(id) ?: continue
                if (row.nextAttemptAt > clock() || row.authExpired || (queued && row.fetchedAt >= start)) continue
                if (load(row, allowed)) transientFailure = true
                notifyChange()
            }
        } finally {
            gate.release()
        }
        return transientFailure
    }

    private fun load(initial: Account, allowed: () -> Boolean): Boolean {
        var owner = initial
        var renewing = false
        var retried = false
        while (allowed() && !Thread.currentThread().isInterrupted) {
            try {
                if (renewing) {
                    if (find(owner.id)?.auth != owner.auth) return false
                    val rotated = api.refresh(owner.auth)
                    require(rotated.identity == owner.auth.identity)
                    replace(owner) { it.copy(auth = rotated) }
                    owner = find(owner.id)?.takeIf { it.auth == rotated } ?: return false
                    renewing = false
                    retried = true
                    continue
                }
                val requestedAt = clock()
                val quota = api.fetch(owner.auth)
                val at = clock()
                // A five-second foreground interval should not skip the next tick after network latency.
                replace(owner) { Account(it.id, it.name, it.auth, quota, at, requestedAt + 5_000L) }
                return false
            } catch (failure: InterruptedException) {
                Thread.currentThread().interrupt()
                return false
            } catch (failure: Exception) {
                val http = failure as? CodexHttp.HttpException
                if (http?.status == 401 && !renewing && !retried) {
                    renewing = true
                    continue
                }
                val expired = http?.status == 401 || renewing && http?.status == 400
                val message = when {
                    expired -> "Sign in again"
                    failure is QuotaUnavailableException -> "Quota unavailable"
                    http?.status == 429 -> "Rate limited"
                    http?.status == 403 -> "Access denied"
                    failure is SocketTimeoutException -> "Request timed out"
                    failure is IOException -> "Check your connection"
                    else -> "Refresh failed"
                }
                val at = clock()
                val attempts = (owner.failureCount + 1).coerceAtMost(20)
                val delay = maxOf(backoffMs(attempts), http?.retryAfterMs ?: 0)
                replace(owner) {
                    it.copy(nextAttemptAt = at + delay.coerceAtMost(Long.MAX_VALUE - at),
                        failureCount = attempts, authExpired = expired, error = message)
                }
                return http == null || http.status == 429 || http.status >= 500
            }
        }
        return false
    }

    companion object {
        fun backoffMs(attempt: Int) = minOf(6.hours.inWholeMilliseconds, 30_000L shl (attempt - 1).coerceIn(0, 10))
    }
}
