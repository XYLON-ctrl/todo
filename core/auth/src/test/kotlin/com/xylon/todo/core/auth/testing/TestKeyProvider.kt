package com.xylon.todo.core.auth.testing

import com.xylon.todo.core.auth.crypto.SessionKeyProvider
import java.security.InvalidKeyException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Stands in for the Android Keystore with a plain AES key from the JCE so the crypto paths run
 * in JVM tests. [invalidated] reproduces `KeyPermanentlyInvalidatedException`, which is an
 * `InvalidKeyException` in the Android Keystore.
 */
internal class TestKeyProvider(
    private val invalidated: Boolean = false,
) : SessionKeyProvider {

    var deleteCount: Int = 0
        private set

    val key: SecretKey by lazy {
        KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    }

    override fun getOrCreateKey(): SecretKey {
        if (invalidated) throw InvalidKeyException("Key permanently invalidated")
        return key
    }

    override fun deleteKey() {
        deleteCount++
    }
}
