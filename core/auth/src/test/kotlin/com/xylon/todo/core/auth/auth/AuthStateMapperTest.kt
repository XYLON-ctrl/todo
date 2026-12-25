@file:OptIn(kotlin.time.ExperimentalTime::class)

package com.xylon.todo.core.auth.auth

import com.xylon.todo.core.auth.testing.withResponse
import com.xylon.todo.core.auth.testing.testSession
import com.xylon.todo.core.auth.testing.testUserInfo
import com.xylon.todo.core.common.AppError
import io.github.jan.supabase.auth.status.RefreshFailureCause
import io.github.jan.supabase.auth.status.SessionSource
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserSession
import io.github.jan.supabase.exceptions.UnknownRestException
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class AuthStateMapperTest {

    @Test
    fun `maps initializing`() {
        assertEquals(AuthState.Initializing, AuthStateMapper.map(SessionStatus.Initializing))
    }

    @Test
    fun `maps signed out`() {
        assertEquals(
            AuthState.Unauthenticated,
            AuthStateMapper.map(SessionStatus.NotAuthenticated(isSignOut = true)),
        )
    }

    @Test
    fun `maps an authenticated session to the user`() {
        val state = AuthStateMapper.map(
            SessionStatus.Authenticated(session = testSession(), source = SessionSource.Storage),
        )

        assertEquals(
            AuthState.Authenticated(
                AuthUser(
                    id = "11111111-1111-1111-1111-111111111111",
                    email = "ada@example.com",
                    displayName = "Ada",
                ),
            ),
            state,
        )
    }

    @Test
    fun `maps a session without user details as signed out`() {
        val sessionWithoutUser: UserSession = testSession().copy(user = null)

        assertEquals(
            AuthState.Unauthenticated,
            AuthStateMapper.map(SessionStatus.Authenticated(session = sessionWithoutUser)),
        )
    }

    @Test
    fun `ignores a blank display name`() {
        val state = AuthStateMapper.map(
            SessionStatus.Authenticated(
                session = testSession().copy(user = testUserInfo(displayName = "   ")),
            ),
        )

        assertEquals(null, (state as AuthState.Authenticated).user.displayName)
    }

    @Test
    fun `maps a network refresh failure to a network error`() {
        val state = AuthStateMapper.map(
            SessionStatus.RefreshFailure(RefreshFailureCause.NetworkError(IOException("offline"))),
        )

        assertEquals(AuthState.SessionExpired(AppError.Network), state)
    }

    @Test
    fun `maps a server refresh failure through the error mapper`() {
        val failure = RefreshFailureCause.InternalServerError(
            withResponse(io.ktor.http.HttpStatusCode.InternalServerError) { response ->
                UnknownRestException("boom", response)
            },
        )

        val state = AuthStateMapper.map(SessionStatus.RefreshFailure(failure))

        assertEquals(AuthState.SessionExpired(AppError.Server(500)), state)
    }
}
