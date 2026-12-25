package com.xylon.todo.core.auth.logging

import io.github.jan.supabase.logging.LogLevel
import io.github.jan.supabase.logging.SupabaseLoggingProcessor

fun interface LogSink {
    fun log(level: LogLevel, tag: String, message: String, throwable: Throwable?)
}

/**
 * Supabase SDK logging that strips credentials before they reach logcat.
 *
 * The SDK logs request and response details, so tokens, bearer headers, `apikey` values and
 * email addresses are redacted rather than filtered by log level alone.
 */
class RedactingLoggingProcessor(
    private val minLevel: LogLevel,
    private val sink: LogSink,
) : SupabaseLoggingProcessor {

    override fun isEnabled(level: LogLevel): Boolean =
        minLevel != LogLevel.NONE && level != LogLevel.NONE && level.ordinal >= minLevel.ordinal

    override fun processLog(level: LogLevel, tag: String, throwable: Throwable?, message: String) {
        if (!isEnabled(level)) return
        sink.log(level, tag, redact(message), throwable)
    }

    companion object {
        private const val REDACTED = "<redacted>"

        private val CREDENTIAL_JSON_FIELD = Regex(
            """("(?:access_token|refresh_token|id_token|provider_token|provider_refresh_token|password)"\s*:\s*")[^"]*(")""",
            RegexOption.IGNORE_CASE,
        )
        private val API_KEY_HEADER = Regex(
            """((?:apikey|api_key)["']?\s*[:=]\s*["']?)[^\s"',&}]+""",
            RegexOption.IGNORE_CASE,
        )
        private val BEARER_TOKEN = Regex("""(bearer\s+)[A-Za-z0-9\-._~+/]+=*""", RegexOption.IGNORE_CASE)
        private val JWT = Regex("""eyJ[A-Za-z0-9_-]{4,}\.[A-Za-z0-9_-]{4,}\.[A-Za-z0-9_-]{4,}""")
        private val EMAIL_ADDRESS = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")

        internal fun redact(message: String): String = message
            .replace(CREDENTIAL_JSON_FIELD, "$1$REDACTED$2")
            .replace(API_KEY_HEADER, "$1$REDACTED")
            .replace(BEARER_TOKEN, "$1$REDACTED")
            .replace(JWT, REDACTED)
            .replace(EMAIL_ADDRESS, REDACTED)
    }
}
