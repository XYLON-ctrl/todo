package com.xylon.todo.core.auth.crypto

/** A GCM ciphertext together with the initialization vector it was produced with. */
class EncryptedPayload(
    val iv: ByteArray,
    val ciphertext: ByteArray,
)
