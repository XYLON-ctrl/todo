package com.xylon.todo.feature.auth

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.xylon.todo.R
import com.xylon.todo.core.auth.auth.AuthErrorKeys
import com.xylon.todo.core.auth.auth.CredentialsValidator
import com.xylon.todo.core.common.AppError

/**
 * Turns domain failures into prose. Domain and validation layers only carry keys, so all copy
 * lives in `strings.xml` and can be translated and reviewed in one place.
 *
 * Unknown keys and unclassified server failures fall back to a neutral message: a raw server
 * string or stack trace must never reach the screen.
 */
@Composable
fun appErrorMessage(error: AppError): String = when (error) {
    AppError.Network -> stringResource(R.string.auth_error_network)
    AppError.Unauthorized -> stringResource(R.string.auth_error_invalid_credentials)
    AppError.Forbidden -> stringResource(R.string.auth_error_forbidden)
    AppError.NotFound -> stringResource(R.string.auth_error_generic)
    AppError.Conflict -> stringResource(R.string.auth_error_generic)
    AppError.Local -> stringResource(R.string.auth_error_local)
    is AppError.Server -> stringResource(R.string.auth_error_server)
    AppError.Unknown -> stringResource(R.string.auth_error_generic)
    is AppError.Validation -> stringResource(R.string.auth_error_generic)
}

/**
 * Resolves a key produced by `CredentialsValidator`; null stays null so the field shows no error.
 * The validator's limits are passed in so the copy and the rule can never drift apart.
 */
@Composable
fun fieldErrorMessage(key: String?): String? = when (key) {
    null -> null
    AuthErrorKeys.PASSWORD_TOO_LONG ->
        stringResource(R.string.auth_error_password_too_long, CredentialsValidator.MAX_PASSWORD_BYTES)
    else -> stringResource(authErrorRes(key), CredentialsValidator.MIN_PASSWORD_LENGTH)
}

@StringRes
internal fun authErrorRes(key: String): Int = when (key) {
    AuthErrorKeys.EMAIL_REQUIRED -> R.string.auth_error_email_required
    AuthErrorKeys.EMAIL_INVALID -> R.string.auth_error_email_invalid
    AuthErrorKeys.EMAIL_IN_USE -> R.string.auth_error_email_in_use
    AuthErrorKeys.EMAIL_NOT_CONFIRMED -> R.string.auth_error_email_not_confirmed
    AuthErrorKeys.PASSWORD_REQUIRED -> R.string.auth_error_password_required
    AuthErrorKeys.PASSWORD_TOO_SHORT -> R.string.auth_error_password_too_short
    AuthErrorKeys.PASSWORD_TOO_LONG -> R.string.auth_error_password_too_long
    AuthErrorKeys.PASSWORD_MISMATCH -> R.string.auth_error_password_mismatch
    AuthErrorKeys.PASSWORD_WEAK -> R.string.auth_error_password_weak
    AuthErrorKeys.DISPLAY_NAME_TOO_LONG -> R.string.auth_error_display_name_too_long
    AuthErrorKeys.DISPLAY_NAME_INVALID -> R.string.auth_error_display_name_invalid
    else -> R.string.auth_error_generic
}
