package com.xylon.todo.core.auth.crypto

import java.security.GeneralSecurityException
import java.security.InvalidKeyException
import java.security.UnrecoverableKeyException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

/**
 * AES-256-GCM over the key from [keys]. GCM is authenticated encryption, so a tampered
 * ciphertext or tag fails to decrypt instead of yielding corrupted plaintext.
 *
 * Failures are classified so the store can tell "this record is dead" from "try again later":
 * a bad tag is [SessionCipherException.Integrity], a rejected key is
 * [SessionCipherException.KeyInvalid] (the key is dropped so the next sign-in can create a
 * replacement), and a busy or broken provider is [SessionCipherException.Unavailable], which
 * leaves both the key and the stored ciphertext alone.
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
        } catch (e: CancellationException) {
            throw e
        } catch (e: InvalidKeyException) {
            throw discardKey(e)
        } catch (e: GeneralSecurityException) {
            throw unavailable("The session could not be encrypted", e)
        } catch (e: RuntimeException) {
            throw unavailable("The session could not be encrypted", e)
        }
    }

    override fun decrypt(payload: EncryptedPayload): ByteArray {
        val key = resolveKey()
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_LENGTH_BITS, payload.iv))
            cipher.doFinal(payload.ciphertext)
        } catch (e: CancellationException) {
            throw e
        } catch (e: AEADBadTagException) {
            throw SessionCipherException.Integrity("Session ciphertext failed authentication", e)
        } catch (e: InvalidKeyException) {
            throw discardKey(e)
        } catch (e: GeneralSecurityException) {
            // e.g. an IV of the wrong length: the record is unusable, the key may still be fine.
            throw SessionCipherException.Integrity("Session ciphertext could not be decrypted", e)
        } catch (e: RuntimeException) {
            throw unavailable("The session could not be decrypted", e)
        }
    }

    private fun resolveKey(): SecretKey = try {
        keys.getOrCreateKey()
    } catch (e: CancellationException) {
        throw e
    } catch (e: InvalidKeyException) {
        throw discardKey(e)
    } catch (e: UnrecoverableKeyException) {
        throw discardKey(e)
    } catch (e: GeneralSecurityException) {
        throw unavailable("The session key is unavailable", e)
    } catch (e: RuntimeException) {
        throw unavailable("The session key is unavailable", e)
    }

    /**
     * Drops a key the platform refuses to use (deleted, invalidated by a lock-screen change,
     * hardware reset) so the next sign-in can create a replacement. Callers treat this as
     * "no session" and send the user back to the login screen.
     */
    private fun discardKey(cause: Throwable): SessionCipherException.KeyInvalid {
        try {
            keys.deleteKey()
        } catch (e: CancellationException) {
            throw e
        } catch (e: RuntimeException) {
            // A key that cannot even be deleted is still an invalid key; the caller fails closed.
        }
        return SessionCipherException.KeyInvalid("The session key is unavailable", cause)
    }

    private fun unavailable(message: String, cause: Throwable) =
        SessionCipherException.Unavailable(message, cause)

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_LENGTH_BITS = 128
    }
}
