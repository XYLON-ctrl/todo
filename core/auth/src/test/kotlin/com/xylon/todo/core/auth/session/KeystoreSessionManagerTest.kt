@file:OptIn(kotlin.time.ExperimentalTime::class)

package com.xylon.todo.core.auth.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.xylon.todo.core.auth.crypto.AesGcmSessionCipher
import com.xylon.todo.core.auth.testing.SessionKeyFailure
import com.xylon.todo.core.auth.testing.TestKeyProvider
import com.xylon.todo.core.auth.testing.testSession
import io.github.jan.supabase.auth.user.UserSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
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
class KeystoreSessionManagerTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val keys = TestKeyProvider()
    private lateinit var file: File
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var manager: KeystoreSessionManager

    @Before
    fun setUp() {
        file = File(temporaryFolder.newFolder(), "session.preferences_pb")
        dataStore = createDataStore(file)
        manager = KeystoreSessionManager(EncryptedSessionStore(dataStore, AesGcmSessionCipher(keys)))
    }

    @Test
    fun `saves and loads a session`() = runBlocking {
        val session = testSession(accessToken = "access-1", refreshToken = "refresh-1")

        manager.saveSession(session)

        assertEquals(session, manager.loadSession())
    }

    @Test
    fun `fails with a dedicated exception when nothing is stored`() = runBlocking {
        assertThrows(NoStoredSessionException::class.java) { runBlocking { manager.loadSession() } }
        assertNull(manager.loadSessionOrNull())
    }

    @Test
    fun `logout removes the persisted session`() = runBlocking {
        manager.saveSession(testSession())

        manager.deleteSession()

        assertNull(dataStore.storedBlob())
        assertNull(manager.loadSessionOrNull())
    }

    @Test
    fun `restores the session after the process is replaced`() = runBlocking {
        val session = testSession(accessToken = "access-before-restart", refreshToken = "refresh-before-restart")
        manager.saveSession(session)

        // Process death: only the file and the Keystore key survive, everything else is new.
        val restartedFile = File(temporaryFolder.newFolder(), "session.preferences_pb")
        file.copyTo(restartedFile)
        val restartedManager = KeystoreSessionManager(
            EncryptedSessionStore(createDataStore(restartedFile), AesGcmSessionCipher(keys)),
        )

        assertEquals(session, restartedManager.loadSession())
    }

    @Test
    fun `an invalidated key fails closed and purges the session`() = runBlocking {
        manager.saveSession(testSession())
        val invalidatedKeys = TestKeyProvider(SessionKeyFailure.Invalidated)
        val managerWithInvalidKey = KeystoreSessionManager(
            EncryptedSessionStore(dataStore, AesGcmSessionCipher(invalidatedKeys)),
        )

        assertThrows(NoStoredSessionException::class.java) {
            runBlocking { managerWithInvalidKey.loadSession() }
        }
        assertEquals(1, invalidatedKeys.deleteCount)
        assertNull(dataStore.storedBlob())
    }

    @Test
    fun `logging out after an invalidated key leaves nothing behind`() = runBlocking {
        manager.saveSession(testSession())
        val managerWithInvalidKey = KeystoreSessionManager(
            EncryptedSessionStore(dataStore, AesGcmSessionCipher(TestKeyProvider(SessionKeyFailure.Invalidated))),
        )

        managerWithInvalidKey.deleteSession()

        assertNull(dataStore.storedBlob())
        assertNull(manager.loadSessionOrNull())
    }

    @Test
    fun `concurrent saves never corrupt the stored session`() = runBlocking {
        val sessions = (1..24).map { index ->
            testSession(accessToken = "access-$index", refreshToken = "refresh-$index")
        }

        coroutineScope {
            sessions.map { session ->
                async(Dispatchers.Default) { manager.saveSession(session) }
            }.awaitAll()
        }

        val loaded = manager.loadSession()
        assertTrue("stored session must be one of the written sessions", sessions.contains(loaded))
        assertEquals(loaded.accessToken.removePrefix("access-"), loaded.refreshToken.removePrefix("refresh-"))
    }

    @Test
    fun `a save racing a logout leaves either a complete session or nothing`() = runBlocking {
        val sessions = (1..10).map { index ->
            testSession(accessToken = "access-$index", refreshToken = "refresh-$index")
        }

        coroutineScope {
            sessions.forEachIndexed { index, session ->
                launch(Dispatchers.Default) {
                    if (index % 2 == 0) manager.deleteSession() else manager.saveSession(session)
                }
            }
        }

        val loaded: UserSession? = manager.loadSessionOrNull()
        if (loaded != null) {
            assertTrue("a surviving session must be complete", sessions.contains(loaded))
        }
        // Whatever the interleaving, reading again must not throw or return a half session.
        val secondRead = manager.loadSessionOrNull()
        if (secondRead != null) assertEquals(loaded, secondRead)
    }

    @Test
    fun `concurrent reads and writes stay consistent`() = runBlocking {
        val first = testSession(accessToken = "access-a", refreshToken = "refresh-a")
        val second = testSession(accessToken = "access-b", refreshToken = "refresh-b")
        manager.saveSession(first)

        coroutineScope {
            val writes = launch(Dispatchers.Default) { repeat(10) { manager.saveSession(second) } }
            val reads = (1..10).map {
                async(Dispatchers.Default) {
                    manager.loadSessionOrNull()
                }
            }
            writes.join()
            reads.awaitAll().forEach { session ->
                assertTrue(session == null || session == first || session == second)
            }
        }

        assertEquals(second, manager.loadSession())
    }

    @Test
    fun `a storage failure never destroys the session`() = runBlocking {
        val session = testSession(accessToken = "access-1", refreshToken = "refresh-1")
        manager.saveSession(session)
        val blob = dataStore.storedBlob()
        val unreadable = managerOver(FlakyDataStore(dataStore, failReads = true))

        assertThrows(SessionStorageException::class.java) { runBlocking { unreadable.loadSession() } }
        assertNull("a transient failure reads as signed out for this launch", unreadable.loadSessionOrNull())
        assertEquals("the ciphertext must survive a disk error", blob, dataStore.storedBlob())
        assertEquals(session, manager.loadSession())
    }

    @Test
    fun `a failed refresh write leaves the previous session loadable`() = runBlocking {
        val session = testSession(accessToken = "access-1", refreshToken = "refresh-1")
        manager.saveSession(session)
        val unwritable = managerOver(FlakyDataStore(dataStore, failWrites = true))

        assertThrows(SessionStorageException::class.java) {
            runBlocking { unwritable.saveSession(testSession(accessToken = "access-9", refreshToken = "refresh-9")) }
        }

        assertEquals("a failed refresh must not lose the old session", session, manager.loadSession())
    }

    @Test
    fun `cancellation during a load is not reported as a missing session`(): Unit = runBlocking {
        manager.saveSession(testSession())
        val hanging = managerOver(FlakyDataStore(dataStore, neverReads = true))

        assertThrows(TimeoutCancellationException::class.java) {
            runBlocking { withTimeout(100) { hanging.loadSessionOrNull() } }
        }
    }

    private fun managerOver(store: DataStore<Preferences>) =
        KeystoreSessionManager(EncryptedSessionStore(store, AesGcmSessionCipher(keys)))
}
