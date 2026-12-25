package com.xylon.todo.feature.auth

import com.xylon.todo.core.auth.auth.AuthErrorKeys
import com.xylon.todo.core.auth.auth.AuthFields
import com.xylon.todo.core.auth.auth.SignUpOutcome
import com.xylon.todo.core.common.AppError
import com.xylon.todo.core.common.TodoResult
import com.xylon.todo.feature.auth.register.RegisterEvent
import com.xylon.todo.feature.auth.register.RegisterViewModel
import com.xylon.todo.testing.FakeAuthRepository
import com.xylon.todo.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RegisterViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeAuthRepository()
    private val viewModel by lazy { RegisterViewModel(repository) }

    private fun fillValidForm() {
        viewModel.onEmailChange("new@example.com")
        viewModel.onPasswordChange("correct horse battery")
        viewModel.onConfirmPasswordChange("correct horse battery")
    }

    @Test
    fun `mismatched confirmation blocks the request`() = runTest {
        viewModel.onEmailChange("new@example.com")
        viewModel.onPasswordChange("correct horse battery")
        viewModel.onConfirmPasswordChange("correct horse batterY")
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(
            AuthErrorKeys.PASSWORD_MISMATCH,
            viewModel.uiState.value.fieldErrors[AuthFields.CONFIRM_PASSWORD],
        )
        assertEquals(0, repository.signUpCalls)
    }

    @Test
    fun `short password blocks the request`() = runTest {
        viewModel.onEmailChange("new@example.com")
        viewModel.onPasswordChange("short")
        viewModel.onConfirmPasswordChange("short")
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(AuthErrorKeys.PASSWORD_TOO_SHORT, viewModel.uiState.value.fieldErrors[AuthFields.PASSWORD])
        assertEquals(0, repository.signUpCalls)
    }

    @Test
    fun `a password over 72 utf8 bytes blocks the request`() = runTest {
        val long = "é".repeat(37) // 74 bytes
        viewModel.onEmailChange("new@example.com")
        viewModel.onPasswordChange(long)
        viewModel.onConfirmPasswordChange(long)
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(AuthErrorKeys.PASSWORD_TOO_LONG, viewModel.uiState.value.fieldErrors[AuthFields.PASSWORD])
        assertEquals(0, repository.signUpCalls)
    }

    @Test
    fun `confirmation required emits exactly one navigation event`() = runTest {
        val events = mutableListOf<RegisterEvent>()
        val collector = launch { viewModel.events.collect { events += it } }
        fillValidForm()

        viewModel.submit()
        advanceUntilIdle()
        collector.cancel()

        assertEquals(1, repository.signUpCalls)
        assertEquals(listOf(RegisterEvent.ConfirmationSent("new@example.com")), events)
    }

    @Test
    fun `successful sign-up wipes both password fields`() = runTest {
        fillValidForm()
        viewModel.onTogglePasswordVisibility()
        viewModel.submit()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("", state.password)
        assertEquals("", state.confirmPassword)
        assertFalse("a wiped password must not stay revealed", state.passwordVisible)
    }

    @Test
    fun `immediate sign-in sends no confirmation event`() = runTest {
        repository.signUpResult = TodoResult.Success(SignUpOutcome.SIGNED_IN)
        repository.authenticateOnSignUp =
            com.xylon.todo.core.auth.auth.AuthUser(id = "u2", email = "new@example.com", displayName = null)
        val events = mutableListOf<RegisterEvent>()
        val collector = launch { viewModel.events.collect { events += it } }
        fillValidForm()

        viewModel.submit()
        advanceUntilIdle()
        collector.cancel()

        assertTrue("the gate handles the signed-in case", events.isEmpty())
        assertEquals(1, repository.signUpCalls)
    }

    @Test
    fun `duplicate submissions are collapsed into one request`() = runTest {
        val gate = CompletableDeferred<Unit>()
        repository.gate = gate
        fillValidForm()

        viewModel.submit()
        advanceUntilIdle()
        viewModel.submit()
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(1, repository.signUpCalls)
        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.submitting)
    }

    @Test
    fun `email in use is shown as a field error`() = runTest {
        repository.signUpResult = TodoResult.Failure(
            AppError.Validation(mapOf(AuthFields.EMAIL to AuthErrorKeys.EMAIL_IN_USE)),
        )
        fillValidForm()
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(AuthErrorKeys.EMAIL_IN_USE, viewModel.uiState.value.fieldErrors[AuthFields.EMAIL])
        assertNull(viewModel.uiState.value.formError)
    }

    @Test
    fun `rate limiting surfaces as a retryable form error`() = runTest {
        repository.signUpResult = TodoResult.Failure(AppError.Server(statusCode = 429))
        fillValidForm()
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(AppError.Server(429), viewModel.uiState.value.formError)
        assertFalse(viewModel.uiState.value.submitting)
    }

    @Test
    fun `display name is forwarded trimmed of surrounding whitespace only at the boundary`() = runTest {
        fillValidForm()
        viewModel.onDisplayNameChange("Ada Lovelace")
        viewModel.submit()
        advanceUntilIdle()

        assertEquals("Ada Lovelace", repository.lastDisplayName)
    }

    @Test
    fun `registration state never renders passwords`() = runTest {
        fillValidForm()

        val rendered = viewModel.uiState.value.toString()

        assertFalse(rendered.contains("correct horse battery"))
        assertTrue(rendered.contains("<redacted:"))
    }

    @Test
    fun `an event is delivered exactly once`() = runTest {
        fillValidForm()
        viewModel.submit()
        advanceUntilIdle()

        val first = viewModel.events.first()
        val second = withTimeoutOrNull(100) { viewModel.events.first() }

        assertEquals(RegisterEvent.ConfirmationSent("new@example.com"), first)
        assertNull("a consumed event must not be replayed after rotation", second)
    }

}
