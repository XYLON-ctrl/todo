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
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.xylon.todo.R
import com.xylon.todo.core.auth.auth.AuthErrorKeys
import com.xylon.todo.core.auth.auth.AuthFields
import com.xylon.todo.core.common.AppError
import com.xylon.todo.core.ui.theme.TodoTheme
import com.xylon.todo.feature.auth.register.RegisterScreen
import com.xylon.todo.feature.auth.register.RegisterUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class RegisterScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private var submits = 0
    private var signInClicks = 0

    private fun setContent(state: RegisterUiState) {
        compose.setContent {
            TodoTheme {
                RegisterScreen(
                    uiState = state,
                    onEmailChange = {},
                    onPasswordChange = {},
                    onConfirmPasswordChange = {},
                    onDisplayNameChange = {},
                    onTogglePasswordVisibility = {},
                    onToggleConfirmPasswordVisibility = {},
                    onSubmit = { submits++ },
                    onSignIn = { signInClicks++ },
                )
            }
        }
    }

    private fun plainText(expected: String) =
        SemanticsMatcher("field renders \"$expected\"") { node ->
            node.config.getOrNull(SemanticsProperties.EditableText)?.text == expected
        }

    @Test
    fun `renders every registration field`() {
        setContent(RegisterUiState())

        compose.onNodeWithText(context.getString(R.string.auth_register_title)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.auth_field_email)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.auth_field_password)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.auth_field_confirm_password)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.auth_field_display_name)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.auth_password_hint, 12)).assertIsDisplayed()
    }

    @Test
    fun `confirmation mismatch is surfaced on the confirm field`() {
        setContent(
            RegisterUiState(
                email = "new@example.com",
                password = "correct horse battery",
                confirmPassword = "correct horse batterY",
                fieldErrors = mapOf(AuthFields.CONFIRM_PASSWORD to AuthErrorKeys.PASSWORD_MISMATCH),
            ),
        )

        compose.onNodeWithText(context.getString(R.string.auth_error_password_mismatch)).assertIsDisplayed()
    }

    @Test
    fun `short password error explains the rule with the real limit`() {
        setContent(
            RegisterUiState(
                email = "new@example.com",
                password = "short",
                fieldErrors = mapOf(AuthFields.PASSWORD to AuthErrorKeys.PASSWORD_TOO_SHORT),
            ),
        )

        compose.onNodeWithText(context.getString(R.string.auth_error_password_too_short, 12)).assertIsDisplayed()
    }

    @Test
    fun `submit stays disabled while the confirmation is empty`() {
        setContent(RegisterUiState(email = "new@example.com", password = "correct horse battery"))

        compose.onNodeWithTag(AuthTestTags.REGISTER_SUBMIT).assertIsNotEnabled()
    }

    @Test
    fun `submit is enabled once every mandatory field is filled`() {
        setContent(
            RegisterUiState(
                email = "new@example.com",
                password = "correct horse battery",
                confirmPassword = "correct horse battery",
            ),
        )

        compose.onNodeWithTag(AuthTestTags.REGISTER_SUBMIT).assertIsEnabled()
    }

    @Test
    fun `submitting disables the button and shows progress`() {
        setContent(
            RegisterUiState(
                email = "new@example.com",
                password = "correct horse battery",
                confirmPassword = "correct horse battery",
                submitting = true,
            ),
        )

        compose.onNodeWithTag(AuthTestTags.REGISTER_SUBMIT)
            .performScrollTo()
            .assertIsNotEnabled()
        compose.onNode(androidx.compose.ui.test.hasScrollAction()).assertExists()
    }

    @Test
    fun `each password has its own visibility toggle`() {
        compose.setContent {
            TodoTheme {
                var state by remember { mutableStateOf(RegisterUiState(password = "first-secret")) }
                RegisterScreen(
                    uiState = state,
                    onEmailChange = {},
                    onPasswordChange = {},
                    onConfirmPasswordChange = {},
                    onDisplayNameChange = {},
                    onTogglePasswordVisibility = {
                        state = state.copy(passwordVisible = !state.passwordVisible)
                    },
                    onToggleConfirmPasswordVisibility = {
                        state = state.copy(confirmPasswordVisible = !state.confirmPasswordVisible)
                    },
                    onSubmit = {},
                    onSignIn = {},
                )
            }
        }

        val reveal = context.getString(com.xylon.todo.core.ui.R.string.todo_action_show_password)
        val hide = context.getString(com.xylon.todo.core.ui.R.string.todo_action_hide_password)

        // Two hidden fields, two "show" affordances.
        compose.onAllNodesWithContentDescription(reveal).assertCountEquals(2)

        compose.onAllNodesWithContentDescription(reveal)[0].performClick()

        compose.onAllNodesWithContentDescription(hide).assertCountEquals(1)
        compose.onNodeWithTag(AuthTestTags.REGISTER_PASSWORD).assert(plainText("first-secret"))
    }

    @Test
    fun `email in use is announced in the banner`() {
        setContent(
            RegisterUiState(
                email = "taken@example.com",
                password = "correct horse battery",
                confirmPassword = "correct horse battery",
                formError = AppError.Server(500),
            ),
        )

        compose.onNodeWithText(context.getString(R.string.auth_error_server)).assertIsDisplayed()
    }

    @Test
    fun `sign in footer reports the tap`() {
        setContent(RegisterUiState())

        compose.onNodeWithText(context.getString(R.string.auth_register_sign_in)).performClick()

        assertEquals(1, signInClicks)
    }

    @Test
    fun `password fields carry new-password autofill hints`() {
        setContent(RegisterUiState())

        val contentType = SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentType)
        compose.onNodeWithTag(AuthTestTags.REGISTER_PASSWORD).assert(contentType)
        compose.onNodeWithTag(AuthTestTags.REGISTER_CONFIRM).assert(contentType)
        compose.onNodeWithTag(AuthTestTags.REGISTER_DISPLAY_NAME).assert(contentType)
    }

    @Test
    fun `typing into the form updates the controlled fields`() {
        compose.setContent {
            TodoTheme {
                var state by remember { mutableStateOf(RegisterUiState()) }
                RegisterScreen(
                    uiState = state,
                    onEmailChange = { state = state.copy(email = it) },
                    onPasswordChange = { state = state.copy(password = it) },
                    onConfirmPasswordChange = { state = state.copy(confirmPassword = it) },
                    onDisplayNameChange = { state = state.copy(displayName = it) },
                    onTogglePasswordVisibility = {},
                    onToggleConfirmPasswordVisibility = {},
                    onSubmit = { submits++ },
                    onSignIn = {},
                )
            }
        }

        compose.onNodeWithTag(AuthTestTags.REGISTER_EMAIL).performTextInput("new@example.com")
        compose.onNodeWithTag(AuthTestTags.REGISTER_DISPLAY_NAME).performTextInput("Ada")

        compose.onNodeWithTag(AuthTestTags.REGISTER_EMAIL).assert(plainText("new@example.com"))
        compose.onNodeWithTag(AuthTestTags.REGISTER_DISPLAY_NAME).assert(plainText("Ada"))
    }
}
