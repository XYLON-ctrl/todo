package com.xylon.todo.core.auth.crypto

/**
 * Failure modes of the session cipher. The distinction decides whether stored data is dead:
 * only [Integrity] and [KeyInvalid] justify destroying it, [Unavailable] must not.
 */
sealed class SessionCipherException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {

    /** The ciphertext, IV or authentication tag is corrupt or tampered with. Unrecoverable. */
    class Integrity(message: String, cause: Throwable? = null) : SessionCipherException(message, cause)

    /** The Keystore key is missing, invalidated or permanently unusable. Unrecoverable. */
    class KeyInvalid(message: String, cause: Throwable? = null) : SessionCipherException(message, cause)

    /** The crypto provider is momentarily unusable (busy, locked, out of resources). Retryable. */
    class Unavailable(message: String, cause: Throwable? = null) : SessionCipherException(message, cause)
}
