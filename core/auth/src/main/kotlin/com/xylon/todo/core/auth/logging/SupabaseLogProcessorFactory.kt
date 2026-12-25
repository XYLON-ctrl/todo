package com.xylon.todo.core.auth.logging

import io.github.jan.supabase.logging.LogLevel
import io.github.jan.supabase.logging.SupabaseLoggingProcessor

/** Creates one logging processor per log level, as the Supabase builder expects. */
fun interface SupabaseLogProcessorFactory {
    fun create(level: LogLevel): SupabaseLoggingProcessor
}
