@file:Suppress("DEPRECATION")

package com.xylon.todo.core.ui.component.auth

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.xylon.todo.core.ui.R
import com.xylon.todo.core.ui.component.TodoTextField
import com.xylon.todo.core.ui.theme.TodoIcons
import com.xylon.todo.core.ui.theme.TodoTheme

/**
 * Password input with an explicit visibility toggle.
 *
 * The toggle is a separate 48dp target (never part of the text area, so it cannot be hit while
 * typing) and announces both its action and the current state, because a bare eye icon does not
 * tell a screen-reader user whether the password is currently readable.
 */
@Composable
fun TodoPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    visible: Boolean,
    onToggleVisibility: () -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Done,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val visibleState = stringResource(
        if (visible) R.string.todo_password_state_visible else R.string.todo_password_state_hidden,
    )
    TodoTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier,
        supportingText = error,
        isError = error != null,
        enabled = enabled,
        leadingIcon = TodoIcons.Lock,
        visualTransformation = if (visible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        keyboardType = KeyboardType.Password,
        imeAction = imeAction,
        keyboardActions = keyboardActions,
        trailingIcon = {
            IconButton(
                onClick = onToggleVisibility,
                modifier = Modifier.semantics { stateDescription = visibleState },
            ) {
                Icon(
                    imageVector = if (visible) TodoIcons.HidePassword else TodoIcons.ShowPassword,
                    contentDescription = stringResource(
                        if (visible) {
                            R.string.todo_action_hide_password
                        } else {
                            R.string.todo_action_show_password
                        },
                    ),
                )
            }
        },
    )
}

/**
 * States the password rule while typing instead of only after a rejected submit. The byte limit
 * is called out because multibyte characters consume more than one of the 72 bytes.
 */
@Composable
fun PasswordRequirementHint(
    hint: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = hint,
        modifier = modifier.fillMaxWidth(),
        style = TodoTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
