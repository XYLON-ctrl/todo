package com.xylon.todo.core.auth.crypto

interface SessionCipher {

    /** @throws SessionCipherException.KeyInvalid when the key cannot be used. */
    fun encrypt(plaintext: ByteArray): EncryptedPayload

    /** @throws SessionCipherException.Integrity or [SessionCipherException.KeyInvalid]. */
    fun decrypt(payload: EncryptedPayload): ByteArray
}
