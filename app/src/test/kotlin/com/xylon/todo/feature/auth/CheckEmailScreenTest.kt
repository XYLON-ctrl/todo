package com.xylon.todo.feature.auth

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.xylon.todo.R
import com.xylon.todo.core.ui.theme.TodoTheme
import com.xylon.todo.feature.auth.checkemail.CheckEmailScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class CheckEmailScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var backTaps = 0

    @Test
    fun `shows the address the confirmation went to`() {
        compose.setContent {
            TodoTheme {
                CheckEmailScreen(email = "new@example.com", onBackToSignIn = { backTaps++ })
            }
        }

        compose.onNodeWithText(context.getString(R.string.auth_check_email_title)).assertIsDisplayed()
        compose.onNodeWithText(
            context.getString(R.string.auth_check_email_panel_message, "new@example.com"),
        ).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.auth_check_email_help)).assertIsDisplayed()
    }

    @Test
    fun `back to sign in reports the tap`() {
        compose.setContent {
            TodoTheme {
                CheckEmailScreen(email = "new@example.com", onBackToSignIn = { backTaps++ })
            }
        }

        compose.onNodeWithText(context.getString(R.string.auth_check_email_back)).performClick()

        assertEquals(1, backTaps)
    }

    @Test
    fun `offers no password recovery affordance yet`() {
        compose.setContent {
            TodoTheme { CheckEmailScreen(email = "new@example.com", onBackToSignIn = {}) }
        }

        compose.onNodeWithText("reset", substring = true, ignoreCase = true).assertDoesNotExist()
        compose.onNodeWithText("forgot", substring = true, ignoreCase = true).assertDoesNotExist()
    }

    @Test
    fun `never shows the password`() {
        compose.setContent {
            TodoTheme { CheckEmailScreen(email = "new@example.com", onBackToSignIn = {}) }
        }

        compose.onNodeWithText("correct horse battery").assertDoesNotExist()
    }
}
