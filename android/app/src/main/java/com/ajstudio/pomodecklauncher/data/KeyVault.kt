package com.ajstudio.pomodecklauncher.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** The secure store behind [KeyVault]. The real one is the Android Keystore; tests use a fake. */
interface KeyBackend {
    fun seal(alias: String, plain: ByteArray): ByteArray
    fun open(alias: String, blob: ByteArray): ByteArray
    fun remove(alias: String)
    fun aliases(): List<String>
}

/** A failure with a fixed [code] only. The message is the code: no key, no cause, nothing from the system is ever kept. */
class KeyVaultException(val code: String) : Exception(code) {
    companion object {
        /** This phone cannot keep a key. */
        const val UNAVAILABLE = "unavailable"
        /** The saved key cannot be opened any more (removed, or lost after a system update). */
        const val LOST = "lost"
    }
}

/**
 * API keys, kept on this phone only. One AES key per connection in the secure store, and the secret is saved encrypted.
 * There is no plain text fallback: when the store is not there, the save fails and nothing is stored.
 */
class KeyVault(private val backend: KeyBackend) {
    fun aliasOf(id: String) = PREFIX + id

    /** Returns the text to keep in the `connector` row (base64 of the sealed bytes). */
    fun save(id: String, secret: String): String =
        try { java.util.Base64.getEncoder().encodeToString(backend.seal(aliasOf(id), secret.toByteArray(Charsets.UTF_8))) }
        catch (_: Throwable) { throw KeyVaultException(KeyVaultException.UNAVAILABLE) }

    fun read(id: String, saved: String): String =
        try { String(backend.open(aliasOf(id), java.util.Base64.getDecoder().decode(saved)), Charsets.UTF_8) }
        catch (_: Throwable) { throw KeyVaultException(KeyVaultException.LOST) }

    fun forget(id: String) { runCatching { backend.remove(aliasOf(id)) } }

    /** Delete everything: every connection alias, and nothing else in the store. */
    fun forgetAll() { runCatching { backend.aliases().filter { it.startsWith(PREFIX) }.forEach { runCatching { backend.remove(it) } } } }

    companion object { const val PREFIX = "pd_conn_" }
}

/** AES-256-GCM in the Android Keystore. The key never leaves it, needs no unlock (so a background refresh works), and the IV is made by the store. */
class KeystoreBackend : KeyBackend {
    private val ks: KeyStore get() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun key(alias: String, create: Boolean): SecretKey {
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        check(create) { "no key" }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).setRandomizedEncryptionRequired(true).build(),
        )
        return gen.generateKey()
    }

    override fun seal(alias: String, plain: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key(alias, create = true))
        return c.iv + c.doFinal(plain) // IV is 12 bytes, made by the store
    }

    override fun open(alias: String, blob: ByteArray): ByteArray {
        require(blob.size > IV_BYTES)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(alias, create = false), GCMParameterSpec(128, blob, 0, IV_BYTES))
        return c.doFinal(blob, IV_BYTES, blob.size - IV_BYTES)
    }

    override fun remove(alias: String) { if (ks.containsAlias(alias)) ks.deleteEntry(alias) }

    override fun aliases(): List<String> = ks.aliases().toList()

    private companion object { const val IV_BYTES = 12 }
}
