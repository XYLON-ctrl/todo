package com.xylon.todo.core.auth.auth

import com.xylon.todo.core.common.AppError

/** Single source of truth for navigation: the UI renders exactly one of these. */
sealed interface AuthState {

    /** The SDK is still restoring a session; show splash, never the login form. */
    data object Initializing : AuthState

    data object Unauthenticated : AuthState

    data class Authenticated(val user: AuthUser) : AuthState

    /** A stored session existed but could not be refreshed or verified; fail closed. */
    data class SessionExpired(val error: AppError) : AuthState
}
