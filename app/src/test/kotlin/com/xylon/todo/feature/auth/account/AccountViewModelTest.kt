package com.xylon.todo.feature.auth

import com.xylon.todo.core.auth.auth.AuthState
import com.xylon.todo.core.auth.auth.AuthUser
import com.xylon.todo.core.auth.profile.UserProfile
import com.xylon.todo.core.common.AppError
import com.xylon.todo.core.common.TodoResult
import com.xylon.todo.feature.auth.account.AccountUiState
import com.xylon.todo.feature.auth.account.AccountViewModel
import com.xylon.todo.testing.FakeAuthRepository
import com.xylon.todo.testing.FakeProfileRepository
import com.xylon.todo.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val auth = FakeAuthRepository(initialState = AuthState.Authenticated(USER))
    private val profiles = FakeProfileRepository()
    private val viewModel by lazy { AccountViewModel(auth, profiles) }

    @Test
    fun `loads the profile for the signed-in user`() = runTest(mainDispatcherRule.dispatcher) {
        profiles.result = TodoResult.Success(UserProfile(id = USER.id, displayName = "Ada Lovelace"))

        val state = observedState()

        assertEquals("Ada Lovelace", state.profileDisplayName)
        assertEquals(USER.id, profiles.lastUserId)
    }

    @Test
    fun `a missing profile row leaves no profile name`() = runTest(mainDispatcherRule.dispatcher) {
        profiles.result = TodoResult.Success(null)

        val state = observedState()

        assertNull(state.profileDisplayName)
        assertEquals(USER.email, state.user?.email)
    }

    @Test
    fun `a failed load is swallowed so the screen keeps working`() = runTest(mainDispatcherRule.dispatcher) {
        profiles.result = TodoResult.Failure(AppError.Network)

        val state = observedState()

        assertNull(state.profileDisplayName)
        assertEquals(USER.email, state.user?.email)
        assertEquals(USER.displayName, state.user?.displayName)
    }

    @Test
    fun `signed out state never queries the profile table`() = runTest(mainDispatcherRule.dispatcher) {
        auth.setState(AuthState.Unauthenticated)

        val state = observedState()

        assertNull(state.profileDisplayName)
        assertNull(state.user)
        assertEquals(0, profiles.calls)
    }

    @Test
    fun `the profile is loaded once per user, not on every session emission`() =
        runTest(mainDispatcherRule.dispatcher) {
            profiles.result = TodoResult.Success(UserProfile(id = USER.id, displayName = "Ada"))

            val collector = startCollecting()
            advanceUntilIdle()
            auth.setState(AuthState.Authenticated(USER.copy(email = "ada+renamed@example.com")))
            advanceUntilIdle()

            assertEquals(1, profiles.calls)
            assertEquals("Ada", viewModel.uiState.value.profileDisplayName)
            collector.cancel()
        }

    /** `uiState` is a `StateFlow` behind `WhileSubscribed`, so it needs a live collector. */
    private fun TestScope.startCollecting(): Job = launch { viewModel.uiState.collect {} }

    private fun TestScope.observedState(): AccountUiState {
        val collector = startCollecting()
        advanceUntilIdle()
        val state = viewModel.uiState.value
        collector.cancel()
        return state
    }

    private companion object {
        val USER = AuthUser(id = "u1", email = "ada@example.com", displayName = "Metadata Ada")
    }
}
