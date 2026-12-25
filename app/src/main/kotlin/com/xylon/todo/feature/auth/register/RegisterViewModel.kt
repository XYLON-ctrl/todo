package com.xylon.todo.feature.auth.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xylon.todo.core.auth.auth.AuthFields
import com.xylon.todo.core.auth.auth.AuthRepository
import com.xylon.todo.core.auth.auth.CredentialsValidator
import com.xylon.todo.core.auth.auth.SignUpOutcome
import com.xylon.todo.core.common.AppError
import com.xylon.todo.core.common.TodoResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Owns the registration form. A confirmed sign-up parks the user on the "check your inbox"
 * screen; a project with confirmation disabled signs the user in, which the gate picks up from
 * `AuthState` with no navigation here.
 */
@HiltViewModel
class RegisterViewModel @Inject constructor(
    private val repository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    private val _events = Channel<RegisterEvent>(Channel.BUFFERED)
    val events: Flow<RegisterEvent> = _events.receiveAsFlow()

    fun onEmailChange(value: String) {
        _uiState.update {
            it.copy(email = value, fieldErrors = it.fieldErrors - AuthFields.EMAIL, formError = null)
        }
    }

    fun onPasswordChange(value: String) {
        _uiState.update {
            it.copy(
                password = value,
                fieldErrors = it.fieldErrors - AuthFields.PASSWORD - AuthFields.CONFIRM_PASSWORD,
                formError = null,
            )
        }
    }

    fun onConfirmPasswordChange(value: String) {
        _uiState.update {
            it.copy(
                confirmPassword = value,
                fieldErrors = it.fieldErrors - AuthFields.CONFIRM_PASSWORD,
                formError = null,
            )
        }
    }

    fun onDisplayNameChange(value: String) {
        _uiState.update {
            it.copy(
                displayName = value,
                fieldErrors = it.fieldErrors - AuthFields.DISPLAY_NAME,
                formError = null,
            )
        }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun onToggleConfirmPasswordVisibility() {
        _uiState.update { it.copy(confirmPasswordVisible = !it.confirmPasswordVisible) }
    }

    fun submit() {
        val current = _uiState.value
        if (current.submitting) return

        val fieldErrors = buildMap {
            putAll(
                CredentialsValidator.validateRegistration(
                    email = current.email,
                    password = current.password,
                    displayName = current.displayName,
                ),
            )
            CredentialsValidator
                .validatePasswordConfirmation(current.password, current.confirmPassword)
                ?.let { put(AuthFields.CONFIRM_PASSWORD, it) }
        }
        if (fieldErrors.isNotEmpty()) {
            _uiState.update { it.copy(fieldErrors = fieldErrors, formError = null) }
            return
        }

        _uiState.update { it.copy(submitting = true, fieldErrors = emptyMap(), formError = null) }
        viewModelScope.launch {
            val outcome = repository.signUp(
                email = current.email,
                password = current.password,
                displayName = current.displayName,
            )
            when (outcome) {
                is TodoResult.Success -> {
                    // Wipe the secrets as soon as they are no longer needed.
                    _uiState.update {
                        it.copy(
                            submitting = false,
                            password = "",
                            confirmPassword = "",
                            passwordVisible = false,
                            confirmPasswordVisible = false,
                        )
                    }
                    if (outcome.data == SignUpOutcome.CONFIRMATION_REQUIRED) {
                        _events.send(RegisterEvent.ConfirmationSent(current.email.trim()))
                    }
                }

                is TodoResult.Failure -> _uiState.update {
                    it.copy(
                        submitting = false,
                        fieldErrors = (outcome.error as? AppError.Validation)?.fieldErrors.orEmpty(),
                        formError = outcome.error.takeUnless { error -> error is AppError.Validation },
                    )
                }
            }
        }
    }
}

/** One-shot signals, so a replayed state after rotation cannot re-trigger navigation. */
sealed interface RegisterEvent {
    data class ConfirmationSent(val email: String) : RegisterEvent
}
