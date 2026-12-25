package com.xylon.todo.core.auth.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import java.io.File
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
