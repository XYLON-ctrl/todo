package com.xylon.todo.core.auth.auth

/**
 * Message identifiers carried in [com.xylon.todo.core.common.AppError.Validation]. They are
 * resolved to localized strings by the UI layer; no user-facing prose lives here.
 */
object AuthErrorKeys {
    const val EMAIL_REQUIRED = "auth_error_email_required"
    const val EMAIL_INVALID = "auth_error_email_invalid"
    const val EMAIL_IN_USE = "auth_error_email_in_use"
    const val EMAIL_NOT_CONFIRMED = "auth_error_email_not_confirmed"
    const val PASSWORD_REQUIRED = "auth_error_password_required"
    const val PASSWORD_TOO_SHORT = "auth_error_password_too_short"
    const val PASSWORD_TOO_LONG = "auth_error_password_too_long"
    const val PASSWORD_MISMATCH = "auth_error_password_mismatch"
    const val PASSWORD_WEAK = "auth_error_password_weak"
    const val DISPLAY_NAME_TOO_LONG = "auth_error_display_name_too_long"
    const val DISPLAY_NAME_INVALID = "auth_error_display_name_invalid"
}
