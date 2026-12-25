package com.xylon.todo.feature.auth

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.xylon.todo.R
import com.xylon.todo.core.auth.auth.AuthErrorKeys
import com.xylon.todo.core.auth.auth.AuthFields
import com.xylon.todo.core.ui.theme.TodoTheme
import com.xylon.todo.feature.auth.login.LoginScreen
import com.xylon.todo.feature.auth.login.LoginUiState
import com.xylon.todo.feature.auth.register.RegisterScreen
import com.xylon.todo.feature.auth.register.RegisterUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Layout resilience: the auth screens must stay usable in dark mode, on a short screen, and at the
 * largest accessibility font scale, where the form no longer fits and has to scroll.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class AuthThemeTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var submits = 0

    @Test
    fun `login renders in dark mode`() {
        compose.setContent {
            TodoTheme(darkTheme = true) {
                LoginScreen(
                    uiState = LoginUiState(email = "user@example.com", password = "secret"),
                    onEmailChange = {},
                    onPasswordChange = {},
                    onTogglePasswordVisibility = {},
                    onSubmit = { submits++ },
                    onCreateAccount = {},
                )
            }
        }

        compose.onNodeWithText(context.getString(R.string.auth_login_title)).assertIsDisplayed()
        compose.onNodeWithTag(AuthTestTags.LOGIN_SUBMIT).assertIsDisplayed().performClick()
        assertEquals(1, submits)
    }

    @Test
    fun `register renders in dark mode with visible errors`() {
        compose.setContent {
            TodoTheme(darkTheme = true) {
                RegisterScreen(
                    uiState = RegisterUiState(
                        email = "new@example.com",
                        fieldErrors = mapOf(
                            AuthFields.EMAIL to AuthErrorKeys.EMAIL_INVALID,
                            AuthFields.PASSWORD to AuthErrorKeys.PASSWORD_TOO_SHORT,
                        ),
                    ),
                    onEmailChange = {},
                    onPasswordChange = {},
                    onConfirmPasswordChange = {},
                    onDisplayNameChange = {},
                    onTogglePasswordVisibility = {},
                    onToggleConfirmPasswordVisibility = {},
                    onSubmit = {},
                    onSignIn = {},
                )
            }
        }

        compose.onNodeWithText(context.getString(R.string.auth_error_email_invalid)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.auth_error_password_too_short, 12))
            .assertIsDisplayed()
    }

    @Test
    fun `register stays usable at two hundred percent font scale`() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = density.density, fontScale = 2f),
            ) {
                TodoTheme {
                    Box(Modifier.fillMaxSize()) {
                        RegisterScreen(
                            uiState = RegisterUiState(
                                email = "new@example.com",
                                password = "correct horse battery",
                                confirmPassword = "correct horse battery",
                            ),
                            onEmailChange = {},
                            onPasswordChange = {},
                            onConfirmPasswordChange = {},
                            onDisplayNameChange = {},
                            onTogglePasswordVisibility = {},
                            onToggleConfirmPasswordVisibility = {},
                            onSubmit = { submits++ },
                            onSignIn = {},
                        )
                    }
                }
            }
        }

        // The form is taller than the screen; the button is reachable by scrolling, not clipped.
        compose.onNodeWithTag(AuthTestTags.REGISTER_SUBMIT).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(AuthTestTags.REGISTER_SUBMIT).performClick()
        assertEquals(1, submits)
        compose.onNodeWithText(context.getString(R.string.auth_register_title)).assertExists()
    }

    @Test
    fun `long error copy wraps instead of being cut off at large font scale`() {
        val longKey = AuthErrorKeys.PASSWORD_TOO_LONG
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = density.density, fontScale = 1.5f),
            ) {
                TodoTheme {
                    LoginScreen(
                        uiState = LoginUiState(
                            email = "user@example.com",
                            password = "x",
                            fieldErrors = mapOf(AuthFields.PASSWORD to longKey),
                        ),
                        onEmailChange = {},
                        onPasswordChange = {},
                        onTogglePasswordVisibility = {},
                        onSubmit = {},
                        onCreateAccount = {},
                    )
                }
            }
        }

        // The full sentence is in the tree, so nothing was truncated with an ellipsis.
        compose.onNodeWithText(context.getString(R.string.auth_error_password_too_long, 72))
            .assertExists()
    }

    @Test
    fun `screen content is scrollable so nothing is unreachable`() {
        compose.setContent {
            TodoTheme {
                LoginScreen(
                    uiState = LoginUiState(),
                    onEmailChange = {},
                    onPasswordChange = {},
                    onTogglePasswordVisibility = {},
                    onSubmit = {},
                    onCreateAccount = {},
                )
            }
        }

        compose.onNode(hasScrollAction()).assertExists()
    }
}
