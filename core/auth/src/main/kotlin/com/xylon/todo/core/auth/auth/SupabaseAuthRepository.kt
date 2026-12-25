package com.xylon.todo.core.auth.auth

import com.xylon.todo.core.auth.client.SupabaseClientProvider
import com.xylon.todo.core.auth.error.SupabaseErrorMapper
import com.xylon.todo.core.common.AppError
import com.xylon.todo.core.common.TodoResult
import com.xylon.todo.core.common.todoRunCatching
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.SignOutScope
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Supabase-backed implementation. Credentials are validated before any request, server
 * failures are mapped to [AppError], and the persisted session is cleared on sign-out even if
 * the remote call fails.
 */
class SupabaseAuthRepository(
    clientProvider: SupabaseClientProvider,
    private val sessionManager: SessionManager,
    scope: CoroutineScope,
) : AuthRepository {

    private val auth = clientProvider.requireClient().auth

    override val authState: StateFlow<AuthState> = auth.sessionStatus
        .map(AuthStateMapper::map)
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = AuthStateMapper.map(auth.sessionStatus.value),
        )

    override suspend fun signIn(email: String, password: String): TodoResult<Unit> {
        val fieldErrors = CredentialsValidator.validateSignIn(email, password)
        if (fieldErrors.isNotEmpty()) return TodoResult.Failure(AppError.Validation(fieldErrors))
        return todoRunCatching(SupabaseErrorMapper::map) {
            auth.signInWith(Email, redirectUrl = null) {
                this.email = email.trim()
                this.password = password
            }
        }
    }

    override suspend fun signUp(
        email: String,
        password: String,
        displayName: String?,
    ): TodoResult<SignUpOutcome> {
        val fieldErrors = CredentialsValidator.validateRegistration(email, password, displayName)
        if (fieldErrors.isNotEmpty()) return TodoResult.Failure(AppError.Validation(fieldErrors))
        val trimmedName = displayName?.trim()?.takeIf { it.isNotEmpty() }
        return todoRunCatching(SupabaseErrorMapper::map) {
            auth.signUpWith(Email, redirectUrl = null) {
                this.email = email.trim()
                this.password = password
                data = trimmedName?.let { name -> buildJsonObject { put(DISPLAY_NAME_KEY, name) } }
            }
            if (auth.currentSessionOrNull() != null) {
                SignUpOutcome.SIGNED_IN
            } else {
                SignUpOutcome.CONFIRMATION_REQUIRED
            }
        }
    }

    override suspend fun signOut(): TodoResult<Unit> = todoRunCatching(SupabaseErrorMapper::map) {
        try {
            auth.signOut(SignOutScope.LOCAL)
        } finally {
            sessionManager.deleteSession()
        }
    }

    private companion object {
        const val DISPLAY_NAME_KEY = "display_name"
    }
}
