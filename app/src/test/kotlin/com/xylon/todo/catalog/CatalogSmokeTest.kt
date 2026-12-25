package com.xylon.todo.catalog

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.xylon.todo.R
import com.xylon.todo.core.ui.theme.TodoTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class CatalogSmokeTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun catalogRendersHeaderMetricsAndTasks() {
        compose.setContent { TodoTheme { DesignSystemScreen() } }

        compose.onNodeWithText(context.getString(R.string.catalog_title)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.catalog_open_tasks)).assertIsDisplayed()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Share standup notes with the team"))
        compose.onNodeWithText("Share standup notes with the team", substring = true).assertIsDisplayed()
    }

    @Test
    fun catalogFabShowsSnackbar() {
        compose.setContent { TodoTheme { DesignSystemScreen() } }

        compose.onNodeWithContentDescription(
            context.getString(com.xylon.todo.core.ui.R.string.todo_action_add_task),
        ).performClick()

        val message = context.getString(R.string.catalog_fab_message)
        compose.waitUntil(3_000) {
            compose.onAllNodesWithText(message).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(message).assertIsDisplayed()
    }
}
