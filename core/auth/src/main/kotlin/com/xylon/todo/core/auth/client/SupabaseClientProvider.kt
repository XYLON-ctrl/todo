package com.xylon.todo.core.auth.client

import com.xylon.todo.core.auth.config.SupabaseEnvironment
import io.github.jan.supabase.SupabaseClient
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lazily creates the Supabase client on first use, and only when credentials exist. Callers
 * check [isConfigured] first and fall back to the unconfigured repository otherwise.
 */
@Singleton
class SupabaseClientProvider private constructor(
    private val clientSource: () -> SupabaseClient?,
    val isConfigured: Boolean,
) {

    @Inject
    constructor(
        environment: SupabaseEnvironment,
        factory: SupabaseClientFactory,
    ) : this(
        clientSource = {
            (environment as? SupabaseEnvironment.Configured)?.let { factory.create(it.config) }
        },
        isConfigured = environment.isConfigured,
    )

    /** Binds an already-built client; used by tests and previews. */
    internal constructor(client: SupabaseClient) : this(clientSource = { client }, isConfigured = true)

    private val client: SupabaseClient? by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { clientSource() }

    internal fun clientOrNull(): SupabaseClient? = client

    internal fun requireClient(): SupabaseClient = checkNotNull(client) {
        "Supabase is not configured for this build; check docs/SUPABASE-SETUP.md"
    }
}
