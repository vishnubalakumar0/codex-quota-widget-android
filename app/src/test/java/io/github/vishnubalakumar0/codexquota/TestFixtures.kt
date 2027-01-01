package io.github.vishnubalakumar0.codexquota

internal fun auth(id: String = "one") =
    CodexAuth.AuthState("sample-access-$id", "sample-refresh-$id", id, "user-$id")

internal fun account(id: String = "one", now: Long = 2_000_000_000_000L) =
    Account(id, "Workspace $id", auth(id), Quota("business", WindowQuota(20), WindowQuota(25)), now)

internal class MemoryStore(@Volatile var state: AccountState) : Vault {
    override fun read() = state

    @Synchronized
    override fun change(edit: (AccountState) -> AccountState) {
        state = edit(state)
    }
}
