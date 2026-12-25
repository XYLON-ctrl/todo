package com.xylon.todo.core.auth.testing

import io.github.jan.supabase.auth.exception.AuthRestException
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking

/**
 * Builds a real ktor [HttpResponse] (the SDK's exceptions require one) and closes the client
 * before returning, so no HTTP coroutines leak between tests.
 */
internal fun <T> withResponse(
    status: HttpStatusCode = HttpStatusCode.BadRequest,
    body: String = DEFAULT_ERROR_BODY,
    block: (HttpResponse) -> T,
): T {
    val client = HttpClient(
        MockEngine { respond(body, status, headersOf(HttpHeaders.ContentType, "application/json")) },
    )
    return try {
        block(runBlocking { client.get("https://test.supabase.co/auth/v1/token") })
    } finally {
        client.close()
    }
}

internal fun authError(
    code: String,
    status: HttpStatusCode = HttpStatusCode.BadRequest,
): AuthRestException = withResponse(status) { response ->
    AuthRestException(code, "server detail that must not reach the UI", response)
}

internal const val DEFAULT_ERROR_BODY = """{"error_code":"invalid_credentials","msg":"Invalid login credentials"}"""
