package com.xylon.todo.core.auth.auth

import com.xylon.todo.core.common.TodoResult
import kotlinx.coroutines.flow.StateFlow

/** What happened after a successful sign-up, which depends on the project's confirmation setting. */
enum class SignUpOutcome {
    /** Supabase sent a confirmation mail; there is no session yet. */
    CONFIRMATION_REQUIRED,

    /** Email confirmation is disabled on the project; the user is signed in immediately. */
    SIGNED_IN,
}

interface AuthRepository {

    val authState: StateFlow<AuthState>

    suspend fun signIn(email: String, password: String): TodoResult<Unit>

    suspend fun signUp(
        email: String,
        password: String,
        displayName: String? = null,
    ): TodoResult<SignUpOutcome>

    /** Ends the session locally and clears the persisted session. */
    suspend fun signOut(): TodoResult<Unit>
}
