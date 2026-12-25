package com.xylon.todo.core.auth.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class SupabaseConfigTest {

    private val validKey =
        "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJyb2xlIjoiYW5vbiJ9.c2lnbmF0dXJlLXNlZ21lbnQ"

    @Test
    fun `accepts a hosted project url and a jwt anon key`() {
        val config = SupabaseConfig.create("https://abcdefgh.supabase.co", validKey)

        assertEquals("https://abcdefgh.supabase.co", config.url)
        assertEquals(validKey, config.anonKey)
    }

    @Test
    fun `accepts a publishable key`() {
        val config = SupabaseConfig.create("https://abcdefgh.supabase.co", "sb_publishable_abc123")

        assertEquals("sb_publishable_abc123", config.anonKey)
    }

    @Test
    fun `accepts loopback http for local development`() {
        val config = SupabaseConfig.create("http://10.0.2.2:54321", validKey)

        assertEquals("http://10.0.2.2:54321", config.url)
    }

    @Test
    fun `trims surrounding whitespace and a trailing slash`() {
        val config = SupabaseConfig.create("  https://abcdefgh.supabase.co/  ", "  $validKey  ")

        assertEquals("https://abcdefgh.supabase.co", config.url)
        assertEquals(validKey, config.anonKey)
    }

    @Test
    fun `rejects plain http for a remote host`() {
        assertThrows(IllegalArgumentException::class.java) {
            SupabaseConfig.create("http://abcdefgh.supabase.co", validKey)
        }
    }

    @Test
    fun `rejects a url with a module path`() {
        assertThrows(IllegalArgumentException::class.java) {
            SupabaseConfig.create("https://abcdefgh.supabase.co/auth/v1", validKey)
        }
    }

    @Test
    fun `rejects a url with credentials, query or fragment`() {
        assertThrows(IllegalArgumentException::class.java) {
            SupabaseConfig.create("https://user:pass@abcdefgh.supabase.co", validKey)
        }
        assertThrows(IllegalArgumentException::class.java) {
            SupabaseConfig.create("https://abcdefgh.supabase.co?apikey=1", validKey)
        }
        assertThrows(IllegalArgumentException::class.java) {
            SupabaseConfig.create("https://abcdefgh.supabase.co#fragment", validKey)
        }
    }

    @Test
    fun `rejects a non http scheme`() {
        assertThrows(IllegalArgumentException::class.java) {
            SupabaseConfig.create("ftp://abcdefgh.supabase.co", validKey)
        }
    }

    @Test
    fun `rejects a malformed key without echoing it`() {
        val secret = "not-a-valid-key-material"

        val error = assertThrows(IllegalArgumentException::class.java) {
            SupabaseConfig.create("https://abcdefgh.supabase.co", secret)
        }

        assert(!error.message.orEmpty().contains(secret)) { "exception must not echo the key" }
    }

    @Test
    fun `toString never contains the key`() {
        val config = SupabaseConfig.create("https://abcdefgh.supabase.co", validKey)

        assert(!config.toString().contains(validKey)) { "toString must not leak the key" }
    }

    @Test
    fun `blank build values mean unconfigured rather than invalid`() {
        assertNull(SupabaseConfig.fromBuildValues("", ""))
        assertNull(SupabaseConfig.fromBuildValues(null, validKey))
        assertNull(SupabaseConfig.fromBuildValues("https://abcdefgh.supabase.co", " "))
    }

    @Test
    fun `populated build values produce a config`() {
        val config = SupabaseConfig.fromBuildValues("https://abcdefgh.supabase.co", validKey)

        assertEquals(validKey, config?.anonKey)
    }
}
