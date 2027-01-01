package io.github.vishnubalakumar0.codexquota

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class RefreshPolicyTest {
    private val epoch = 2_000_000_000_000L
    @Test fun fiveAccountsKeepSeparateQuotaAndSuccessNotifications() {
        val store = MemoryStore(AccountState((1..5).map { account("$it") }))
        var notifications = 0
        val client = object : QuotaClient {
            override fun fetch(auth: CodexAuth.AuthState) = Quota("business",
                WindowQuota(auth.accountId!!.toInt(), "3h"), WindowQuota(auth.accountId.toInt() * 10, "2d"))
            override fun refresh(auth: CodexAuth.AuthState) = error("not needed")
        }
        QuotaRepository(store, client, { epoch }, { notifications++ }).refreshAll()
        assertEquals(5, notifications)
        assertEquals((1..5).toList(), store.state.accounts.map { it.quota!!.primary!!.used })
        assertEquals((1..5).map { it * 10 }, store.state.accounts.map { it.quota!!.weekly!!.used })
    }

    @Test fun rateLimitSurvivesRepositoryRecreationAndManualRequestsRespectIt() {
        var now = epoch
        var calls = 0
        val store = MemoryStore(AccountState(listOf(account())))
        val client = object : QuotaClient {
            override fun fetch(auth: CodexAuth.AuthState): Quota {
                calls++
                throw CodexHttp.HttpException(429, 120_000)
            }
            override fun refresh(auth: CodexAuth.AuthState) = error("not needed")
        }
        assertTrue(QuotaRepository(store, client, { now }).refreshAll())
        assertEquals(epoch + 120_000, store.state.accounts.single().nextAttemptAt)
        assertEquals(25, store.state.accounts.single().quota!!.weekly!!.used)
        val restored = MemoryStore(AccountCodec.decode(AccountCodec.encode(store.state)))
        QuotaRepository(restored, client, { now }).refreshAll()
        assertEquals(1, calls)
        now += 120_000
        QuotaRepository(restored, client, { now }).refreshAll()
        assertEquals(2, calls)
        assertEquals(2, restored.state.accounts.single().failureCount)
    }

    @Test fun exponentialBackoffIsBoundedAndSuccessClearsFailures() {
        assertEquals(30_000L, QuotaRepository.backoffMs(1))
        assertEquals(60_000L, QuotaRepository.backoffMs(2))
        assertEquals(21_600_000L, QuotaRepository.backoffMs(30))
        val store = MemoryStore(AccountState(listOf(account().copy(failureCount = 3, nextAttemptAt = epoch))))
        val client = object : QuotaClient {
            override fun fetch(auth: CodexAuth.AuthState) = Quota("business", null, WindowQuota(10, "1d"))
            override fun refresh(auth: CodexAuth.AuthState) = auth
        }
        val repo = QuotaRepository(store, client, { epoch })
        repo.refreshAll()
        assertEquals(0, store.state.accounts.single().failureCount)
        assertNull(store.state.accounts.single().error)
        assertEquals(epoch + 5_000, store.state.accounts.single().nextAttemptAt)
    }

    @Test fun expiredLoginIsNotRetriedUntilOwnerSignsInAgain() {
        val a = account()
        val store = MemoryStore(AccountState(listOf(a)))
        var calls = 0
        val client = object : QuotaClient {
            override fun fetch(auth: CodexAuth.AuthState): Quota { calls++; throw CodexHttp.HttpException(401) }
            override fun refresh(auth: CodexAuth.AuthState): CodexAuth.AuthState = throw CodexHttp.HttpException(400)
        }
        val repo = QuotaRepository(store, client, { epoch })
        assertFalse(repo.refreshAll())
        assertTrue(store.state.accounts.single().authExpired)
        repo.refreshAll()
        assertEquals(1, calls)
        store.state = AccountStore.withAccount(store.state, a.auth)
        assertFalse(store.state.accounts.single().authExpired)
        assertEquals(0L, store.state.accounts.single().nextAttemptAt)
        repo.refreshAll()
        assertEquals(2, calls)
    }

    @Test fun concurrentRefreshIsDroppedAndRecentSuccessIsDeduplicated() {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        var calls = 0
        val store = MemoryStore(AccountState(listOf(account())))
        val client = object : QuotaClient {
            override fun fetch(auth: CodexAuth.AuthState): Quota {
                calls++
                started.countDown()
                check(release.await(5, TimeUnit.SECONDS))
                return Quota("business", null, WindowQuota(12, "1d"))
            }
            override fun refresh(auth: CodexAuth.AuthState) = error("not needed")
        }
        val repo = QuotaRepository(store, client, { epoch })
        val executor = Executors.newSingleThreadExecutor()
        try {
            val first = executor.submit<Boolean> { repo.refreshAll() }
            assertTrue(started.await(5, TimeUnit.SECONDS))
            assertFalse(repo.refreshAll())
            release.countDown()
            first.get(5, TimeUnit.SECONDS)
            repo.refreshAll()
            assertEquals(1, calls)
        } finally { release.countDown(); executor.shutdownNow() }
    }

    @Test fun fiveSecondPollingIsNotDelayedBySuccessfulRequestLatency() {
        var now = epoch
        var calls = 0
        val store = MemoryStore(AccountState(listOf(account())))
        val client = object : QuotaClient {
            override fun fetch(auth: CodexAuth.AuthState): Quota {
                calls++
                now += 700
                return Quota("business", WindowQuota(22), null)
            }
            override fun refresh(auth: CodexAuth.AuthState) = error("not needed")
        }
        val repository = QuotaRepository(store, client, { now })
        repository.refreshAll()
        assertEquals(epoch + 700, store.state.accounts.single().fetchedAt)
        repository.refreshAll()
        assertEquals(1, calls)
        now = epoch + 5_000
        repository.refreshAll()
        assertEquals(2, calls)
    }

    @Test fun disabledOrBackgroundedRequestDoesNotFetchAnyAccount() {
        val client = object : QuotaClient {
            override fun fetch(auth: CodexAuth.AuthState): Quota = error("must not fetch")
            override fun refresh(auth: CodexAuth.AuthState) = error("must not rotate")
        }
        assertFalse(QuotaRepository(MemoryStore(AccountState(listOf(account()))), client).refreshAll { false })
    }

    @Test fun manualRefreshFinishesAccountsLeftByBackgroundedForegroundBatch() {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val requested = CountDownLatch(1)
        val foreground = java.util.concurrent.atomic.AtomicBoolean(true)
        val store = MemoryStore(AccountState(listOf(account("one", now = epoch - 60_000),
            account("two", now = epoch - 60_000))))
        val calls = java.util.concurrent.CopyOnWriteArrayList<String>()
        val client = object : QuotaClient {
            override fun fetch(auth: CodexAuth.AuthState): Quota {
                calls.add(auth.accountId!!)
                if (auth.accountId == "one") {
                    foreground.set(false)
                    started.countDown()
                    check(release.await(5, TimeUnit.SECONDS))
                }
                return Quota("business", null, WindowQuota(12, "1d"))
            }
            override fun refresh(auth: CodexAuth.AuthState) = error("not needed")
        }
        val repo = QuotaRepository(store, client, {
            if (Thread.currentThread().name == "manual-refresh-test") requested.countDown()
            epoch
        })
        val executor = Executors.newSingleThreadExecutor()
        val manual = Executors.newSingleThreadExecutor { Thread(it, "manual-refresh-test") }
        try {
            val first = executor.submit<Boolean> { repo.refreshAll { foreground.get() } }
            assertTrue(started.await(5, TimeUnit.SECONDS))
            val second = manual.submit<Boolean> { repo.refreshAll(waitForRunning = true) }
            assertTrue(requested.await(5, TimeUnit.SECONDS))
            release.countDown()
            first.get(5, TimeUnit.SECONDS)
            second.get(5, TimeUnit.SECONDS)
            assertEquals(listOf("one", "two"), calls.toList())
        } finally {
            release.countDown()
            executor.shutdownNow()
            manual.shutdownNow()
        }
    }

    @Test fun retryAfterAcceptsSecondsAndHttpDate() {
        assertEquals(120_000L, CodexHttp.retryAfter("120", epoch))
        assertEquals(60_000L, CodexHttp.retryAfter("Thu, 01 Jan 1970 00:01:00 GMT", 0))
        assertEquals(0L, CodexHttp.retryAfter("bad", epoch))
        assertEquals(0L, CodexHttp.retryAfter(null, epoch))
    }

    @Test fun unavailableQuotaKeepsLastSuccessfulSnapshotAndTimestamp() {
        val initial = account(now = epoch - 60_000)
        val store = MemoryStore(AccountState(listOf(initial)))
        val client = object : QuotaClient {
            override fun fetch(auth: CodexAuth.AuthState): Quota = throw QuotaUnavailableException()
            override fun refresh(auth: CodexAuth.AuthState) = error("not needed")
        }
        QuotaRepository(store, client, { epoch }).refreshAll()
        assertEquals(initial.quota, store.state.accounts.single().quota)
        assertEquals(initial.fetchedAt, store.state.accounts.single().fetchedAt)
        assertEquals("Quota unavailable", store.state.accounts.single().error)
    }
}
