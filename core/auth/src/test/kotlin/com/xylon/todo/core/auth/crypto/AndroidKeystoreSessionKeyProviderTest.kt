package com.xylon.todo.core.auth.crypto

import android.security.keystore.KeyProperties
import com.xylon.todo.core.auth.session.EncryptedSessionStore
import com.xylon.todo.core.auth.session.SessionStorageException
import com.xylon.todo.core.auth.session.createDataStore
import com.xylon.todo.core.auth.session.storedBlob
import com.xylon.todo.core.auth.testing.TestKeyProvider
import com.xylon.todo.core.auth.testing.testSession
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * The JVM has no `AndroidKeyStore` provider (Robolectric does not ship one), so key material
 * itself is exercised with [TestKeyProvider]. What is verifiable here is the *shape* of the key
 * the app requests and how the real provider behaves when the platform keystore is missing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AndroidKeystoreSessionKeyProviderTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `key spec requires AES-256-GCM with no padding`() {
        val spec = AndroidKeystoreSessionKeyProvider.keySpec("alias")

        assertEquals(256, spec.keySize)
        assertEquals(listOf(KeyProperties.BLOCK_MODE_GCM), spec.blockModes.toList())
        assertEquals(listOf(KeyProperties.ENCRYPTION_PADDING_NONE), spec.encryptionPaddings.toList())
        assertEquals(KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT, spec.purposes)
        assertTrue("GCM needs a random IV per encryption", spec.isRandomizedEncryptionRequired)
    }

    @Test
    fun `key spec works on devices without strongbox`() {
        val spec = AndroidKeystoreSessionKeyProvider.keySpec("alias")

        // StrongBox is optional hardware; requesting it fails key generation on most devices.
        // Without the flag the platform uses a TEE-backed key where available and software
        // backing otherwise, so the same code runs on every device.
        assertFalse("StrongBox must never be required", spec.isStrongBoxBacked)
    }

    @Test
    fun `key spec does not require user authentication`() {
        val spec = AndroidKeystoreSessionKeyProvider.keySpec("alias")

        // Otherwise a cold start before the first unlock could not restore the session.
        assertFalse(spec.isUserAuthenticationRequired)
    }

    @Test
    fun `reports an unusable platform keystore as unavailable instead of crashing`() {
        val cipher = AesGcmSessionCipher(AndroidKeystoreSessionKeyProvider())

        assertThrows(SessionCipherException.Unavailable::class.java) { cipher.encrypt(ByteArray(8)) }
    }

    @Test
    fun `an unusable platform keystore never destroys a stored session`() = runBlocking {
        val file = File(temporaryFolder.newFolder(), "session.preferences_pb")
        val dataStore = createDataStore(file)
        val workingStore = EncryptedSessionStore(dataStore, AesGcmSessionCipher(TestKeyProvider()))
        workingStore.save(testSession(accessToken = "access-1", refreshToken = "refresh-1"))
        val blob = dataStore.storedBlob()

        // Real provider, no platform keystore: the record must survive untouched.
        val brokenStore = EncryptedSessionStore(
            dataStore,
            AesGcmSessionCipher(AndroidKeystoreSessionKeyProvider()),
        )

        assertThrows(SessionStorageException::class.java) { runBlocking { brokenStore.read() } }

        assertNotNull(blob)
        assertEquals("the session must survive an unavailable keystore", blob, dataStore.storedBlob())
    }
}
