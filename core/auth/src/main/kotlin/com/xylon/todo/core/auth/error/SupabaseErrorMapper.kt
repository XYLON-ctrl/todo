package com.xylon.todo.core.auth.error

import com.xylon.todo.core.auth.auth.AuthErrorKeys
import com.xylon.todo.core.auth.auth.AuthFields
import com.xylon.todo.core.common.AppError
import io.github.jan.supabase.auth.exception.AuthErrorCode
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.exception.AuthWeakPasswordException
import io.github.jan.supabase.auth.exception.SessionRequiredException
import io.github.jan.supabase.auth.exception.TokenExpiredException
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import java.io.IOException

/**
 * Maps SDK and transport failures onto the domain [AppError] taxonomy.
 *
 * Server descriptions are never forwarded: they can echo request details, and the UI is
 * responsible for copy. Authentication failures are deliberately coarse so responses cannot
 * be used to enumerate accounts.
 */
object SupabaseErrorMapper {

    fun map(throwable: Throwable): AppError = when (throwable) {
        // Both are plain Exceptions in the SDK, not RestExceptions, so they would otherwise
        // fall through to Unknown. They mean "no usable session", which is authentication.
        is SessionRequiredException -> AppError.Unauthorized
        is TokenExpiredException -> AppError.Unauthorized
        is AuthWeakPasswordException -> validation(AuthFields.PASSWORD, AuthErrorKeys.PASSWORD_WEAK)
        is AuthRestException -> mapAuthRest(throwable)
        is RestException -> mapStatus(throwable.statusCode)
        is HttpRequestTimeoutException -> AppError.Network
        is HttpRequestException -> AppError.Network
        is IOException -> AppError.Network
        else -> AppError.Unknown
    }

    private fun mapAuthRest(exception: AuthRestException): AppError = when (exception.errorCode) {
        AuthErrorCode.EmailExists, AuthErrorCode.UserAlreadyExists ->
            validation(AuthFields.EMAIL, AuthErrorKeys.EMAIL_IN_USE)
        AuthErrorCode.InvalidCredentials -> AppError.Unauthorized
        AuthErrorCode.EmailNotConfirmed -> validation(AuthFields.EMAIL, AuthErrorKeys.EMAIL_NOT_CONFIRMED)
        AuthErrorCode.EmailAddressInvalid -> validation(AuthFields.EMAIL, AuthErrorKeys.EMAIL_INVALID)
        AuthErrorCode.WeakPassword -> validation(AuthFields.PASSWORD, AuthErrorKeys.PASSWORD_WEAK)
        AuthErrorCode.UserBanned,
        AuthErrorCode.SignupDisabled,
        AuthErrorCode.EmailProviderDisabled,
        AuthErrorCode.ProviderDisabled,
        -> AppError.Forbidden
        AuthErrorCode.OverRequestRateLimit,
        AuthErrorCode.OverEmailSendRateLimit,
        AuthErrorCode.OverSmsSendRateLimit,
        -> AppError.Server(429)
        AuthErrorCode.RequestTimeout -> AppError.Network
        AuthErrorCode.SessionExpired,
        AuthErrorCode.SessionNotFound,
        AuthErrorCode.BadJwt,
        AuthErrorCode.RefreshTokenNotFound,
        AuthErrorCode.RefreshTokenAlreadyUsed,
        AuthErrorCode.UserNotFound,
        -> AppError.Unauthorized
        else -> mapStatus(exception.statusCode)
    }

    private fun mapStatus(statusCode: Int): AppError = when {
        statusCode == 400 || statusCode == 422 -> AppError.Validation()
        statusCode == 401 -> AppError.Unauthorized
        statusCode == 403 -> AppError.Forbidden
        statusCode == 404 -> AppError.NotFound
        statusCode == 409 -> AppError.Conflict
        statusCode == 429 -> AppError.Server(429)
        statusCode in 500..599 -> AppError.Server(statusCode)
        else -> AppError.Unknown
    }

    private fun validation(field: String, errorKey: String): AppError =
        AppError.Validation(mapOf(field to errorKey))
}
