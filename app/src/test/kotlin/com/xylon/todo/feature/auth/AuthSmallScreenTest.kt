package com.xylon.todo.feature.auth

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.xylon.todo.R
import com.xylon.todo.core.ui.theme.TodoTheme
import com.xylon.todo.feature.auth.login.LoginScreen
import com.xylon.todo.feature.auth.login.LoginUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 320dp wide: the smallest screen the app supports, where the form is taller than the viewport. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h480dp")
class AuthSmallScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var submits = 0

    @Test
    fun `login fits a small screen and keeps the submit button reachable`() {
        compose.setContent {
            TodoTheme {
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
        compose.onNodeWithTag(AuthTestTags.LOGIN_SUBMIT).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(AuthTestTags.LOGIN_SUBMIT).performClick()

        assertEquals(1, submits)
    }
}
