package com.xylon.todo.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.xylon.todo.core.ui.R
import com.xylon.todo.core.ui.theme.MinimumTouchTarget
import com.xylon.todo.core.ui.theme.TodoTheme

enum class TodoButtonVariant { Primary, Tonal, Outlined, Text }

/**
 * Single button component for all actions. Enforces the 48dp minimum height, shows a
 * non-blocking progress indicator while [loading], and announces that state so TalkBack
 * users know the tap registered.
 */
@Composable
fun TodoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: TodoButtonVariant = TodoButtonVariant.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val isEnabled = enabled && !loading
    val loadingLabel = stringResource(R.string.todo_loading)
    val buttonModifier = modifier
        .heightIn(min = MinimumTouchTarget)
        .then(
            if (loading) {
                Modifier.semantics { stateDescription = loadingLabel }
            } else {
                Modifier
            },
        )

    val content: @Composable () -> Unit = {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = LocalContentColor.current,
                )
                Spacer(Modifier.width(TodoTheme.spacing.sm))
            } else if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(TodoTheme.spacing.sm))
            }
            Text(text = text, style = TodoTheme.typography.labelLarge)
        }
    }

    when (variant) {
        TodoButtonVariant.Primary -> Button(
            onClick = onClick,
            modifier = buttonModifier,
            enabled = isEnabled,
            shape = TodoTheme.pill,
            contentPadding = ButtonDefaults.ContentPadding,
        ) { content() }

        TodoButtonVariant.Tonal -> FilledTonalButton(
            onClick = onClick,
            modifier = buttonModifier,
            enabled = isEnabled,
            shape = TodoTheme.pill,
            contentPadding = ButtonDefaults.ContentPadding,
        ) { content() }

        TodoButtonVariant.Outlined -> OutlinedButton(
            onClick = onClick,
            modifier = buttonModifier,
            enabled = isEnabled,
            shape = TodoTheme.pill,
            contentPadding = ButtonDefaults.ContentPadding,
        ) { content() }

        TodoButtonVariant.Text -> TextButton(
            onClick = onClick,
            modifier = buttonModifier,
            enabled = isEnabled,
            shape = TodoTheme.pill,
            contentPadding = ButtonDefaults.ContentPadding,
        ) { content() }
    }
}

/**
 * Icon-only action with a 48dp hit target. [contentDescription] is required because the icon
 * carries no text; pass null only when the icon is decorative and the parent is labelled.
 */
@Composable
fun TodoIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(MinimumTouchTarget),
        enabled = enabled,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(24.dp),
        )
    }
}
