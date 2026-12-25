package com.xylon.todo.core.auth.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.xylon.todo.core.auth.crypto.EncryptedPayload
import com.xylon.todo.core.auth.crypto.SessionCipher
import com.xylon.todo.core.auth.crypto.SessionCipherException
import io.github.jan.supabase.auth.user.UserSession
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import java.io.IOException
import java.util.Base64
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

/**
 * Persists the session as one AES-GCM blob in DataStore. The blob is written in a single
 * preference, so a reader can never observe an IV from one session with the ciphertext of
 * another.
 *
 * Failure handling is deliberately asymmetric:
 * - **Dead data** (bad envelope, failed authentication tag, unusable key, undecodable JSON) is
 *   deleted, because it can never become readable again and keeping it would only repeat the
 *   failure on every launch.
 * - **Transient failures** (I/O error, busy Keystore) throw [SessionStorageException] and keep
 *   the ciphertext: a disk hiccup or a locked device must not cost the user their session.
 * - Cancellation is always rethrown, so a cancelled caller never triggers a purge.
 *
 * Every path either returns a fully decrypted, parsed session or fails; there is no branch that
 * returns partially validated data.
 */
class EncryptedSessionStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val cipher: SessionCipher,
) {

    suspend fun save(session: UserSession) {
        val plaintext = sessionJson.encodeToString(UserSession.serializer(), session).encodeToByteArray()
        val payload = try {
            cipher.encrypt(plaintext)
        } catch (e: SessionCipherException) {
            // Nothing was written, so there is nothing to purge; the previous record stays.
            throw SessionStorageException("The session could not be encrypted", e)
        }
        editStorage { it[SESSION_BLOB] = encodeBlob(payload) }
    }

    /** @return the stored session, or null when absent or provably unrecoverable. */
    suspend fun read(): UserSession? {
        val blob = readBlob() ?: return null
        val payload = decodeBlob(blob) ?: return discardCorruptSession()

        val plaintext = try {
            cipher.decrypt(payload)
        } catch (e: SessionCipherException.Integrity) {
            return discardCorruptSession()
        } catch (e: SessionCipherException.KeyInvalid) {
            return discardCorruptSession()
        } catch (e: SessionCipherException.Unavailable) {
            throw SessionStorageException("The session cannot be decrypted right now", e)
        }

        return try {
            sessionJson.decodeFromString(UserSession.serializer(), plaintext.decodeToString())
        } catch (e: IllegalArgumentException) {
            discardCorruptSession()
        }
    }

    suspend fun clear() {
        editStorage { it.remove(SESSION_BLOB) }
    }

    private suspend fun readBlob(): String? = try {
        dataStore.data.first()[SESSION_BLOB]
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        throw SessionStorageException("The stored session could not be read", e)
    }

    private suspend fun editStorage(transform: (MutablePreferences) -> Unit) {
        try {
            dataStore.edit(transform)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            throw SessionStorageException("The stored session could not be written", e)
        }
    }

    /**
     * Best-effort delete of unrecoverable data. A failing delete is not reported: the caller
     * must end up signed out either way, and the next launch repeats the purge.
     */
    private suspend fun discardCorruptSession(): UserSession? {
        try {
            clear()
        } catch (e: SessionStorageException) {
            // Fail closed regardless: no session is returned.
        }
        return null
    }

    private fun encodeBlob(payload: EncryptedPayload): String = listOf(
        BLOB_VERSION,
        BASE64_ENCODER.encodeToString(payload.iv),
        BASE64_ENCODER.encodeToString(payload.ciphertext),
    ).joinToString(SEPARATOR)

    private fun decodeBlob(blob: String): EncryptedPayload? {
        val parts = blob.split(SEPARATOR)
        if (parts.size != 3 || parts[0] != BLOB_VERSION) return null
        return try {
            EncryptedPayload(
                iv = BASE64_DECODER.decode(parts[1]),
                ciphertext = BASE64_DECODER.decode(parts[2]),
            )
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    private companion object {
        const val BLOB_VERSION = "v1"
        const val SEPARATOR = "."
        val SESSION_BLOB = stringPreferencesKey("session_blob")
        val BASE64_ENCODER: Base64.Encoder = Base64.getEncoder()
        val BASE64_DECODER: Base64.Decoder = Base64.getDecoder()
    }
}

internal val sessionJson = Json {
    encodeDefaults = true
    ignoreUnknownKeys = true
}
