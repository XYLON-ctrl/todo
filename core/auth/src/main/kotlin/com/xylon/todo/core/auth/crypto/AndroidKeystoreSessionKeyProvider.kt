package com.xylon.todo.core.auth.crypto

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.inject.Inject

/**
 * Stores the session key in the Android Keystore, where it is non-exportable and, when the
 * device provides one, hardware-backed. The key never leaves the keystore; only ciphertext is
 * persisted.
 *
 * The key deliberately asks for nothing optional:
 * - no [KeyGenParameterSpec.Builder.setIsStrongBoxBacked]: StrongBox is separate hardware that
 *   most devices lack, and requesting it fails key generation there. Without the flag the
 *   platform still uses TEE-backed keys where available and plain software Keystore otherwise.
 * - no [KeyGenParameterSpec.Builder.setUserAuthenticationRequired]: the session must restore
 *   after a reboot before the user unlocks, otherwise every cold start would sign the user out.
 * - no attestation, so no Play Integrity dependency and no per-device certificate chain.
 */
class AndroidKeystoreSessionKeyProvider @Inject constructor(
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
) : SessionKeyProvider {

    private val keyStore: KeyStore by lazy {
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    }

    override fun getOrCreateKey(): SecretKey {
        val existing = keyStore.getEntry(keyAlias, null)
        if (existing is KeyStore.SecretKeyEntry) return existing.secretKey
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(keySpec(keyAlias))
        return generator.generateKey()
    }

    override fun deleteKey() {
        if (keyStore.containsAlias(keyAlias)) keyStore.deleteEntry(keyAlias)
    }

    companion object {
        const val DEFAULT_KEY_ALIAS = "todo.session.v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_SIZE_BITS = 256

        /** The security-relevant parameters of the session key, kept accessible for tests. */
        internal fun keySpec(alias: String): KeyGenParameterSpec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_SIZE_BITS)
            .setRandomizedEncryptionRequired(true)
            .build()
    }
}
