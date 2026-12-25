package com.xylon.todo.core.auth.client

import com.xylon.todo.core.auth.config.SupabaseClientOptions
import com.xylon.todo.core.auth.config.SupabaseConfig
import com.xylon.todo.core.auth.config.SupabaseEnvironment
import com.xylon.todo.core.auth.logging.LogSink
import com.xylon.todo.core.auth.logging.RedactingLoggingProcessor
import com.xylon.todo.core.auth.logging.SupabaseLogProcessorFactory
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseClientProviderTest {

    private val anonKey =
        "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJyb2xlIjoiYW5vbiJ9.c2lnbmF0dXJlLXNlZ21lbnQ"
    private val config = SupabaseConfig.create("https://abcdefgh.supabase.co", anonKey)

    private val silentLogSink = LogSink { _, _, _, _ -> }

    private fun provider(environment: SupabaseEnvironment) = SupabaseClientProvider(
        environment = environment,
        factory = SupabaseClientFactory(
            options = SupabaseClientOptions(debugLogging = false),
            loggingProcessorFactory = SupabaseLogProcessorFactory { level ->
                RedactingLoggingProcessor(level, silentLogSink)
            },
            sessionStore = MemorySessionManager(),
        ),
    )

    @Test
    fun `unconfigured builds expose no client`() {
        val provider = provider(SupabaseEnvironment.Unconfigured)

        assertFalse(provider.isConfigured)
        assertNull(provider.clientOrNull())
    }

    @Test(expected = IllegalStateException::class)
    fun `requiring a client without credentials fails fast`() {
        provider(SupabaseEnvironment.Unconfigured).requireClient()
    }

    @Test
    fun `configured builds create a client with the auth plugin installed`() {
        val provider = provider(SupabaseEnvironment.Configured(config))

        val client = provider.requireClient()

        assertTrue(provider.isConfigured)
        assertNotNull(client.auth)
        // Initializing until the SDK finishes its first attempt; never Authenticated without a session.
        assertTrue(client.auth.sessionStatus.value !is SessionStatus.Authenticated)
    }

    @Test
    fun `the client is created once and reused`() {
        val provider = provider(SupabaseEnvironment.Configured(config))

        assertTrue(provider.requireClient() === provider.requireClient())
    }

    @Test
    fun `no session is restored from storage`() {
        val client = provider(SupabaseEnvironment.Configured(config)).requireClient()

        assertNull(client.auth.currentSessionOrNull())
    }
}
