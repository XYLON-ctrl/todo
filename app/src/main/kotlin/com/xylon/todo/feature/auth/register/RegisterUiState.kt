package com.xylon.todo.feature.auth.register

import com.xylon.todo.core.common.AppError

/**
 * Registration form state. Same rule as [com.xylon.todo.feature.auth.login.LoginUiState]:
 * passwords live in memory only and are redacted from [toString].
 */
data class RegisterUiState(
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val displayName: String = "",
    val passwordVisible: Boolean = false,
    val confirmPasswordVisible: Boolean = false,
    val fieldErrors: Map<String, String> = emptyMap(),
    val formError: AppError? = null,
    val submitting: Boolean = false,
) {
    val canSubmit: Boolean
        get() = !submitting &&
            email.isNotBlank() &&
            password.isNotEmpty() &&
            confirmPassword.isNotEmpty()

    override fun toString(): String =
        "RegisterUiState(email=$email, password=<redacted:${password.length} chars>, " +
            "confirmPassword=<redacted:${confirmPassword.length} chars>, displayName=$displayName, " +
            "passwordVisible=$passwordVisible, confirmPasswordVisible=$confirmPasswordVisible, " +
            "fieldErrors=${fieldErrors.keys}, formError=$formError, submitting=$submitting)"
}
