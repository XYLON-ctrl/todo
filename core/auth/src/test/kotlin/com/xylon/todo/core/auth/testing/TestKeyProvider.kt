package com.xylon.todo.core.auth.testing

import com.xylon.todo.core.auth.crypto.SessionKeyProvider
import java.security.InvalidKeyException
import java.security.KeyStoreException
import java.security.ProviderException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/** How the fake keystore misbehaves, mirroring the failure modes seen on real devices. */
internal enum class SessionKeyFailure {
    None,

    /** `KeyPermanentlyInvalidatedException`, an `InvalidKeyException` in the Android Keystore. */
    Invalidated,

    /** The keystore is momentarily unusable, e.g. while the device is locked. */
    Busy,

    /** The provider itself cannot serve keys; the key is fine, the keystore is not. */
    KeyStoreUnavailable,
}

/**
 * Stands in for the Android Keystore with a plain AES key from the JCE so the crypto paths run
 * in JVM tests.
 */
internal class TestKeyProvider(
    private val failure: SessionKeyFailure = SessionKeyFailure.None,
) : SessionKeyProvider {

    var deleteCount: Int = 0
        private set

    val key: SecretKey by lazy {
        KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    }

    override fun getOrCreateKey(): SecretKey = when (failure) {
        SessionKeyFailure.None -> key
        SessionKeyFailure.Invalidated -> throw InvalidKeyException("Key permanently invalidated")
        SessionKeyFailure.Busy -> throw ProviderException("Keystore is busy")
        SessionKeyFailure.KeyStoreUnavailable -> throw KeyStoreException("Keystore not initialized")
    }

    override fun deleteKey() {
        deleteCount++
    }
}
