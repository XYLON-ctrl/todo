package com.xylon.todo.feature.auth.login

import com.xylon.todo.core.common.AppError

/**
 * Everything the login screen renders.
 *
 * [password] has to live here because the field is controlled, but it never leaves the process:
 * it is not written to `SavedStateHandle`, not passed as a navigation argument, and [toString] is
 * overridden so an accidental log line or crash report cannot leak it.
 */
data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val fieldErrors: Map<String, String> = emptyMap(),
    val formError: AppError? = null,
    val submitting: Boolean = false,
) {
    /** Client-side gate for the button; the repository still validates before any request. */
    val canSubmit: Boolean
        get() = !submitting && email.isNotBlank() && password.isNotEmpty()

    override fun toString(): String =
        "LoginUiState(email=$email, password=<redacted:${password.length} chars>, " +
            "passwordVisible=$passwordVisible, fieldErrors=${fieldErrors.keys}, " +
            "formError=$formError, submitting=$submitting)"
}
