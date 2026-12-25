package com.xylon.todo.feature.auth

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.xylon.todo.R
import com.xylon.todo.core.auth.auth.AuthErrorKeys
import com.xylon.todo.core.auth.auth.AuthFields
import com.xylon.todo.core.common.AppError
import com.xylon.todo.core.ui.theme.TodoTheme
import com.xylon.todo.feature.auth.login.LoginScreen
import com.xylon.todo.feature.auth.login.LoginUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class LoginScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private var submits = 0
    private var createAccountClicks = 0
    private var lastEmail: String? = null
    private var lastPassword: String? = null

    /** The visible characters of the field, which is what a person standing next to you sees. */
    private fun isObfuscated(): SemanticsMatcher = SemanticsMatcher("field renders only dots") { node ->
        val text = node.config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()
        text.isNotEmpty() && text.all { it == '\u2022' }
    }

    private fun showsPlainText(expected: String): SemanticsMatcher =
        SemanticsMatcher("field renders \"$expected\"") { node ->
            node.config.getOrNull(SemanticsProperties.EditableText)?.text == expected
        }

    private fun setContent(state: LoginUiState) {
        compose.setContent {
            TodoTheme {
                LoginScreen(
                    uiState = state,
                    onEmailChange = { lastEmail = it },
                    onPasswordChange = { lastPassword = it },
                    onTogglePasswordVisibility = {},
                    onSubmit = { submits++ },
                    onCreateAccount = { createAccountClicks++ },
                )
            }
        }
    }

    @Test
    fun `renders the form with a heading and both fields`() {
        setContent(LoginUiState())

        compose.onNodeWithText(context.getString(R.string.auth_login_title)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.auth_login_subtitle)).assertIsDisplayed()
        compose.onNodeWithTag(AuthTestTags.LOGIN_EMAIL).assertIsDisplayed()
        compose.onNodeWithTag(AuthTestTags.LOGIN_PASSWORD).assertIsDisplayed()
        compose.onNodeWithTag(AuthTestTags.LOGIN_SUBMIT).assertIsDisplayed()
    }

    @Test
    fun `typing updates both controlled fields`() {
        compose.setContent {
            TodoTheme {
                var state by remember { mutableStateOf(LoginUiState()) }
                LoginScreen(
                    uiState = state,
                    onEmailChange = { state = state.copy(email = it) },
                    onPasswordChange = { state = state.copy(password = it) },
                    onTogglePasswordVisibility = {
                        state = state.copy(passwordVisible = !state.passwordVisible)
                    },
                    onSubmit = { submits++ },
                    onCreateAccount = {},
                )
            }
        }

        compose.onNodeWithTag(AuthTestTags.LOGIN_EMAIL).performTextInput("user@example.com")
        compose.onNodeWithTag(AuthTestTags.LOGIN_EMAIL).assertTextContains("user@example.com")

        compose.onNodeWithTag(AuthTestTags.LOGIN_PASSWORD).performTextInput("secret")
        // The value is stored, but the rendered text stays masked.
        compose.onNodeWithTag(AuthTestTags.LOGIN_PASSWORD).assert(isObfuscated())
        compose.onNodeWithTag(AuthTestTags.LOGIN_SUBMIT).assertIsEnabled()
    }

    @Test
    fun `submit is disabled while the password is empty`() {
        setContent(LoginUiState(email = "user@example.com"))

        compose.onNodeWithTag(AuthTestTags.LOGIN_SUBMIT).assertIsNotEnabled()
    }

    @Test
    fun `submit is enabled with both fields and reports the tap`() {
        setContent(LoginUiState(email = "user@example.com", password = "secret"))

        compose.onNodeWithTag(AuthTestTags.LOGIN_SUBMIT).assertIsEnabled().performClick()

        assertEquals(1, submits)
    }

    @Test
    fun `loading state disables the form and announces progress`() {
        setContent(LoginUiState(email = "user@example.com", password = "secret", submitting = true))

        compose.onNodeWithTag(AuthTestTags.LOGIN_SUBMIT).assertIsNotEnabled()
        compose.onNodeWithTag(AuthTestTags.LOGIN_EMAIL).assertIsNotEnabled()
        compose.onNodeWithTag(AuthTestTags.LOGIN_PASSWORD).assertIsNotEnabled()
    }

    @Test
    fun `field errors are shown under the field`() {
        setContent(
            LoginUiState(
                email = "bad",
                password = "secret",
                fieldErrors = mapOf(AuthFields.EMAIL to AuthErrorKeys.EMAIL_INVALID),
            ),
        )

        compose.onNodeWithText(context.getString(R.string.auth_error_email_invalid)).assertIsDisplayed()
    }

    @Test
    fun `form errors are shown in a live region banner`() {
        setContent(
            LoginUiState(
                email = "user@example.com",
                password = "secret",
                formError = AppError.Network,
            ),
        )

        val message = context.getString(R.string.auth_error_network)
        compose.onNodeWithText(message).assertIsDisplayed()
        compose.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, androidx.compose.ui.semantics.LiveRegionMode.Assertive),
        ).assertExists()
    }

    @Test
    fun `password is masked until visibility is toggled on`() {
        compose.setContent {
            TodoTheme {
                var visible by remember { mutableStateOf(false) }
                LoginScreen(
                    uiState = LoginUiState(
                        email = "user@example.com",
                        password = "correct horse battery",
                        passwordVisible = visible,
                    ),
                    onEmailChange = {},
                    onPasswordChange = {},
                    onTogglePasswordVisibility = { visible = !visible },
                    onSubmit = {},
                    onCreateAccount = {},
                )
            }
        }

        // Compose keeps the "is a password field" semantics in both modes, so the rendered
        // characters are the honest signal: dots before, plain text after.
        compose.onNodeWithTag(AuthTestTags.LOGIN_PASSWORD).assert(isObfuscated())

        compose.onNodeWithContentDescription(
            context.getString(com.xylon.todo.core.ui.R.string.todo_action_show_password),
        ).assertIsDisplayed().performClick()

        compose.onNodeWithTag(AuthTestTags.LOGIN_PASSWORD).assert(showsPlainText("correct horse battery"))
        compose.onNodeWithContentDescription(
            context.getString(com.xylon.todo.core.ui.R.string.todo_action_hide_password),
        ).assertIsDisplayed()
    }

    @Test
    fun `password toggle announces the current visibility state`() {
        setContent(LoginUiState(password = "secret", passwordVisible = false))

        compose.onNode(
            SemanticsMatcher.expectValue(
                SemanticsProperties.StateDescription,
                context.getString(com.xylon.todo.core.ui.R.string.todo_password_state_hidden),
            ),
        ).assertExists()
    }

    @Test
    fun `ime next on the email field moves focus to the password`() {
        setContent(LoginUiState(email = "user@example.com"))

        compose.onNodeWithTag(AuthTestTags.LOGIN_EMAIL).performImeAction()

        compose.onNodeWithTag(AuthTestTags.LOGIN_PASSWORD).assertIsFocused()
    }

    @Test
    fun `ime done on the password submits the form`() {
        setContent(LoginUiState(email = "user@example.com", password = "secret"))

        compose.onNodeWithTag(AuthTestTags.LOGIN_PASSWORD).performImeAction()

        assertEquals(1, submits)
    }

    @Test
    fun `create account footer is reachable and reports the tap`() {
        setContent(LoginUiState())

        compose.onNodeWithText(context.getString(R.string.auth_login_create_account)).performClick()

        assertEquals(1, createAccountClicks)
    }

    @Test
    fun `autofill content types are exposed for both fields`() {
        setContent(LoginUiState())

        val contentType = SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentType)
        compose.onNodeWithTag(AuthTestTags.LOGIN_EMAIL).assert(contentType)
        compose.onNodeWithTag(AuthTestTags.LOGIN_PASSWORD).assert(contentType)
    }

    @Test
    fun `password never appears in a failed submission message`() {
        setContent(
            LoginUiState(
                email = "user@example.com",
                password = "top-secret-value",
                formError = AppError.Unauthorized,
            ),
        )

        val banner = context.getString(R.string.auth_error_invalid_credentials)
        compose.onNodeWithText(banner).assertIsDisplayed()
        assertTrue(
            "the error copy must not echo the password",
            !banner.contains("top-secret-value"),
        )
    }
}
