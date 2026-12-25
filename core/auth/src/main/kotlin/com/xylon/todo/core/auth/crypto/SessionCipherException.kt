package com.xylon.todo.core.auth.crypto

/**
 * Failure modes of the session cipher. Both are unrecoverable for the stored session: the
 * caller drops the session and asks the user to sign in again.
 */
sealed class SessionCipherException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {

    /** The ciphertext, IV or authentication tag was tampered with or corrupted. */
    class Integrity(message: String, cause: Throwable? = null) : SessionCipherException(message, cause)

    /** The Keystore key is missing, invalidated or otherwise unusable. */
    class KeyInvalid(message: String, cause: Throwable? = null) : SessionCipherException(message, cause)
}
