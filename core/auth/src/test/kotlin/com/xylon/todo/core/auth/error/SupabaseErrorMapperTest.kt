package com.xylon.todo.core.auth.error

import com.xylon.todo.core.auth.auth.AuthErrorKeys
import com.xylon.todo.core.auth.auth.AuthFields
import com.xylon.todo.core.auth.testing.authError
import com.xylon.todo.core.auth.testing.withResponse
import com.xylon.todo.core.common.AppError
import io.github.jan.supabase.auth.exception.AuthWeakPasswordException
import io.github.jan.supabase.auth.exception.SessionRequiredException
import io.github.jan.supabase.auth.exception.TokenExpiredException
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.UnknownRestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.http.HttpStatusCode
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.net.UnknownHostException

class SupabaseErrorMapperTest {

    @Test
    fun `maps a duplicate email to a field error`() {
        assertEquals(
            AppError.Validation(mapOf(AuthFields.EMAIL to AuthErrorKeys.EMAIL_IN_USE)),
            SupabaseErrorMapper.map(authError("email_exists")),
        )
    }

    @Test
    fun `maps invalid credentials to unauthorized without detail`() {
        val mapped = SupabaseErrorMapper.map(authError("invalid_credentials"))

        assertEquals(AppError.Unauthorized, mapped)
    }

    @Test
    fun `maps an unconfirmed email to a field error`() {
        assertEquals(
            AppError.Validation(mapOf(AuthFields.EMAIL to AuthErrorKeys.EMAIL_NOT_CONFIRMED)),
            SupabaseErrorMapper.map(authError("email_not_confirmed")),
        )
    }

    @Test
    fun `maps a weak password exception to a password field error`() {
        val exception = withResponse { response ->
            AuthWeakPasswordException(
                description = "Password is too weak",
                response = response,
                reasons = listOf("Password should contain at least one character of each: abcdefghijklmnopqrstuvwxyz"),
            )
        }

        assertEquals(
            AppError.Validation(mapOf(AuthFields.PASSWORD to AuthErrorKeys.PASSWORD_WEAK)),
            SupabaseErrorMapper.map(exception),
        )
    }

    @Test
    fun `maps a banned or disabled account to forbidden`() {
        assertEquals(AppError.Forbidden, SupabaseErrorMapper.map(authError("user_banned")))
        assertEquals(AppError.Forbidden, SupabaseErrorMapper.map(authError("signup_disabled")))
        assertEquals(AppError.Forbidden, SupabaseErrorMapper.map(authError("email_provider_disabled")))
    }

    @Test
    fun `maps rate limiting to a retryable server error`() {
        assertEquals(AppError.Server(429), SupabaseErrorMapper.map(authError("over_request_rate_limit", HttpStatusCode.TooManyRequests)))
    }

    @Test
    fun `maps expired sessions to unauthorized`() {
        assertEquals(AppError.Unauthorized, SupabaseErrorMapper.map(authError("session_expired", HttpStatusCode.Unauthorized)))
        assertEquals(AppError.Unauthorized, SupabaseErrorMapper.map(authError("refresh_token_not_found", HttpStatusCode.BadRequest)))
    }

    @Test
    fun `falls back to the status code for unknown error codes`() {
        assertEquals(
            AppError.Server(503),
            SupabaseErrorMapper.map(authError("something_new", HttpStatusCode.ServiceUnavailable)),
        )
        assertEquals(
            AppError.Unauthorized,
            SupabaseErrorMapper.map(authError("something_new", HttpStatusCode.Unauthorized)),
        )
        assertEquals(
            AppError.Validation(),
            SupabaseErrorMapper.map(authError("something_new", HttpStatusCode.UnprocessableEntity)),
        )
        assertEquals(
            AppError.Unknown,
            SupabaseErrorMapper.map(authError("something_new", HttpStatusCode.Continue)),
        )
    }

    @Test
    fun `maps non-auth rest exceptions by status`() {
        assertEquals(
            AppError.NotFound,
            SupabaseErrorMapper.map(
                withResponse(HttpStatusCode.NotFound) { response -> UnknownRestException("missing", response) },
            ),
        )
    }

    @Test
    fun `maps transport failures to network errors`() {
        assertEquals(
            AppError.Network,
            SupabaseErrorMapper.map(HttpRequestTimeoutException("https://test.supabase.co/auth/v1/token", 1_000)),
        )
        assertEquals(AppError.Network, SupabaseErrorMapper.map(IOException("offline")))
        assertEquals(AppError.Network, SupabaseErrorMapper.map(UnknownHostException("no dns")))
        assertEquals(
            AppError.Network,
            SupabaseErrorMapper.map(HttpRequestException("no route", request = HttpRequestBuilder())),
        )
    }

    @Test
    fun `maps session failures to unauthorized`() {
        // Both are plain Exceptions in the SDK, not RestExceptions: without an explicit branch
        // they would fall through to Unknown and the UI would offer a pointless retry.
        assertEquals(
            AppError.Unauthorized,
            SupabaseErrorMapper.map(SessionRequiredException("https://test.supabase.co/rest/v1/profiles")),
        )
        assertEquals(AppError.Unauthorized, SupabaseErrorMapper.map(TokenExpiredException()))
    }

    @Test
    fun `maps anything else to unknown`() {
        assertEquals(AppError.Unknown, SupabaseErrorMapper.map(IllegalStateException("unexpected")))
    }
}
