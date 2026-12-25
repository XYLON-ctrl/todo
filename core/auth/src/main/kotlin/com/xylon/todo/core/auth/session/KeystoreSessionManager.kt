package com.xylon.todo.core.auth.session

import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.user.UserSession
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

/**
 * [SessionManager] backed by the Keystore-encrypted [EncryptedSessionStore].
 *
 * Every operation takes a lock: the SDK saves from several coroutines (sign-in, refresh,
 * sign-out), and serialising them keeps a refresh from interleaving with a logout and
 * resurrecting a session the user just ended.
 */
class KeystoreSessionManager @Inject constructor(
    private val store: EncryptedSessionStore,
) : SessionManager {

    private val mutex = Mutex()

    override suspend fun saveSession(session: UserSession) = mutex.withLock {
        store.save(session)
    }

    override suspend fun loadSession(): UserSession = mutex.withLock {
        store.read() ?: throw NoStoredSessionException()
    }

    /**
     * The SDK default catches every `Exception`, which on the JVM includes
     * `CancellationException`. Reimplemented so a cancelled load stays cancelled instead of being
     * reported as "no session", while a transient storage failure still reads as signed out.
     */
    override suspend fun loadSessionOrNull(): UserSession? = try {
        loadSession()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    override suspend fun deleteSession() = mutex.withLock {
        store.clear()
    }
}
