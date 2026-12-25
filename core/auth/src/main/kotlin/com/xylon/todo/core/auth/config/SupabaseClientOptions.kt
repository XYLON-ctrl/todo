package com.xylon.todo.core.auth.config

/**
 * Platform-level switches for the Supabase client, supplied by the app so that `core:auth` never
 * reads build configuration itself.
 */
data class SupabaseClientOptions(
    val debugLogging: Boolean = false,
)
