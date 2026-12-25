package com.xylon.todo.feature.auth

import com.xylon.todo.core.auth.auth.AuthFields
import com.xylon.todo.core.auth.auth.AuthErrorKeys
import com.xylon.todo.core.common.AppError
import com.xylon.todo.core.common.TodoResult
import com.xylon.todo.feature.auth.login.LoginViewModel
import com.xylon.todo.testing.FakeAuthRepository
import com.xylon.todo.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeAuthRepository()
    private val viewModel by lazy { LoginViewModel(repository) }

    @Test
    fun `blank email is rejected before any request`() = runTest {
        viewModel.onPasswordChange("correct horse battery")
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(AuthErrorKeys.EMAIL_REQUIRED, viewModel.uiState.value.fieldErrors[AuthFields.EMAIL])
        assertEquals(0, repository.signInCalls)
    }

    @Test
    fun `malformed email is rejected before any request`() = runTest {
        viewModel.onEmailChange("not-an-email")
        viewModel.onPasswordChange("correct horse battery")
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(AuthErrorKeys.EMAIL_INVALID, viewModel.uiState.value.fieldErrors[AuthFields.EMAIL])
        assertEquals(0, repository.signInCalls)
    }

    @Test
    fun `empty password is rejected and the field is marked`() = runTest {
        viewModel.onEmailChange("user@example.com")
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(AuthErrorKeys.PASSWORD_REQUIRED, viewModel.uiState.value.fieldErrors[AuthFields.PASSWORD])
        assertEquals(0, repository.signInCalls)
    }

    @Test
    fun `valid credentials sign in and clear the password`() = runTest {
        viewModel.onEmailChange("user@example.com")
        viewModel.onPasswordChange("correct horse battery")
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(1, repository.signInCalls)
        assertEquals("user@example.com", repository.lastEmail)
        val state = viewModel.uiState.value
        assertFalse(state.submitting)
        assertEquals("", state.password)
        assertTrue(state.fieldErrors.isEmpty())
        assertNull(state.formError)
    }

    @Test
    fun `repository validation errors land on their fields`() = runTest {
        repository.signInResult = TodoResult.Failure(
            AppError.Validation(mapOf(AuthFields.EMAIL to AuthErrorKeys.EMAIL_IN_USE)),
        )
        viewModel.onEmailChange("user@example.com")
        viewModel.onPasswordChange("correct horse battery")
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(AuthErrorKeys.EMAIL_IN_USE, viewModel.uiState.value.fieldErrors[AuthFields.EMAIL])
        assertNull("field errors are not repeated in the banner", viewModel.uiState.value.formError)
    }

    @Test
    fun `a server failure becomes a form error and re-enables the form`() = runTest {
        repository.failSignIn(AppError.Network)
        viewModel.onEmailChange("user@example.com")
        viewModel.onPasswordChange("correct horse battery")
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(AppError.Network, viewModel.uiState.value.formError)
        assertFalse(viewModel.uiState.value.submitting)
    }

    @Test
    fun `editing a field clears its error and the banner`() = runTest {
        repository.failSignIn(AppError.Network)
        viewModel.onEmailChange("user@example.com")
        viewModel.onPasswordChange("correct horse battery")
        viewModel.submit()
        advanceUntilIdle()

        viewModel.onPasswordChange("correct horse battery!")

        assertNull(viewModel.uiState.value.formError)
    }

    @Test
    fun `a second submit while the first is in flight is ignored`() = runTest {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        repository.gate = gate
        viewModel.onEmailChange("user@example.com")
        viewModel.onPasswordChange("correct horse battery")

        viewModel.submit()
        advanceUntilIdle()
        assertTrue("the form must report progress", viewModel.uiState.value.submitting)

        viewModel.submit()
        viewModel.submit()
        advanceUntilIdle()
        assertEquals("duplicate taps must not reach the repository", 1, repository.signInCalls)

        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.submitting)
    }

    @Test
    fun `password visibility toggles without touching the password`() = runTest {
        viewModel.onPasswordChange("correct horse battery")

        viewModel.onTogglePasswordVisibility()

        assertTrue(viewModel.uiState.value.passwordVisible)
        assertEquals("correct horse battery", viewModel.uiState.value.password)
    }

    @Test
    fun `state toString never contains the password`() = runTest {
        viewModel.onEmailChange("user@example.com")
        viewModel.onPasswordChange("super-secret-password")

        val rendered = viewModel.uiState.value.toString()

        assertFalse("password leaked into toString: $rendered", rendered.contains("super-secret-password"))
        assertTrue(rendered.contains("<redacted:"))
    }

    @Test
    fun `submit is disabled until both fields have content`() = runTest {
        assertFalse(viewModel.uiState.value.canSubmit)

        viewModel.onEmailChange("user@example.com")
        assertFalse("a password is still missing", viewModel.uiState.value.canSubmit)

        viewModel.onPasswordChange("correct horse battery")
        assertTrue(viewModel.uiState.value.canSubmit)
    }
}
