package com.xylon.todo.feature.auth.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.xylon.todo.R
import com.xylon.todo.core.auth.auth.AuthFields
import com.xylon.todo.core.ui.component.TodoButton
import com.xylon.todo.core.ui.component.TodoTextField
import com.xylon.todo.core.ui.component.auth.AuthErrorBanner
import com.xylon.todo.core.ui.component.auth.AuthFooterLink
import com.xylon.todo.core.ui.component.auth.AuthScaffold
import com.xylon.todo.core.ui.component.auth.TodoPasswordField
import com.xylon.todo.core.ui.theme.TodoIcons
import com.xylon.todo.core.ui.theme.TodoTheme
import com.xylon.todo.feature.auth.AuthTestTags
import com.xylon.todo.feature.auth.appErrorMessage
import com.xylon.todo.feature.auth.fieldErrorMessage
import kotlinx.coroutines.flow.Flow

/**
 * Stateless login form: every piece of behaviour arrives as state or a callback, so the screen
 * can be rendered in tests and previews without a repository.
 *
 * Autofill content types let the platform password manager fill both fields, and the IME
 * "next" action moves focus to the password before "done" submits.
 */
@Composable
fun LoginScreen(
    uiState: LoginUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onSubmit: () -> Unit,
    onCreateAccount: () -> Unit,
    modifier: Modifier = Modifier,
    events: Flow<LoginEvent>? = null,
) {
    val passwordFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    if (events != null) {
        LaunchedEffect(events) {
            events.collect { event ->
                when (event) {
                    LoginEvent.SignedIn -> keyboard?.hide()
                }
            }
        }
    }

    val submit = {
        keyboard?.hide()
        onSubmit()
    }

    AuthScaffold(
        title = stringResource(R.string.auth_login_title),
        subtitle = stringResource(R.string.auth_login_subtitle),
        modifier = modifier,
        footer = {
            AuthFooterLink(
                prompt = stringResource(R.string.auth_login_no_account),
                actionLabel = stringResource(R.string.auth_login_create_account),
                onClick = onCreateAccount,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(AuthTestTags.LOGIN_CREATE_ACCOUNT),
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(TodoTheme.spacing.lg)) {
            TodoTextField(
                value = uiState.email,
                onValueChange = onEmailChange,
                label = stringResource(R.string.auth_field_email),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(AuthTestTags.LOGIN_EMAIL)
                    .semantics {
                        contentType = ContentType.EmailAddress + ContentType.Username
                    },
                supportingText = fieldErrorMessage(uiState.fieldErrors[AuthFields.EMAIL]),
                isError = uiState.fieldErrors.containsKey(AuthFields.EMAIL),
                enabled = !uiState.submitting,
                leadingIcon = TodoIcons.Mail,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
                keyboardActions = KeyboardActions(onNext = { passwordFocus.requestFocus() }),
            )
            TodoPasswordField(
                value = uiState.password,
                onValueChange = onPasswordChange,
                label = stringResource(R.string.auth_field_password),
                visible = uiState.passwordVisible,
                onToggleVisibility = onTogglePasswordVisibility,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(passwordFocus)
                    .testTag(AuthTestTags.LOGIN_PASSWORD)
                    .semantics { contentType = ContentType.Password },
                error = fieldErrorMessage(uiState.fieldErrors[AuthFields.PASSWORD]),
                enabled = !uiState.submitting,
                imeAction = ImeAction.Done,
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
            AuthErrorBanner(message = uiState.formError?.let { appErrorMessage(it) })
            Spacer(Modifier.height(TodoTheme.spacing.sm))
            TodoButton(
                text = stringResource(R.string.auth_login_submit),
                onClick = submit,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(AuthTestTags.LOGIN_SUBMIT),
                enabled = uiState.canSubmit,
                loading = uiState.submitting,
            )
        }
    }
}
