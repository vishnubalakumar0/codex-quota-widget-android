package io.github.vishnubalakumar0.codexquota

import java.net.Socket
import java.net.URI
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test

class BrowserLoginTest {
    private fun parameters(url: String): Map<String, String> = URI(url).rawQuery.split("&").associate {
        it.substringBefore("=") to URLDecoder.decode(it.substringAfter("="), "UTF-8")
    }

    private fun request(uri: URI, query: String, host: String = uri.authority): String =
        Socket(uri.host, uri.port).use { socket ->
            socket.soTimeout = 3000
            socket.getOutputStream().write(("GET ${uri.path}?$query HTTP/1.1\r\nHost: $host\r\n\r\n").toByteArray())
            socket.getInputStream().bufferedReader().readText()
        }

    @Test fun browserUsesPkceRejectsWrongStateAndExchangesExactlyOnce() {
        var calls = 0
        lateinit var params: Map<String, String>
        val worker = Executors.newSingleThreadExecutor()
        try {
            BrowserLogin { code, redirect, verifier ->
                calls++
                assertEquals("sample+code", code)
                assertEquals(params["redirect_uri"], redirect)
                assertEquals(params["code_challenge"], Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray())))
                assertFalse(verifier in params.values)
                auth()
            }.use { login ->
                login.launch {
                    assertTrue(it.startsWith("https://auth.openai.com/oauth/authorize?"))
                    params = parameters(it)
                }
                assertEquals("S256", params["code_challenge_method"])
                assertEquals("code", params["response_type"])
                val uri = URI(params.getValue("redirect_uri"))
                assertEquals("127.0.0.1", uri.host)
                assertEquals("/auth/callback", uri.path)
                val result = worker.submit<CodexAuth.AuthState> { login.awaitLogin(5000) }
                val state = params.getValue("state")
                assertTrue(request(uri, "state=wrong&code=a").contains("400 Bad Request"))
                assertTrue(request(uri, "state=$state&code=a", "example.org").contains("400 Bad Request"))
                assertTrue(request(uri, "state=$state&state=x&code=a").contains("400 Bad Request"))
                val response = request(uri, "state=$state&code=sample%2Bcode")
                assertTrue(response.contains("200 OK"))
                assertFalse(response.contains("sample"))
                assertEquals(auth(), result.get(3, TimeUnit.SECONDS))
                assertEquals(1, calls)
            }
        } finally { worker.shutdownNow() }
    }

    @Test fun pastedCallbackMustMatchTheCurrentAttemptAndCanOnlyBeUsedOnce() {
        val worker = Executors.newSingleThreadExecutor()
        try {
            BrowserLogin { code, _, _ ->
                assertEquals("fixture", code)
                auth()
            }.use { login ->
                lateinit var params: Map<String, String>
                login.launch { params = parameters(it) }
                val pending = worker.submit<CodexAuth.AuthState> { login.awaitLogin(5000) }
                val redirect = params.getValue("redirect_uri")
                val state = params.getValue("state")
                val link = "$redirect?code=fixture&state=$state"
                assertFalse(login.submitCallback("$redirect?code=fixture&state=old"))
                assertFalse(login.submitCallback(link.replace("127.0.0.1", "example.test")))
                assertTrue(login.submitCallback(link))
                assertFalse(login.submitCallback(link))
                assertEquals(auth(), pending.get(3, TimeUnit.SECONDS))
            }
        } finally { worker.shutdownNow() }
    }

    @Test fun denialAndTimeoutNeverExchangeCredentials() {
        val worker = Executors.newSingleThreadExecutor()
        try {
            BrowserLogin { _, _, _ -> error("Unexpected exchange") }.use { login ->
                lateinit var params: Map<String, String>
                login.launch { params = parameters(it) }
                val result = worker.submit<Boolean> {
                    runCatching { login.awaitLogin(5000) }.exceptionOrNull() is BrowserLogin.Denied
                }
                request(URI(params.getValue("redirect_uri")), "state=${params["state"]}&error=access_denied")
                assertTrue(result.get(3, TimeUnit.SECONDS))
                assertThrows(java.net.SocketTimeoutException::class.java) { login.awaitLogin(0) }
            }
        } finally { worker.shutdownNow() }
    }

    @Test fun cancellationReleasesLoopbackAndLeavesAccountAlone() {
        val worker = Executors.newSingleThreadScheduledExecutor()
        val account = account()
        val store = MemoryStore(AccountState(listOf(account)))
        val coordinator = LoginCoordinator(store, {}, worker = worker)
        val ready = java.util.concurrent.CountDownLatch(1)
        try {
            coordinator.startBrowser { ready.countDown() }
            assertTrue(ready.await(3, TimeUnit.SECONDS))
            assertTrue(coordinator.browserActive)
            coordinator.cancel()
            worker.submit {}.get(3, TimeUnit.SECONDS)
            assertFalse(coordinator.browserActive)
            assertEquals(listOf(account), store.state.accounts)
        } finally { worker.shutdownNow() }
    }

    @Test fun browserDenialReportsTheReasonAndLeavesExistingAccountsAlone() {
        val worker = Executors.newSingleThreadScheduledExecutor()
        val existing = AccountState(listOf(account()))
        val store = MemoryStore(existing)
        val coordinator = LoginCoordinator(store, {}, worker = worker)
        val address = java.util.concurrent.CompletableFuture<String>()
        try {
            coordinator.startBrowser { address.complete(it) }
            val params = parameters(address.get(3, TimeUnit.SECONDS))
            request(URI(params.getValue("redirect_uri")), "state=${params.getValue("state")}&error=access_denied")
            worker.submit {}.get(3, TimeUnit.SECONDS)
            assertFalse(coordinator.browserActive)
            assertEquals("Browser sign-in was not approved.", coordinator.message)
            assertEquals(existing, store.state)
        } finally { worker.shutdownNow() }
    }
}
