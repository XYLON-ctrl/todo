package com.xylon.todo.core.auth.auth

import com.xylon.todo.core.auth.error.SupabaseErrorMapper
import com.xylon.todo.core.common.AppError
import io.github.jan.supabase.auth.status.RefreshFailureCause
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Translates the SDK's [SessionStatus] into [AuthState]. Pure and side-effect free so every
 * branch is unit-testable without a network or a device.
 */
internal object AuthStateMapper {

    // SessionStatus.RefreshFailure still carries the cause in 3.6.0; the newer AuthEvent stream
    // that replaces it arrives in a later SDK version.
    @Suppress("DEPRECATION")
    fun map(status: SessionStatus): AuthState = when (status) {
        SessionStatus.Initializing -> AuthState.Initializing
        is SessionStatus.NotAuthenticated -> AuthState.Unauthenticated
        is SessionStatus.Authenticated -> status.session.user
            ?.let { AuthState.Authenticated(it.toAuthUser()) }
            ?: AuthState.Unauthenticated
        is SessionStatus.RefreshFailure -> AuthState.SessionExpired(status.cause.toAppError())
    }

    private fun RefreshFailureCause.toAppError(): AppError = when (this) {
        is RefreshFailureCause.NetworkError -> AppError.Network
        is RefreshFailureCause.InternalServerError -> SupabaseErrorMapper.map(exception)
    }

    private fun UserInfo.toAuthUser(): AuthUser = AuthUser(
        id = id,
        email = email,
        displayName = (userMetadata?.get(DISPLAY_NAME_KEY) as? JsonPrimitive)?.contentOrNull
            ?.takeIf { it.isNotBlank() },
    )

    private const val DISPLAY_NAME_KEY = "display_name"
}
