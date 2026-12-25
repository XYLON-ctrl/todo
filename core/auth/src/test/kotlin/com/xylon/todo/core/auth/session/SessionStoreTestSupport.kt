package com.xylon.todo.core.auth.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import java.io.File
import java.io.IOException
import java.util.Base64

internal val sessionBlobKey = stringPreferencesKey("session_blob")

internal fun createDataStore(file: File): DataStore<Preferences> = PreferenceDataStoreFactory.create(
    scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
    produceFile = { file },
)

internal suspend fun DataStore<Preferences>.storedBlob(): String? = data.first()[sessionBlobKey]

internal suspend fun DataStore<Preferences>.writeRawBlob(blob: String) {
    edit { it[sessionBlobKey] = blob }
}

internal fun base64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

/** A structurally valid blob whose ciphertext cannot be authenticated. */
internal suspend fun DataStore<Preferences>.writeCorruptBlob() {
    writeRawBlob("v1.c29tZS1pdi1ieXRlcw.bm90LWEtdGFnLWJ1dC1sb25nLWVub3VnaA")
}

/**
 * A DataStore that misbehaves on demand while delegating to a real one, so tests can separate
 * "the disk is having a bad day" from "the stored bytes are dead".
 */
internal class FlakyDataStore(
    private val delegate: DataStore<Preferences>? = null,
    private val failReads: Boolean = false,
    private val failWrites: Boolean = false,
    private val neverReads: Boolean = false,
) : DataStore<Preferences> {

    var writeAttempts: Int = 0
        private set

    override val data: Flow<Preferences> = flow {
        if (neverReads) awaitCancellation()
        if (failReads) throw IOException("Disk unavailable")
        emit(delegate?.data?.first() ?: emptyPreferences())
    }

    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
        writeAttempts++
        if (failWrites) throw IOException("Disk full")
        return delegate?.updateData(transform) ?: transform(emptyPreferences())
    }
}
