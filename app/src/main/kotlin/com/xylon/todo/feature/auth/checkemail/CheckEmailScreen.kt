package com.xylon.todo.feature.auth.checkemail

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.xylon.todo.R
import com.xylon.todo.core.ui.component.TodoButton
import com.xylon.todo.core.ui.component.TodoButtonVariant
import com.xylon.todo.core.ui.component.auth.AuthInfoPanel
import com.xylon.todo.core.ui.component.auth.AuthScaffold
import com.xylon.todo.core.ui.theme.TodoTheme

/**
 * Terminal state for a confirmed sign-up. It shows the address the mail went to, because that is
 * the one thing the user needs to check, and offers the only action that helps: go back and sign
 * in once confirmed.
 */
@Composable
fun CheckEmailScreen(
    email: String,
    onBackToSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AuthScaffold(
        title = stringResource(R.string.auth_check_email_title),
        subtitle = stringResource(R.string.auth_check_email_subtitle),
        modifier = modifier,
    ) {
        AuthInfoPanel(
            title = stringResource(R.string.auth_check_email_panel_title),
            message = stringResource(R.string.auth_check_email_panel_message, email),
        )
        Spacer(Modifier.height(TodoTheme.spacing.lg))
        Text(
            text = stringResource(R.string.auth_check_email_help),
            style = TodoTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(TodoTheme.spacing.xxl))
        TodoButton(
            text = stringResource(R.string.auth_check_email_back),
            onClick = onBackToSignIn,
            modifier = Modifier.fillMaxWidth(),
            variant = TodoButtonVariant.Tonal,
        )
    }
}
