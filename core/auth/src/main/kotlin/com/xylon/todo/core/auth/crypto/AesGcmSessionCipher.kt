package com.xylon.todo.core.auth.crypto

import java.security.GeneralSecurityException
import java.security.InvalidKeyException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject

/**
 * AES-256-GCM over the key from [keys]. GCM is authenticated encryption, so a tampered
 * ciphertext or tag fails to decrypt instead of yielding corrupted plaintext.
 */
class AesGcmSessionCipher @Inject constructor(
    private val keys: SessionKeyProvider,
) : SessionCipher {

    override fun encrypt(plaintext: ByteArray): EncryptedPayload {
        val key = resolveKey()
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            // GCM draws a fresh random IV at init; it is stored next to the ciphertext.
            EncryptedPayload(iv = cipher.iv, ciphertext = cipher.doFinal(plaintext))
        } catch (e: InvalidKeyException) {
            throw discardKey(e)
        } catch (e: GeneralSecurityException) {
            throw SessionCipherException.KeyInvalid("The session could not be encrypted", e)
        } catch (e: IllegalStateException) {
            throw SessionCipherException.KeyInvalid("The session could not be encrypted", e)
        }
    }

    override fun decrypt(payload: EncryptedPayload): ByteArray {
        val key = resolveKey()
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_LENGTH_BITS, payload.iv))
            cipher.doFinal(payload.ciphertext)
        } catch (e: AEADBadTagException) {
            throw SessionCipherException.Integrity("Session ciphertext failed authentication", e)
        } catch (e: InvalidKeyException) {
            throw discardKey(e)
        } catch (e: GeneralSecurityException) {
            // e.g. an IV of the wrong length: the record is unusable, the key may still be fine.
            throw SessionCipherException.Integrity("Session ciphertext could not be decrypted", e)
        }
    }

    private fun resolveKey(): SecretKey = try {
        keys.getOrCreateKey()
    } catch (e: GeneralSecurityException) {
        throw discardKey(e)
    } catch (e: IllegalStateException) {
        throw discardKey(e)
    }

    /**
     * Drops a key the platform refuses to use (deleted, invalidated by a lock-screen change,
     * hardware reset) so the next sign-in can create a replacement. Callers treat this as
     * "no session" and send the user back to the login screen.
     */
    private fun discardKey(cause: Throwable): SessionCipherException.KeyInvalid {
        runCatching { keys.deleteKey() }
        return SessionCipherException.KeyInvalid("The session key is unavailable", cause)
    }

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_LENGTH_BITS = 128
    }
}
