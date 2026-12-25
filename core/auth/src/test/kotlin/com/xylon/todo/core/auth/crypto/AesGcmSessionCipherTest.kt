package com.xylon.todo.core.auth.crypto

import com.xylon.todo.core.auth.testing.SessionKeyFailure
import com.xylon.todo.core.auth.testing.TestKeyProvider
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AesGcmSessionCipherTest {

    private val plaintext = """{"access_token":"secret-access-token"}""".encodeToByteArray()

    @Test
    fun `round trips a payload`() {
        val cipher = AesGcmSessionCipher(TestKeyProvider())

        val decrypted = cipher.decrypt(cipher.encrypt(plaintext))

        assertArrayEquals(plaintext, decrypted)
    }

    @Test
    fun `uses a fresh iv for every encryption`() {
        val cipher = AesGcmSessionCipher(TestKeyProvider())

        val first = cipher.encrypt(plaintext)
        val second = cipher.encrypt(plaintext)

        assertFalse(first.iv.contentEquals(second.iv))
        assertFalse(first.ciphertext.contentEquals(second.ciphertext))
    }

    @Test
    fun `ciphertext does not contain the plaintext`() {
        val payload = AesGcmSessionCipher(TestKeyProvider()).encrypt(plaintext)

        assertFalse(payload.ciphertext.toString(Charsets.ISO_8859_1).contains("secret-access-token"))
    }

    @Test
    fun `rejects a corrupted ciphertext`() {
        val cipher = AesGcmSessionCipher(TestKeyProvider())
        val payload = cipher.encrypt(plaintext)
        payload.ciphertext[payload.ciphertext.lastIndex] = (payload.ciphertext.last().toInt() xor 0xFF).toByte()

        val error = assertThrows(SessionCipherException.Integrity::class.java) { cipher.decrypt(payload) }

        assertTrue(error.cause is javax.crypto.AEADBadTagException)
    }

    @Test
    fun `rejects a truncated authentication tag`() {
        val cipher = AesGcmSessionCipher(TestKeyProvider())
        val payload = cipher.encrypt(plaintext)
        val truncated = EncryptedPayload(iv = payload.iv, ciphertext = payload.ciphertext.copyOf(payload.ciphertext.size - 4))

        assertThrows(SessionCipherException.Integrity::class.java) { cipher.decrypt(truncated) }
    }

    @Test
    fun `rejects a swapped iv`() {
        val cipher = AesGcmSessionCipher(TestKeyProvider())
        val payload = cipher.encrypt(plaintext)
        val other = cipher.encrypt(plaintext).iv

        assertThrows(SessionCipherException.Integrity::class.java) {
            cipher.decrypt(EncryptedPayload(iv = other, ciphertext = payload.ciphertext))
        }
    }

    @Test
    fun `rejects an iv of the wrong length`() {
        val cipher = AesGcmSessionCipher(TestKeyProvider())
        val payload = cipher.encrypt(plaintext)

        assertThrows(SessionCipherException.Integrity::class.java) {
            cipher.decrypt(EncryptedPayload(iv = payload.iv.copyOf(8), ciphertext = payload.ciphertext))
        }
    }

    @Test
    fun `rejects a ciphertext produced with a different key`() {
        val payload = AesGcmSessionCipher(TestKeyProvider()).encrypt(plaintext)
        val otherCipher = AesGcmSessionCipher(TestKeyProvider())

        assertThrows(SessionCipherException.Integrity::class.java) { otherCipher.decrypt(payload) }
    }

    @Test
    fun `reports an invalidated key and discards it`() {
        val keys = TestKeyProvider(SessionKeyFailure.Invalidated)
        val cipher = AesGcmSessionCipher(keys)

        assertThrows(SessionCipherException.KeyInvalid::class.java) { cipher.encrypt(plaintext) }
        assertEquals(1, keys.deleteCount)
    }

    @Test
    fun `reports an invalidated key on decryption and discards it`() {
        val keys = TestKeyProvider()
        val payload = AesGcmSessionCipher(keys).encrypt(plaintext)
        val invalidatedKeys = TestKeyProvider(SessionKeyFailure.Invalidated)
        val cipher = AesGcmSessionCipher(invalidatedKeys)

        assertThrows(SessionCipherException.KeyInvalid::class.java) { cipher.decrypt(payload) }
        assertEquals(1, invalidatedKeys.deleteCount)
    }

    @Test
    fun `reports a busy keystore as unavailable and keeps the key`() {
        val keys = TestKeyProvider(SessionKeyFailure.Busy)
        val cipher = AesGcmSessionCipher(keys)

        assertThrows(SessionCipherException.Unavailable::class.java) { cipher.encrypt(plaintext) }
        assertEquals("a transient failure must not delete the key", 0, keys.deleteCount)
    }

    @Test
    fun `reports an unusable provider as unavailable and keeps the key`() {
        val keys = TestKeyProvider(SessionKeyFailure.KeyStoreUnavailable)
        val payload = AesGcmSessionCipher(TestKeyProvider()).encrypt(plaintext)
        val cipher = AesGcmSessionCipher(keys)

        assertThrows(SessionCipherException.Unavailable::class.java) { cipher.decrypt(payload) }
        assertEquals("a provider failure must not delete the key", 0, keys.deleteCount)
    }

    @Test
    fun `a transient failure is not reported as a corrupt record`() {
        val keys = TestKeyProvider(SessionKeyFailure.Busy)
        val cipher = AesGcmSessionCipher(keys)
        val payload = EncryptedPayload(iv = ByteArray(12) { 1 }, ciphertext = ByteArray(16) { 2 })

        // The store purges on Integrity/KeyInvalid only; Unavailable must never reach that branch.
        val failure = assertThrows(SessionCipherException::class.java) { cipher.decrypt(payload) }

        assertTrue("busy keystore must be Unavailable, was $failure", failure is SessionCipherException.Unavailable)
    }
}
