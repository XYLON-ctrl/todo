package com.xylon.todo.core.auth.crypto

import java.security.GeneralSecurityException
import javax.crypto.SecretKey

/**
 * Supplies the AES key used to protect the persisted session.
 *
 * Failures surface as [GeneralSecurityException] (for example
 * `KeyPermanentlyInvalidatedException`, which extends `InvalidKeyException`), so callers can
 * treat an unusable key as a recoverable "no session" state instead of crashing.
 */
interface SessionKeyProvider {

    /** @throws GeneralSecurityException when the key exists but cannot be used. */
    fun getOrCreateKey(): SecretKey

    /** Removes the key so the next call can create a fresh one. */
    fun deleteKey()
}
