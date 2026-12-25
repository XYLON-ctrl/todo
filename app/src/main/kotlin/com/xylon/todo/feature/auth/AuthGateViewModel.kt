package com.xylon.todo.feature.auth

import androidx.lifecycle.ViewModel
import com.xylon.todo.core.auth.auth.AuthRepository
import com.xylon.todo.core.auth.auth.AuthState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/**
 * Exposes the central authentication state to the gate. It adds no state of its own: a second
 * source of truth is exactly how "authenticated but showing the login screen" bugs happen.
 */
@HiltViewModel
class AuthGateViewModel @Inject constructor(
    repository: AuthRepository,
) : ViewModel() {

    val authState: StateFlow<AuthState> = repository.authState
}
