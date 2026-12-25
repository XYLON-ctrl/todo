package com.xylon.todo.core.auth.client

import com.xylon.todo.core.auth.config.SupabaseEnvironment
import io.github.jan.supabase.SupabaseClient
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lazily creates the Supabase client on first use, and only when credentials exist. Callers
 * check [isConfigured] first and fall back to fake repositories otherwise.
 */
@Singleton
class SupabaseClientProvider @Inject constructor(
    private val environment: SupabaseEnvironment,
    private val factory: SupabaseClientFactory,
) {

    val isConfigured: Boolean = environment.isConfigured

    private val client: SupabaseClient? by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        when (environment) {
            is SupabaseEnvironment.Configured -> factory.create(environment.config)
            SupabaseEnvironment.Unconfigured -> null
        }
    }

    internal fun clientOrNull(): SupabaseClient? = client

    internal fun requireClient(): SupabaseClient = checkNotNull(client) {
        "Supabase is not configured for this build; check docs/SUPABASE-SETUP.md"
    }
}
