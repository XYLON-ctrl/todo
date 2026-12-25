package com.xylon.todo.core.auth.session

import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.user.UserSession
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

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

    override suspend fun deleteSession() = mutex.withLock {
        store.clear()
    }
}
