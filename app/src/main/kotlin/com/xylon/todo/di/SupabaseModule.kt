package com.xylon.todo.di

import com.xylon.todo.BuildConfig
import com.xylon.todo.core.auth.config.SupabaseClientOptions
import com.xylon.todo.core.auth.config.SupabaseConfig
import com.xylon.todo.core.auth.config.SupabaseEnvironment
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SupabaseModule {

    @Provides
    @Singleton
    fun provideSupabaseEnvironment(): SupabaseEnvironment =
        SupabaseConfig.fromBuildValues(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY)
            ?.let(SupabaseEnvironment::Configured)
            ?: SupabaseEnvironment.Unconfigured

    @Provides
    @Singleton
    fun provideSupabaseClientOptions(): SupabaseClientOptions =
        SupabaseClientOptions(debugLogging = BuildConfig.DEBUG)
}
