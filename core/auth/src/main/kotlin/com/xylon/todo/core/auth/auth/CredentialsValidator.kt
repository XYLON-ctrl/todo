package com.xylon.todo.core.auth.auth

/**
 * Client-side credential rules. They mirror the Supabase project settings so the user gets
 * feedback before a round trip, but the server remains the authority.
 *
 * The password ceiling is bcrypt's **72-byte** limit, measured in UTF-8, not 72 characters:
 * a three-byte character consumes three of those bytes.
 */
object CredentialsValidator {

    const val MIN_PASSWORD_LENGTH = 12
    const val MAX_PASSWORD_BYTES = 72
    const val MAX_EMAIL_LENGTH = 254
    const val MAX_DISPLAY_NAME_LENGTH = 60
    const val MAX_EMAIL_LOCAL_PART_LENGTH = 64

    private val EMAIL_PATTERN = Regex(
        "^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@" +
            "[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?" +
            "(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+$",
    )
    private val CONTROL_CHARACTER = Regex("[\\u0000-\\u001F\\u007F]")

    fun validateEmail(email: String): String? {
        val trimmed = email.trim()
        return when {
            trimmed.isEmpty() -> AuthErrorKeys.EMAIL_REQUIRED
            trimmed.length > MAX_EMAIL_LENGTH -> AuthErrorKeys.EMAIL_INVALID
            trimmed.substringBefore('@').length > MAX_EMAIL_LOCAL_PART_LENGTH -> AuthErrorKeys.EMAIL_INVALID
            !EMAIL_PATTERN.matches(trimmed) -> AuthErrorKeys.EMAIL_INVALID
            else -> null
        }
    }

    fun validatePassword(password: String): String? = when {
        password.isBlank() -> AuthErrorKeys.PASSWORD_REQUIRED
        password.length < MIN_PASSWORD_LENGTH -> AuthErrorKeys.PASSWORD_TOO_SHORT
        password.toByteArray(Charsets.UTF_8).size > MAX_PASSWORD_BYTES -> AuthErrorKeys.PASSWORD_TOO_LONG
        else -> null
    }

    fun validatePasswordConfirmation(password: String, confirmation: String): String? =
        if (password == confirmation) null else AuthErrorKeys.PASSWORD_MISMATCH

    fun validateDisplayName(displayName: String?): String? {
        val trimmed = displayName?.trim().orEmpty()
        return when {
            trimmed.isEmpty() -> null
            trimmed.length > MAX_DISPLAY_NAME_LENGTH -> AuthErrorKeys.DISPLAY_NAME_TOO_LONG
            CONTROL_CHARACTER.containsMatchIn(trimmed) -> AuthErrorKeys.DISPLAY_NAME_INVALID
            else -> null
        }
    }

    fun validateSignIn(email: String, password: String): Map<String, String> = buildMap {
        validateEmail(email)?.let { put(AuthFields.EMAIL, it) }
        if (password.isEmpty()) put(AuthFields.PASSWORD, AuthErrorKeys.PASSWORD_REQUIRED)
    }

    fun validateRegistration(email: String, password: String, displayName: String?): Map<String, String> =
        buildMap {
            validateEmail(email)?.let { put(AuthFields.EMAIL, it) }
            validatePassword(password)?.let { put(AuthFields.PASSWORD, it) }
            validateDisplayName(displayName)?.let { put(AuthFields.DISPLAY_NAME, it) }
        }

    /** Number of UTF-8 bytes bcrypt will hash for [password]. */
    fun utf8Length(password: String): Int = password.toByteArray(Charsets.UTF_8).size
}
