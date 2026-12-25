package com.xylon.todo.core.auth.config

import java.net.URI

/**
 * Validated Supabase credentials.
 *
 * Construction fails loudly on a malformed value and never echoes the key material in the
 * exception message, because those messages end up in crash reports.
 */
class SupabaseConfig private constructor(
    val url: String,
    val anonKey: String,
) {

    override fun equals(other: Any?): Boolean =
        other is SupabaseConfig && other.url == url && other.anonKey == anonKey

    override fun hashCode(): Int = 31 * url.hashCode() + anonKey.hashCode()

    /** The key is deliberately excluded so it cannot leak through string interpolation. */
    override fun toString(): String = "SupabaseConfig(url=$url, anonKey=<redacted>)"

    companion object {
        private val LOOPBACK_HOSTS = setOf("localhost", "127.0.0.1", "10.0.2.2")
        private const val PUBLISHABLE_KEY_PREFIX = "sb_publishable_"
        private const val JWT_SEGMENT_COUNT = 3
        private const val MIN_JWT_SEGMENT_LENGTH = 8

        /**
         * Returns null when either value is blank, so the app can run in unconfigured mode
         * with fake repositories instead of failing at startup.
         */
        fun fromBuildValues(url: String?, anonKey: String?): SupabaseConfig? =
            if (url.isNullOrBlank() || anonKey.isNullOrBlank()) null else create(url, anonKey)

        fun create(url: String, anonKey: String): SupabaseConfig {
            val normalizedUrl = url.trim().trimEnd('/')
            val normalizedKey = anonKey.trim()
            require(normalizedUrl.isNotEmpty()) { "Supabase URL must not be blank" }
            require(normalizedKey.isNotEmpty()) { "Supabase anon key must not be blank" }
            validateUrl(normalizedUrl)
            require(isAcceptableKey(normalizedKey)) {
                "Supabase anon key must be a JWT or an '$PUBLISHABLE_KEY_PREFIX…' publishable key"
            }
            return SupabaseConfig(normalizedUrl, normalizedKey)
        }

        private fun validateUrl(url: String) {
            val uri = runCatching { URI(url) }.getOrNull()
                ?: throw IllegalArgumentException("Supabase URL is not a valid URI")
            require(uri.userInfo == null) { "Supabase URL must not contain credentials" }
            require(uri.rawQuery == null && uri.rawFragment == null) {
                "Supabase URL must not contain a query or fragment"
            }
            require(uri.path.isNullOrEmpty() || uri.path == "/") {
                "Supabase URL must not contain a path; supabase-kt appends module paths itself"
            }
            val host = uri.host
            require(!host.isNullOrBlank()) { "Supabase URL must contain a host" }
            val scheme = uri.scheme?.lowercase()
            val isLoopback = host.lowercase() in LOOPBACK_HOSTS
            require(scheme == "https" || (scheme == "http" && isLoopback)) {
                "Supabase URL must use https; http is allowed only for loopback hosts"
            }
        }

        private fun isAcceptableKey(key: String): Boolean {
            if (key.startsWith(PUBLISHABLE_KEY_PREFIX)) return key.length > PUBLISHABLE_KEY_PREFIX.length
            val segments = key.split('.')
            return segments.size == JWT_SEGMENT_COUNT &&
                segments.all { it.length >= MIN_JWT_SEGMENT_LENGTH }
        }
    }
}
