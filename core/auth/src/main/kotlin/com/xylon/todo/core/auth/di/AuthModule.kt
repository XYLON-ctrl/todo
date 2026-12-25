package com.xylon.todo.core.auth.di

import com.xylon.todo.core.auth.logging.AndroidLogSink
import com.xylon.todo.core.auth.logging.RedactingLoggingProcessor
import com.xylon.todo.core.auth.logging.SupabaseLogProcessorFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import javax.inject.Singleton
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.auth.SessionManager

@Module
@InstallIn(SingletonComponent::class)
object AuthModule {

    /** Memory-only until the Keystore implementation lands, so no token is ever written to disk. */
    @Provides
    @Singleton
    fun provideSessionManager(): SessionManager = MemorySessionManager()

    @Provides
    fun provideSupabaseLogProcessorFactory(): SupabaseLogProcessorFactory =
        SupabaseLogProcessorFactory { level -> RedactingLoggingProcessor(level, AndroidLogSink) }
}
