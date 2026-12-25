package com.xylon.todo.testing

import com.xylon.todo.core.auth.auth.AuthRepository
import com.xylon.todo.core.auth.auth.AuthState
import com.xylon.todo.core.auth.auth.AuthUser
import com.xylon.todo.core.auth.auth.SignUpOutcome
import com.xylon.todo.core.common.AppError
import com.xylon.todo.core.common.TodoResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Test double for [AuthRepository]. It lives in test sources, never in `main`, so no build can
 * ship a fake sign-in: production always binds the Supabase or the fail-closed unconfigured
 * repository.
 */
class FakeAuthRepository(
    initialState: AuthState = AuthState.Unauthenticated,
) : AuthRepository {

    private val state = MutableStateFlow(initialState)
    override val authState: StateFlow<AuthState> = state.asStateFlow()

    /** When set, `signIn`/`signUp` suspend until the test completes it, to observe a pending UI. */
    var gate: CompletableDeferred<Unit>? = null

    var signInResult: TodoResult<Unit> = TodoResult.Success(Unit)
    var signUpResult: TodoResult<SignUpOutcome> = TodoResult.Success(SignUpOutcome.CONFIRMATION_REQUIRED)
    var signOutResult: TodoResult<Unit> = TodoResult.Success(Unit)

    var signInCalls: Int = 0
        private set
    var signUpCalls: Int = 0
        private set
    var signOutCalls: Int = 0
        private set

    var lastEmail: String? = null
        private set
    var lastPassword: String? = null
        private set
    var lastDisplayName: String? = null
        private set

    var authenticateOnSignIn: AuthUser? = AuthUser(id = "u1", email = "user@example.com", displayName = "Ada")
    var authenticateOnSignUp: AuthUser? = null

    override suspend fun signIn(email: String, password: String): TodoResult<Unit> {
        signInCalls++
        lastEmail = email
        lastPassword = password
        gate?.await()
        val result = signInResult
        if (result is TodoResult.Success) {
            authenticateOnSignIn?.let { state.value = AuthState.Authenticated(it) }
        }
        return result
    }

    override suspend fun signUp(
        email: String,
        password: String,
        displayName: String?,
    ): TodoResult<SignUpOutcome> {
        signUpCalls++
        lastEmail = email
        lastPassword = password
        lastDisplayName = displayName
        gate?.await()
        val result = signUpResult
        if (result is TodoResult.Success && result.data == SignUpOutcome.SIGNED_IN) {
            authenticateOnSignUp?.let { state.value = AuthState.Authenticated(it) }
        }
        return result
    }

    override suspend fun signOut(): TodoResult<Unit> {
        signOutCalls++
        gate?.await()
        state.value = AuthState.Unauthenticated
        return signOutResult
    }

    fun setState(newState: AuthState) {
        state.value = newState
    }

    fun failSignIn(error: AppError) {
        signInResult = TodoResult.Failure(error)
    }
}
