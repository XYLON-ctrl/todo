package com.xylon.todo.feature.auth.register

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.Composable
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
import com.xylon.todo.core.auth.auth.CredentialsValidator
import com.xylon.todo.core.ui.component.TodoButton
import com.xylon.todo.core.ui.component.TodoTextField
import com.xylon.todo.core.ui.component.auth.AuthErrorBanner
import com.xylon.todo.core.ui.component.auth.AuthFooterLink
import com.xylon.todo.core.ui.component.auth.AuthScaffold
import com.xylon.todo.core.ui.component.auth.PasswordRequirementHint
import com.xylon.todo.core.ui.component.auth.TodoPasswordField
import com.xylon.todo.core.ui.theme.TodoIcons
import com.xylon.todo.core.ui.theme.TodoTheme
import com.xylon.todo.feature.auth.AuthTestTags
import com.xylon.todo.feature.auth.appErrorMessage
import com.xylon.todo.feature.auth.fieldErrorMessage

/**
 * Stateless registration form. The confirm field exists because a typo in a masked password is
 * unrecoverable once the account is created; it is validated locally and never sent anywhere.
 */
@Composable
fun RegisterScreen(
    uiState: RegisterUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onToggleConfirmPasswordVisibility: () -> Unit,
    onSubmit: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val passwordFocus = remember { FocusRequester() }
    val confirmFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val submit = {
        keyboard?.hide()
        onSubmit()
    }

    AuthScaffold(
        title = stringResource(R.string.auth_register_title),
        subtitle = stringResource(R.string.auth_register_subtitle),
        modifier = modifier,
        footer = {
            AuthFooterLink(
                prompt = stringResource(R.string.auth_register_have_account),
                actionLabel = stringResource(R.string.auth_register_sign_in),
                onClick = onSignIn,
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
                    .testTag(AuthTestTags.REGISTER_EMAIL)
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
            Column {
                TodoPasswordField(
                    value = uiState.password,
                    onValueChange = onPasswordChange,
                    label = stringResource(R.string.auth_field_password),
                    visible = uiState.passwordVisible,
                    onToggleVisibility = onTogglePasswordVisibility,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(passwordFocus)
                        .testTag(AuthTestTags.REGISTER_PASSWORD)
                        .semantics { contentType = ContentType.NewPassword },
                    error = fieldErrorMessage(uiState.fieldErrors[AuthFields.PASSWORD]),
                    enabled = !uiState.submitting,
                    imeAction = ImeAction.Next,
                    keyboardActions = KeyboardActions(onNext = { confirmFocus.requestFocus() }),
                )
                Spacer(Modifier.height(TodoTheme.spacing.xs))
                PasswordRequirementHint(
                    hint = stringResource(
                        R.string.auth_password_hint,
                        CredentialsValidator.MIN_PASSWORD_LENGTH,
                    ),
                )
            }
            TodoPasswordField(
                value = uiState.confirmPassword,
                onValueChange = onConfirmPasswordChange,
                label = stringResource(R.string.auth_field_confirm_password),
                visible = uiState.confirmPasswordVisible,
                onToggleVisibility = onToggleConfirmPasswordVisibility,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(confirmFocus)
                    .testTag(AuthTestTags.REGISTER_CONFIRM)
                    .semantics { contentType = ContentType.NewPassword },
                error = fieldErrorMessage(uiState.fieldErrors[AuthFields.CONFIRM_PASSWORD]),
                enabled = !uiState.submitting,
                imeAction = ImeAction.Next,
            )
            TodoTextField(
                value = uiState.displayName,
                onValueChange = onDisplayNameChange,
                label = stringResource(R.string.auth_field_display_name),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(AuthTestTags.REGISTER_DISPLAY_NAME)
                    .semantics { contentType = ContentType.PersonFullName },
                supportingText = fieldErrorMessage(uiState.fieldErrors[AuthFields.DISPLAY_NAME])
                    ?: stringResource(R.string.auth_display_name_hint),
                isError = uiState.fieldErrors.containsKey(AuthFields.DISPLAY_NAME),
                enabled = !uiState.submitting,
                leadingIcon = TodoIcons.Person,
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done,
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
            AuthErrorBanner(message = uiState.formError?.let { appErrorMessage(it) })
            Spacer(Modifier.height(TodoTheme.spacing.sm))
            TodoButton(
                text = stringResource(R.string.auth_register_submit),
                onClick = submit,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(AuthTestTags.REGISTER_SUBMIT),
                enabled = uiState.canSubmit,
                loading = uiState.submitting,
            )
        }
    }
}
