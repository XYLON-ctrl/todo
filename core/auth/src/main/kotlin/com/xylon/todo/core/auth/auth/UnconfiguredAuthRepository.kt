package com.xylon.todo.core.auth.auth

import com.xylon.todo.core.common.AppError
import com.xylon.todo.core.common.TodoResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Used when the build has no Supabase credentials. It fails closed: the app renders signed-out
 * and every attempt reports an error, so a misconfigured build can never fake a login.
 * Feature previews and UI tests use fakes in their own test sources instead.
 */
class UnconfiguredAuthRepository : AuthRepository {

    override val authState: StateFlow<AuthState> = MutableStateFlow<AuthState>(AuthState.Unauthenticated).asStateFlow()

    override suspend fun signIn(email: String, password: String): TodoResult<Unit> = failure()

    override suspend fun signUp(
        email: String,
        password: String,
        displayName: String?,
    ): TodoResult<SignUpOutcome> = failure()

    override suspend fun signOut(): TodoResult<Unit> = TodoResult.Success(Unit)

    private fun <T> failure(): TodoResult<T> = TodoResult.Failure(AppError.Unknown)
}
