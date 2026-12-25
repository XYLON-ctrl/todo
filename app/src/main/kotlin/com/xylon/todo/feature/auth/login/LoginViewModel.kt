package com.xylon.todo.feature.auth.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xylon.todo.core.auth.auth.AuthFields
import com.xylon.todo.core.auth.auth.AuthRepository
import com.xylon.todo.core.auth.auth.CredentialsValidator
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
 * Owns the login form. It deliberately has no navigation of its own: a successful sign-in
 * publishes `AuthState.Authenticated`, and the gate swaps the whole tree, so there is no back
 * stack entry that could lead back to this screen.
 */
@HiltViewModel
class LoginViewModel @Inject constructor(
    private val repository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private val _events = Channel<LoginEvent>(Channel.BUFFERED)
    val events: Flow<LoginEvent> = _events.receiveAsFlow()

    fun onEmailChange(value: String) {
        _uiState.update {
            it.copy(
                email = value,
                fieldErrors = it.fieldErrors - AuthFields.EMAIL,
                formError = null,
            )
        }
    }

    fun onPasswordChange(value: String) {
        _uiState.update {
            it.copy(
                password = value,
                fieldErrors = it.fieldErrors - AuthFields.PASSWORD,
                formError = null,
            )
        }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun submit() {
        val current = _uiState.value
        // A double tap, or an IME action racing the button, must not send two requests.
        if (current.submitting) return

        val fieldErrors = CredentialsValidator.validateSignIn(current.email, current.password)
        if (fieldErrors.isNotEmpty()) {
            _uiState.update { it.copy(fieldErrors = fieldErrors, formError = null) }
            return
        }

        _uiState.update { it.copy(submitting = true, fieldErrors = emptyMap(), formError = null) }
        viewModelScope.launch {
            when (val result = repository.signIn(current.email, current.password)) {
                is TodoResult.Success -> {
                    // The gate reacts to AuthState; the form is already off screen by now.
                    _uiState.update { it.copy(submitting = false, password = "") }
                    _events.send(LoginEvent.SignedIn)
                }

                is TodoResult.Failure -> _uiState.update {
                    it.copy(
                        submitting = false,
                        fieldErrors = (result.error as? AppError.Validation)?.fieldErrors.orEmpty(),
                        formError = result.error.takeUnless { error -> error is AppError.Validation },
                    )
                }
            }
        }
    }
}

/** One-shot signals: consumed once, never replayed after a configuration change. */
sealed interface LoginEvent {
    data object SignedIn : LoginEvent
}
