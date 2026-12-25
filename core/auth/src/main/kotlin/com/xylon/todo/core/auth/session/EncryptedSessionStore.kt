package com.xylon.todo.core.auth.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.xylon.todo.core.auth.crypto.EncryptedPayload
import com.xylon.todo.core.auth.crypto.SessionCipher
import com.xylon.todo.core.auth.crypto.SessionCipherException
import io.github.jan.supabase.auth.user.UserSession
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import java.util.Base64
import javax.inject.Inject

/**
 * Persists the session as one AES-GCM blob in DataStore. The blob is written in a single
 * preference, so a reader can never observe an IV from one session with the ciphertext of
 * another. Anything that cannot be authenticated and decoded is deleted rather than trusted.
 */
class EncryptedSessionStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val cipher: SessionCipher,
) {

    suspend fun save(session: UserSession) {
        val plaintext = sessionJson.encodeToString(UserSession.serializer(), session).encodeToByteArray()
        val payload = cipher.encrypt(plaintext)
        val blob = encodeBlob(payload)
        dataStore.edit { it[SESSION_BLOB] = blob }
    }

    /** @return the stored session, or null when absent, corrupted or no longer decryptable. */
    suspend fun read(): UserSession? {
        val blob = dataStore.data.first()[SESSION_BLOB] ?: return null
        val payload = decodeBlob(blob) ?: return dropStoredSession()
        val plaintext = try {
            cipher.decrypt(payload)
        } catch (e: SessionCipherException) {
            return dropStoredSession()
        }
        return runCatching {
            sessionJson.decodeFromString(UserSession.serializer(), plaintext.decodeToString())
        }.getOrNull() ?: dropStoredSession()
    }

    suspend fun clear() {
        dataStore.edit { it.remove(SESSION_BLOB) }
    }

    private suspend fun dropStoredSession(): UserSession? {
        clear()
        return null
    }

    private fun encodeBlob(payload: EncryptedPayload): String = listOf(
        BLOB_VERSION,
        BASE64.encodeToString(payload.iv),
        BASE64.encodeToString(payload.ciphertext),
    ).joinToString(SEPARATOR)

    private fun decodeBlob(blob: String): EncryptedPayload? {
        val parts = blob.split(SEPARATOR)
        if (parts.size != 3 || parts[0] != BLOB_VERSION) return null
        return runCatching {
            EncryptedPayload(
                iv = BASE64_DECODER.decode(parts[1]),
                ciphertext = BASE64_DECODER.decode(parts[2]),
            )
        }.getOrNull()
    }

    private companion object {
        const val BLOB_VERSION = "v1"
        const val SEPARATOR = "."
        val SESSION_BLOB = stringPreferencesKey("session_blob")
        val BASE64: Base64.Encoder = Base64.getEncoder()
        val BASE64_DECODER: Base64.Decoder = Base64.getDecoder()
    }
}

internal val sessionJson = Json {
    encodeDefaults = true
    ignoreUnknownKeys = true
}
