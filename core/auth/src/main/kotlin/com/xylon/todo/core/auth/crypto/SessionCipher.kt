package com.xylon.todo.core.auth.crypto

interface SessionCipher {

    /**
     * @throws SessionCipherException.KeyInvalid when the key cannot be used.
     * @throws SessionCipherException.Unavailable when the provider is temporarily unusable.
     */
    fun encrypt(plaintext: ByteArray): EncryptedPayload

    /**
     * @throws SessionCipherException.Integrity when the stored bytes are corrupt or tampered with.
     * @throws SessionCipherException.KeyInvalid when the key can never decrypt these bytes again.
     * @throws SessionCipherException.Unavailable when the provider is temporarily unusable.
     */
    fun decrypt(payload: EncryptedPayload): ByteArray
}
