package com.xylon.todo.core.auth.logging

import io.github.jan.supabase.logging.LogLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RedactingLoggingProcessorTest {

    private val recorded = mutableListOf<Pair<LogLevel, String>>()
    private val recordingSink = LogSink { level, _, message, _ -> recorded += level to message }

    private fun processor(minLevel: LogLevel = LogLevel.DEBUG) =
        RedactingLoggingProcessor(minLevel, recordingSink)

    @Test
    fun `redacts credential json fields`() {
        val message =
            """{"access_token":"abc.def.ghi","refresh_token":"refresh-value","password":"hunter2"}"""

        val redacted = RedactingLoggingProcessor.redact(message)

        assertFalse(redacted.contains("abc.def.ghi"))
        assertFalse(redacted.contains("refresh-value"))
        assertFalse(redacted.contains("hunter2"))
        assertTrue(redacted.contains("\"access_token\":\"<redacted>\""))
        assertTrue(redacted.contains("\"password\":\"<redacted>\""))
    }

    @Test
    fun `redacts bearer tokens, api keys and raw jwts`() {
        val jwt = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.dozjgNryP4J3jVmNHl0w5N_XgL0n3I9PlFUP0THsR8U"
        val message = "Authorization: Bearer $jwt apikey=anon-key-value url=$jwt"

        val redacted = RedactingLoggingProcessor.redact(message)

        assertFalse(redacted.contains(jwt))
        assertFalse(redacted.contains("anon-key-value"))
        assertTrue(redacted.contains("Bearer <redacted>"))
        assertTrue(redacted.contains("apikey=<redacted>"))
    }

    @Test
    fun `redacts email addresses`() {
        val redacted = RedactingLoggingProcessor.redact("signup failed for someone@example.com")

        assertFalse(redacted.contains("someone@example.com"))
        assertEquals("signup failed for <redacted>", redacted)
    }

    @Test
    fun `keeps unrelated log text intact`() {
        val message = "GET https://abcdefgh.supabase.co/auth/v1/token completed in 120ms"

        assertEquals(message, RedactingLoggingProcessor.redact(message))
    }

    @Test
    fun `drops messages below the configured level`() {
        processor(minLevel = LogLevel.WARNING).processLog(LogLevel.DEBUG, "tag", null, "verbose")

        assertTrue(recorded.isEmpty())
    }

    @Test
    fun `forwards messages at or above the configured level`() {
        val processor = processor(minLevel = LogLevel.WARNING)

        processor.processLog(LogLevel.WARNING, "tag", null, "careful")
        processor.processLog(LogLevel.ERROR, "tag", null, "broken")

        assertEquals(listOf(LogLevel.WARNING, LogLevel.ERROR), recorded.map { it.first })
    }

    @Test
    fun `never logs when the level is none`() {
        val processor = processor(minLevel = LogLevel.NONE)

        assertFalse(processor.isEnabled(LogLevel.ERROR))
        processor.processLog(LogLevel.ERROR, "tag", null, "broken")

        assertTrue(recorded.isEmpty())
    }

    @Test
    fun `applies redaction before the message reaches the sink`() {
        processor().processLog(LogLevel.INFO, "tag", null, """{"refresh_token":"secret-value"}""")

        assertEquals(1, recorded.size)
        assertFalse(recorded.single().second.contains("secret-value"))
    }
}
