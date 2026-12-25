package com.xylon.todo.core.auth.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.xylon.todo.core.auth.auth.AuthRepository
import com.xylon.todo.core.auth.auth.SupabaseAuthRepository
import com.xylon.todo.core.auth.auth.UnconfiguredAuthRepository
import com.xylon.todo.core.auth.client.SupabaseClientProvider
import com.xylon.todo.core.auth.crypto.AesGcmSessionCipher
import com.xylon.todo.core.auth.crypto.AndroidKeystoreSessionKeyProvider
import com.xylon.todo.core.auth.crypto.SessionCipher
import com.xylon.todo.core.auth.crypto.SessionKeyProvider
import com.xylon.todo.core.auth.logging.AndroidLogSink
import com.xylon.todo.core.auth.logging.RedactingLoggingProcessor
import com.xylon.todo.core.auth.logging.SupabaseLogProcessorFactory
import com.xylon.todo.core.auth.profile.ProfileRepository
import com.xylon.todo.core.auth.profile.SupabaseProfileRepository
import com.xylon.todo.core.auth.profile.UnconfiguredProfileRepository
import com.xylon.todo.core.auth.session.EncryptedSessionStore
import com.xylon.todo.core.auth.session.KeystoreSessionManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.auth.SessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AuthModule {

    @Provides
    fun provideSupabaseLogProcessorFactory(): SupabaseLogProcessorFactory =
        SupabaseLogProcessorFactory { level -> RedactingLoggingProcessor(level, AndroidLogSink) }

    @Provides
    @Singleton
    @AuthScope
    fun provideAuthScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * A corrupt file must not crash the app or resurrect a half-written session: replace it with
     * empty preferences, which reads as "not signed in".
     */
    @Provides
    @Singleton
    fun provideSessionDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
            produceFile = {
                val directory = File(context.filesDir, "auth").apply { mkdirs() }
                File(directory, "session.preferences_pb")
            },
        )

    @Provides
    @Singleton
    fun provideSessionKeyProvider(): SessionKeyProvider = AndroidKeystoreSessionKeyProvider()

    @Provides
    @Singleton
    fun provideSessionCipher(keyProvider: SessionKeyProvider): SessionCipher =
        AesGcmSessionCipher(keyProvider)

    @Provides
    @Singleton
    fun provideSessionManager(store: EncryptedSessionStore): SessionManager = KeystoreSessionManager(store)

    @Provides
    @Singleton
    fun provideAuthRepository(
        clientProvider: SupabaseClientProvider,
        sessionManager: SessionManager,
        @AuthScope scope: CoroutineScope,
    ): AuthRepository = if (clientProvider.isConfigured) {
        SupabaseAuthRepository(clientProvider, sessionManager, scope)
    } else {
        UnconfiguredAuthRepository()
    }

    @Provides
    @Singleton
    fun provideProfileRepository(clientProvider: SupabaseClientProvider): ProfileRepository =
        if (clientProvider.isConfigured) {
            SupabaseProfileRepository(clientProvider)
        } else {
            UnconfiguredProfileRepository()
        }
}
