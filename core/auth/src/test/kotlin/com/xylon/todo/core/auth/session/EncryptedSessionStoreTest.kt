@file:OptIn(kotlin.time.ExperimentalTime::class)

package com.xylon.todo.core.auth.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.xylon.todo.core.auth.crypto.AesGcmSessionCipher
import com.xylon.todo.core.auth.testing.SessionKeyFailure
import com.xylon.todo.core.auth.testing.TestKeyProvider
import com.xylon.todo.core.auth.testing.testSession
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EncryptedSessionStoreTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val keys = TestKeyProvider()
    private val cipher = AesGcmSessionCipher(keys)

    private lateinit var file: File
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var store: EncryptedSessionStore

    @Before
    fun setUp() {
        file = File(temporaryFolder.newFolder(), "session.preferences_pb")
        dataStore = createDataStore(file)
        store = EncryptedSessionStore(dataStore, cipher)
    }

    @Test
    fun `round trips a session`() = runBlocking {
        val session = testSession(accessToken = "access-1", refreshToken = "refresh-1")

        store.save(session)

        assertEquals(session, store.read())
    }

    @Test
    fun `persists only ciphertext`() = runBlocking {
        store.save(testSession(accessToken = "access-1", refreshToken = "refresh-1"))

        val blob = dataStore.storedBlob()

        assertNotNull(blob)
        assert(!blob!!.contains("access-1")) { "plaintext access token must not be persisted" }
        assert(!blob.contains("refresh-1")) { "plaintext refresh token must not be persisted" }
    }

    @Test
    fun `returns null when nothing is stored`() = runBlocking {
        assertNull(store.read())
    }

    @Test
    fun `clear removes the stored session`() = runBlocking {
        store.save(testSession())

        store.clear()

        assertNull(dataStore.storedBlob())
        assertNull(store.read())
    }

    @Test
    fun `drops a blob that is not valid base64 and purges it`() = runBlocking {
        dataStore.writeRawBlob("v1.not-base64.not-base64")

        assertNull(store.read())
        assertNull(dataStore.storedBlob())
    }

    @Test
    fun `drops a blob with an unknown version and purges it`() = runBlocking {
        dataStore.writeRawBlob("v2.${base64(ByteArray(12))}.${base64(ByteArray(32))}")

        assertNull(store.read())
        assertNull(dataStore.storedBlob())
    }

    @Test
    fun `drops a truncated blob and purges it`() = runBlocking {
        store.save(testSession())
        val blob = dataStore.storedBlob()!!
        dataStore.writeRawBlob(blob.substringBeforeLast("."))

        assertNull(store.read())
        assertNull(dataStore.storedBlob())
    }

    @Test
    fun `drops a tampered ciphertext and purges it`() = runBlocking {
        store.save(testSession())
        val (version, iv, ciphertext) = dataStore.storedBlob()!!.split(".")
        val tampered = ciphertext.toByteArray().also { it[it.lastIndex] = (it.last().toInt() xor 0x01).toByte() }

        dataStore.writeRawBlob(listOf(version, iv, base64(tampered)).joinToString("."))

        assertNull(store.read())
        assertNull(dataStore.storedBlob())
    }

    @Test
    fun `drops a blob written with another key and purges it`() = runBlocking {
        store.save(testSession())
        val otherKeyStore = EncryptedSessionStore(dataStore, AesGcmSessionCipher(TestKeyProvider()))

        assertNull(otherKeyStore.read())
        assertNull(dataStore.storedBlob())
    }

    @Test
    fun `restores a session from bytes written by a previous process`() = runBlocking {
        val session = testSession(accessToken = "access-before-restart", refreshToken = "refresh-before-restart")
        store.save(session)

        // Model process death: the DataStore instance dies with the process, the file survives,
        // and a brand-new store and manager read it back.
        val restartedFile = File(temporaryFolder.newFolder(), "session.preferences_pb")
        file.copyTo(restartedFile)
        // The Keystore key also survives process death, so the same cipher is reused.
        val restartedStore = EncryptedSessionStore(createDataStore(restartedFile), cipher)

        assertEquals(session, restartedStore.read())
    }

    @Test
    fun `keeps the record when the disk cannot be read`() = runBlocking {
        val session = testSession(accessToken = "access-1", refreshToken = "refresh-1")
        store.save(session)
        val blob = dataStore.storedBlob()
        val unreadable = EncryptedSessionStore(FlakyDataStore(dataStore, failReads = true), cipher)

        val failure = assertThrows(SessionStorageException::class.java) {
            runBlocking { unreadable.read() }
        }

        assertTrue("a disk error must surface as a storage failure", failure.cause is java.io.IOException)
        assertEquals("a transient read error must not purge the session", blob, dataStore.storedBlob())
        assertEquals(session, store.read())
    }

    @Test
    fun `keeps the previous record when a write fails`() = runBlocking {
        val stored = testSession(accessToken = "access-1", refreshToken = "refresh-1")
        store.save(stored)
        val blob = dataStore.storedBlob()
        val unwritable = EncryptedSessionStore(FlakyDataStore(dataStore, failWrites = true), cipher)

        assertThrows(SessionStorageException::class.java) {
            runBlocking { unwritable.save(testSession(accessToken = "access-2", refreshToken = "refresh-2")) }
        }

        assertEquals("a failed write must leave the old session intact", blob, dataStore.storedBlob())
        assertEquals(stored, store.read())
    }

    @Test
    fun `keeps the record and the key while the keystore is busy`() = runBlocking {
        val session = testSession(accessToken = "access-1", refreshToken = "refresh-1")
        store.save(session)
        val blob = dataStore.storedBlob()
        val busyKeys = TestKeyProvider(SessionKeyFailure.Busy)
        val busyStore = EncryptedSessionStore(dataStore, AesGcmSessionCipher(busyKeys))

        assertThrows(SessionStorageException::class.java) {
            runBlocking { busyStore.read() }
        }

        assertEquals("a busy keystore must not purge the session", blob, dataStore.storedBlob())
        assertEquals("a busy keystore must not delete the key", 0, busyKeys.deleteCount)
        assertEquals(session, store.read())
    }

    @Test
    fun `keeps the record when the keystore provider is unavailable`() = runBlocking {
        store.save(testSession())
        val blob = dataStore.storedBlob()
        val unavailableKeys = TestKeyProvider(SessionKeyFailure.KeyStoreUnavailable)
        val brokenStore = EncryptedSessionStore(dataStore, AesGcmSessionCipher(unavailableKeys))

        assertThrows(SessionStorageException::class.java) {
            runBlocking { brokenStore.read() }
        }

        assertEquals(blob, dataStore.storedBlob())
        assertEquals(0, unavailableKeys.deleteCount)
    }

    @Test
    fun `drops a payload that decrypts but is not a session`() = runBlocking {
        // Authentic ciphertext, garbage plaintext: integrity holds, deserialization cannot.
        val payload = cipher.encrypt("""{"unexpected":"shape"}""".encodeToByteArray())
        dataStore.writeRawBlob("v1.${base64(payload.iv)}.${base64(payload.ciphertext)}")

        assertNull(store.read())
        assertNull("undecodable plaintext must be purged", dataStore.storedBlob())
    }

    @Test
    fun `propagates cancellation instead of treating it as corruption`() = runBlocking {
        val hanging = FlakyDataStore(dataStore, neverReads = true)
        val hangingStore = EncryptedSessionStore(hanging, cipher)

        assertThrows(TimeoutCancellationException::class.java) {
            runBlocking { withTimeout(100) { hangingStore.read() } }
        }

        assertEquals("a cancelled read must not purge anything", 0, hanging.writeAttempts)
    }
}
