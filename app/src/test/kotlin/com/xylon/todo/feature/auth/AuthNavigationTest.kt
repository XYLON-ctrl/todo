package com.xylon.todo.feature.auth

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.xylon.todo.R
import com.xylon.todo.core.auth.auth.AuthState
import com.xylon.todo.core.auth.auth.AuthUser
import com.xylon.todo.core.ui.R as UiR
import com.xylon.todo.core.ui.theme.TodoTheme
import com.xylon.todo.feature.auth.account.AccountViewModel
import com.xylon.todo.feature.auth.login.LoginScreen
import com.xylon.todo.feature.auth.login.LoginViewModel
import com.xylon.todo.feature.auth.register.RegisterViewModel
import com.xylon.todo.testing.FakeAuthRepository
import com.xylon.todo.testing.FakeProfileRepository
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Runs the real navigation graph — routes, pop behaviour and the gate — with the real screens and
 * ViewModels over a fake repository. Nothing here is a test-only copy of production routing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class AuthNavigationTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val repository = FakeAuthRepository()
    private val profileRepository = FakeProfileRepository()

    private val loginViewModel = LoginViewModel(repository)
    private val registerViewModel = RegisterViewModel(repository)
    private val accountViewModel = AccountViewModel(repository, profileRepository)

    private val viewModels = object : AuthViewModels {
        @Composable
        override fun login(): LoginViewModel = loginViewModel

        @Composable
        override fun register(): RegisterViewModel = registerViewModel

        @Composable
        override fun account(): AccountViewModel = accountViewModel
    }

    private fun start(authState: AuthState = AuthState.Unauthenticated) {
        repository.setState(authState)
        compose.setContent {
            val state by repository.authState.collectAsStateWithLifecycle()
            TodoTheme {
                AuthGate(authState = state, viewModels = viewModels)
            }
        }
    }

    private fun loginTitle() = context.getString(R.string.auth_login_title)
    private fun registerTitle() = context.getString(R.string.auth_register_title)
    private fun checkEmailTitle() = context.getString(R.string.auth_check_email_title)
    private fun accountTitle() = context.getString(R.string.auth_account_title)

    private fun fillRegistration() {
        compose.onNodeWithTag(AuthTestTags.REGISTER_EMAIL).performTextInput("new@example.com")
        compose.onNodeWithTag(AuthTestTags.REGISTER_PASSWORD).performTextInput("correct horse battery")
        compose.onNodeWithTag(AuthTestTags.REGISTER_CONFIRM).performTextInput("correct horse battery")
    }

    @Test
    fun `signed out starts on the login screen`() {
        start()

        compose.onNodeWithText(loginTitle()).assertIsDisplayed()
        compose.onNodeWithText(accountTitle()).assertDoesNotExist()
    }

    @Test
    fun `create account opens registration and back returns to login`() {
        start()

        compose.onNodeWithText(context.getString(R.string.auth_login_create_account)).performClick()
        compose.onNodeWithText(registerTitle()).assertIsDisplayed()

        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()

        compose.onNodeWithText(loginTitle()).assertIsDisplayed()
        compose.onNodeWithText(registerTitle()).assertDoesNotExist()
    }

    @Test
    fun `sign in link on registration returns to login`() {
        start()
        compose.onNodeWithText(context.getString(R.string.auth_login_create_account)).performClick()

        compose.onNodeWithText(context.getString(R.string.auth_register_sign_in)).performClick()
        compose.waitForIdle()

        compose.onNodeWithText(loginTitle()).assertIsDisplayed()
    }

    @Test
    fun `a confirmed sign-up lands on the check-email screen`() {
        start()
        compose.onNodeWithText(context.getString(R.string.auth_login_create_account)).performClick()
        fillRegistration()

        compose.onNodeWithTag(AuthTestTags.REGISTER_SUBMIT).performScrollTo().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(checkEmailTitle()).fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithText(
            context.getString(R.string.auth_check_email_panel_message, "new@example.com"),
        ).assertIsDisplayed()
        // The form is replaced, so back from here goes to login, not to a wiped form.
        compose.onNodeWithText(registerTitle()).assertDoesNotExist()
    }

    @Test
    fun `check email returns to login`() {
        start()
        compose.onNodeWithText(context.getString(R.string.auth_login_create_account)).performClick()
        fillRegistration()
        compose.onNodeWithTag(AuthTestTags.REGISTER_SUBMIT).performScrollTo().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(checkEmailTitle()).fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithText(context.getString(R.string.auth_check_email_back)).performClick()
        compose.waitForIdle()

        compose.onNodeWithText(loginTitle()).assertIsDisplayed()
    }

    @Test
    fun `a successful sign-in swaps the whole tree to the account screen`() {
        start()
        compose.onNodeWithTag(AuthTestTags.LOGIN_EMAIL).performTextInput("user@example.com")
        compose.onNodeWithTag(AuthTestTags.LOGIN_PASSWORD).performTextInput("correct horse battery")

        compose.onNodeWithTag(AuthTestTags.LOGIN_SUBMIT).performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(accountTitle()).fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithText(accountTitle()).assertIsDisplayed()
        // The auth tree is gone, so the login form is not merely hidden, it does not exist.
        compose.onNodeWithText(loginTitle()).assertDoesNotExist()
    }

    @Test
    fun `back from the signed-in screen never reveals the login form`() {
        start(AuthState.Authenticated(AuthUser("u1", "user@example.com", "Ada")))
        compose.onNodeWithText(accountTitle()).assertIsDisplayed()

        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()

        compose.onNodeWithText(loginTitle()).assertDoesNotExist()
        compose.onNodeWithText(registerTitle()).assertDoesNotExist()
    }

    @Test
    fun `signing out returns to the login screen`() {
        start(AuthState.Authenticated(AuthUser("u1", "user@example.com", "Ada")))

        compose.onNodeWithTag(AuthTestTags.ACCOUNT_SIGN_OUT).performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(loginTitle()).fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithText(loginTitle()).assertIsDisplayed()
        compose.onNodeWithText(accountTitle()).assertDoesNotExist()
    }

    @Test
    fun `the gate reacts to a session expiring while signed in`() {
        start(AuthState.Authenticated(AuthUser("u1", "user@example.com", "Ada")))
        compose.onNodeWithText(accountTitle()).assertIsDisplayed()

        repository.setState(AuthState.Unauthenticated)
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(loginTitle()).fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithText(loginTitle()).assertIsDisplayed()
    }

    @Test
    fun `an expired session lands on login with an explanation`() {
        start(AuthState.SessionExpired(com.xylon.todo.core.common.AppError.Unauthorized))

        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(context.getString(R.string.auth_session_expired))
                .fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithText(context.getString(R.string.auth_session_expired)).assertIsDisplayed()
        compose.onNodeWithText(loginTitle()).assertIsDisplayed()
    }

    @Test
    fun `the form is rebuilt from view model state, so a rotation cannot lose input`() {
        val generation = mutableIntStateOf(0)
        compose.setContent {
            TodoTheme {
                // Re-keying the subtree disposes every `remember` inside the screen, which is what
                // a configuration change does. Anything the screen kept in composition memory is
                // gone; anything the ViewModel holds must still be there.
                key(generation.intValue) {
                    val state by loginViewModel.uiState.collectAsStateWithLifecycle()
                    LoginScreen(
                        uiState = state,
                        onEmailChange = loginViewModel::onEmailChange,
                        onPasswordChange = loginViewModel::onPasswordChange,
                        onTogglePasswordVisibility = loginViewModel::onTogglePasswordVisibility,
                        onSubmit = loginViewModel::submit,
                        onCreateAccount = {},
                    )
                }
            }
        }

        compose.onNodeWithTag(AuthTestTags.LOGIN_EMAIL).performTextInput("user@example.com")
        compose.onNodeWithTag(AuthTestTags.LOGIN_PASSWORD).performTextInput("correct horse battery")

        generation.intValue++
        compose.waitForIdle()

        compose.onNodeWithTag(AuthTestTags.LOGIN_EMAIL).assert(
            SemanticsMatcher("email retained") { node ->
                node.config.getOrNull(SemanticsProperties.EditableText)?.text == "user@example.com"
            },
        )
        compose.onNodeWithTag(AuthTestTags.LOGIN_SUBMIT).assertIsDisplayed()
    }

    @Test
    fun `the loading state shows no form while the session is restored`() {
        start(AuthState.Initializing)

        compose.onNodeWithText(loginTitle()).assertDoesNotExist()
        compose.onNodeWithContentDescription(context.getString(UiR.string.todo_loading)).assertExists()
    }
}
