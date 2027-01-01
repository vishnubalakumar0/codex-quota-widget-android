package io.github.vishnubalakumar0.codexquota

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal interface Vault {
    fun read(): AccountState
    fun change(edit: (AccountState) -> AccountState)
}

/** One process owns the vault. Publish an edit to memory only after the encrypted file is complete. */
internal class AccountStore(context: Context, private val alias: String = "codexquota.v2") : Vault {
    private val file = AtomicFile(File(context.noBackupFilesDir, "$alias.bin"))
    private var cache: AccountState? = null

    private fun key(create: Boolean): SecretKey {
        val provider = "AndroidKeyStore"
        val keys = KeyStore.getInstance(provider)
        keys.load(null)
        if (keys.containsAlias(alias)) return keys.getKey(alias, null) as SecretKey
        check(create) { "Missing local storage key" }
        val purposes = KeyProperties.PURPOSE_DECRYPT or KeyProperties.PURPOSE_ENCRYPT
        val spec = KeyGenParameterSpec.Builder(alias, purposes)
            .setKeySize(256)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .build()
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, provider)
        generator.init(spec)
        return generator.generateKey()
    }

    @Synchronized
    override fun read(): AccountState {
        cache?.let { return it }
        if (!file.baseFile.exists()) return AccountState()
        val bytes = file.readFully()
        require(bytes.size > 28)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(false), GCMParameterSpec(128, bytes, 0, 12))
        cipher.updateAAD(alias.toByteArray())
        val decoded = AccountCodec.decode(cipher.doFinal(bytes, 12, bytes.size - 12).decodeToString())
        cache = decoded
        return decoded
    }

    @Synchronized
    override fun change(edit: (AccountState) -> AccountState) {
        val before = read()
        val after = edit(before)
        if (before == after) return
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(!file.baseFile.exists()))
        cipher.updateAAD(alias.toByteArray())
        check(cipher.iv.size == 12)
        val encrypted = cipher.doFinal(AccountCodec.encode(after).toByteArray())
        val out = file.startWrite()
        try {
            out.write(cipher.iv)
            out.write(encrypted)
            file.finishWrite(out)
        } catch (failure: Throwable) {
            file.failWrite(out)
            throw failure
        }
        cache = after
    }

    fun forget(id: String) = change { state ->
        state.copy(accounts = state.accounts.filterNot { it.id == id })
    }

    fun rename(id: String, input: String) = change { state ->
        val label = input.trim().take(40)
        state.copy(accounts = state.accounts.map { if (it.id == id && label.isNotBlank()) it.copy(name = label) else it })
    }

    companion object {
        fun withAccount(state: AccountState, auth: CodexAuth.AuthState): AccountState {
            val rows = state.accounts.toMutableList()
            val position = rows.indexOfFirst { it.auth.identity == auth.identity }
            if (position < 0) {
                require(rows.size < 5)
                rows.add(Account(UUID.randomUUID().toString(), auth.email ?: "Account ${rows.size + 1}", auth))
            } else {
                val old = rows[position]
                rows[position] = Account(old.id, old.name, auth, old.quota, old.fetchedAt)
            }
            return AccountState(rows)
        }
    }
}
