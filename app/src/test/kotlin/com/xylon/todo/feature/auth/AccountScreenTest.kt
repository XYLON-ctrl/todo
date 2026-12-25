package com.xylon.todo.feature.auth

import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.xylon.todo.R
import com.xylon.todo.core.auth.auth.AuthUser
import com.xylon.todo.core.ui.theme.TodoTheme
import com.xylon.todo.feature.auth.account.AccountScreen
import com.xylon.todo.feature.auth.account.AccountUiState
import com.xylon.todo.feature.auth.account.initials
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class AccountScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var signOuts = 0

    private fun setContent(state: AccountUiState, onOpenCatalog: (() -> Unit)? = null) {
        compose.setContent {
            TodoTheme {
                AccountScreen(uiState = state, onSignOut = { signOuts++ }, onOpenCatalog = onOpenCatalog)
            }
        }
    }

    @Test
    fun `prefers the stored profile name over the session metadata`() {
        setContent(
            AccountUiState(
                user = AuthUser("u1", "ada@example.com", "Metadata Name"),
                profileDisplayName = "Profile Name",
            ),
        )

        compose.onNodeWithText("Profile Name").assertIsDisplayed()
        compose.onNodeWithText("ada@example.com").assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText("Metadata Name").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `falls back to metadata when the profile has no name`() {
        setContent(
            AccountUiState(
                user = AuthUser("u1", "ada@example.com", "Metadata Name"),
                profileDisplayName = null,
            ),
        )

        compose.onNodeWithText("Metadata Name").assertIsDisplayed()
    }

    @Test
    fun `falls back to the email when there is no name at all`() {
        setContent(
            AccountUiState(user = AuthUser("u1", "ada@example.com", null), profileDisplayName = null),
        )

        compose.onNodeWithText("ada@example.com").assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText("ada@example.com").fetchSemanticsNodes().size == 1)
    }

    @Test
    fun `the avatar initial comes from the profile name`() {
        compose.setContent {
            TodoTheme {
                Text(AccountUiState(
                    user = AuthUser("u1", "ada@example.com", null),
                    profileDisplayName = "zoe",
                ).initials())
            }
        }

        compose.onNodeWithText("Z").assertIsDisplayed()
    }

    @Test
    fun `shows the display name and email of the signed-in user`() {
        setContent(
            AccountUiState(user = AuthUser("u1", "ada@example.com", "Ada Lovelace")),
        )

        compose.onNodeWithText("Ada Lovelace").assertIsDisplayed()
        compose.onNodeWithText("ada@example.com").assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.auth_account_signed_in_as)).assertIsDisplayed()
    }

    @Test
    fun `falls back to the email when no display name exists`() {
        setContent(AccountUiState(user = AuthUser("u1", "ada@example.com", null)))

        compose.onNodeWithText("ada@example.com").assertIsDisplayed()
        compose.onNodeWithText("A").assertIsDisplayed() // avatar initial
    }

    @Test
    fun `never renders tokens or secrets`() {
        setContent(AccountUiState(user = AuthUser("u1", "ada@example.com", "Ada")))

        for (secret in listOf("access_token", "refresh_token", "eyJ")) {
            compose.onNodeWithText(secret, substring = true).assertDoesNotExist()
        }
    }

    @Test
    fun `sign out reports the tap`() {
        setContent(AccountUiState(user = AuthUser("u1", "ada@example.com", null)))

        compose.onNodeWithTag(AuthTestTags.ACCOUNT_SIGN_OUT).performClick()

        assertEquals(1, signOuts)
    }

    @Test
    fun `sign out is disabled while it is in flight`() {
        setContent(AccountUiState(user = AuthUser("u1", "ada@example.com", null), signingOut = true))

        compose.onNodeWithTag(AuthTestTags.ACCOUNT_SIGN_OUT).assertIsNotEnabled()
    }

    @Test
    fun `sign out is enabled when idle`() {
        setContent(AccountUiState(user = AuthUser("u1", "ada@example.com", null)))

        compose.onNodeWithTag(AuthTestTags.ACCOUNT_SIGN_OUT).assertIsEnabled()
    }

    @Test
    fun `debug builds expose the catalog entry and release builds do not`() {
        setContent(AccountUiState(user = AuthUser("u1", "ada@example.com", null))) {
            // handler provided: this is the debug shape
        }

        // The app under test is a debug variant, so the entry exists and is long-pressable.
        assertTrue(com.xylon.todo.BuildConfig.DEBUG)
        compose.onNodeWithTag(AuthTestTags.CATALOG_ENTRY).assertExists()
    }

    @Test
    fun `catalog entry is absent when no debug handler is wired`() {
        setContent(AccountUiState(user = AuthUser("u1", "ada@example.com", null)), onOpenCatalog = null)

        compose.onNodeWithTag(AuthTestTags.CATALOG_ENTRY).assertDoesNotExist()
    }
}
