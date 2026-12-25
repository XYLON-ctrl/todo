package com.xylon.todo.core.auth.config

/**
 * Whether this build has usable Supabase credentials. `Unconfigured` is a supported state, not
 * an error: the app runs against fake repositories so screens and tests work without a project.
 */
sealed interface SupabaseEnvironment {

    val isConfigured: Boolean get() = this is Configured

    data class Configured(val config: SupabaseConfig) : SupabaseEnvironment

    data object Unconfigured : SupabaseEnvironment
}
