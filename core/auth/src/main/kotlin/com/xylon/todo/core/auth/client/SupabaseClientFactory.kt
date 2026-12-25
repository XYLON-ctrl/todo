package com.xylon.todo.core.auth.client

import com.xylon.todo.core.auth.config.SupabaseClientOptions
import com.xylon.todo.core.auth.config.SupabaseConfig
import com.xylon.todo.core.auth.logging.SupabaseLogProcessorFactory
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.FlowType
import io.github.jan.supabase.auth.MemoryCodeVerifierCache
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.logging.LogLevel
import io.github.jan.supabase.postgrest.Postgrest
import javax.inject.Inject

/**
 * Builds the single Supabase client for the process. Every plugin the app needs is installed
 * here so configuration stays in one place.
 */
class SupabaseClientFactory @Inject constructor(
    private val options: SupabaseClientOptions,
    private val loggingProcessorFactory: SupabaseLogProcessorFactory,
    private val sessionStore: SessionManager,
) {

    fun create(config: SupabaseConfig): SupabaseClient = createSupabaseClient(
        supabaseUrl = config.url,
        supabaseKey = config.anonKey,
    ) {
        defaultLogLevel = if (options.debugLogging) LogLevel.DEBUG else LogLevel.INFO
        defaultLoggingFactory = { level -> loggingProcessorFactory.create(level) }
        install(Auth) {
            alwaysAutoRefresh = true
            // Always explicit: the SDK defaults write tokens and the PKCE verifier to plain
            // SharedPreferences. Implicit flow has no redirect round-trip in v1.
            sessionManager = sessionStore
            flowType = FlowType.IMPLICIT
            codeVerifierCache = MemoryCodeVerifierCache()
        }
        install(Postgrest) {
            // Fail locally instead of sending an anonymous request: the anon key would be
            // rejected by RLS anyway, and the round trip only delays the error.
            requireValidSession = true
        }
    }
}
