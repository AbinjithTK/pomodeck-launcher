package com.ajstudio.pomodecklauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** A fake secure store: "encrypts" by reversing and tagging with the alias, so a wrong alias fails. */
class FakeBackend : KeyBackend {
    val keys = HashSet<String>()
    var broken: Throwable? = null
    override fun seal(alias: String, plain: ByteArray): ByteArray { broken?.let { throw it }; keys += alias; return (alias + "|").toByteArray() + plain.reversedArray() }
    override fun open(alias: String, blob: ByteArray): ByteArray {
        broken?.let { throw it }
        if (alias !in keys) throw IllegalStateException("no key $alias")
        val s = String(blob, Charsets.ISO_8859_1)
        if (!s.startsWith("$alias|")) throw IllegalStateException("bad tag")
        return blob.copyOfRange(alias.length + 1, blob.size).reversedArray()
    }
    override fun remove(alias: String) { keys -= alias }
    override fun aliases() = keys.toList()
}

class KeyVaultTest {
    @Test fun `a secret round trips and is not stored as plain text`() {
        val v = KeyVault(FakeBackend())
        val saved = v.save("conn_ab12cd", "sk-live-123")
        assertFalse(saved.contains("sk-live-123"))
        assertEquals("sk-live-123", v.read("conn_ab12cd", saved))
    }

    @Test fun `a wrong alias or a lost key reads as lost, never as a crash`() {
        val b = FakeBackend(); val v = KeyVault(b)
        val saved = v.save("conn_a", "k1")
        try { v.read("conn_b", saved); fail() } catch (e: KeyVaultException) { assertEquals(KeyVaultException.LOST, e.code) }
        b.keys.clear()
        try { v.read("conn_a", saved); fail() } catch (e: KeyVaultException) { assertEquals(KeyVaultException.LOST, e.code) }
        try { v.read("conn_a", "!!not base64!!"); fail() } catch (e: KeyVaultException) { assertEquals(KeyVaultException.LOST, e.code) }
    }

    @Test fun `no secure store means the save fails and nothing is returned`() {
        val b = FakeBackend().also { it.broken = java.security.ProviderException("keystore says the key is sk-live-123") }
        try { KeyVault(b).save("conn_a", "sk-live-123"); fail() } catch (e: KeyVaultException) {
            assertEquals(KeyVaultException.UNAVAILABLE, e.code)
            assertFalse("key leaked in the message", e.message.orEmpty().contains("sk-live"))
            assertTrue("cause kept out", e.cause == null)
        }
    }

    @Test fun `an error that mentions the key never carries it on a read either`() {
        val b = FakeBackend(); val v = KeyVault(b); val saved = v.save("conn_a", "sk-live-123")
        b.broken = javax.crypto.AEADBadTagException("tag mismatch for sk-live-123")
        try { v.read("conn_a", saved); fail() } catch (e: KeyVaultException) { assertFalse(e.message.orEmpty().contains("sk-live")); assertTrue(e.cause == null) }
    }

    @Test fun `forget removes one alias and forgetAll removes every connection alias only`() {
        val b = FakeBackend(); val v = KeyVault(b)
        v.save("conn_a", "1"); v.save("conn_b", "2"); b.keys += "other_app_key"
        v.forget("conn_a")
        assertEquals(setOf("pd_conn_conn_b", "other_app_key"), b.keys)
        v.forgetAll()
        assertEquals(setOf("other_app_key"), b.keys)
        assertNotEquals("pd_conn_", v.aliasOf("x"))
    }
}
