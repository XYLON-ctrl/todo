package com.xylon.todo.core.ui.component.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.xylon.todo.core.ui.theme.TodoIcons
import com.xylon.todo.core.ui.theme.TodoTheme

/**
 * Form-level failure banner: a rejected sign-in, an unreachable server, a used email address.
 *
 * Rendered as a live region so a screen-reader user hears the reason without having to hunt for
 * it, and prefixed with an icon so the meaning never depends on the red tint alone.
 */
@Composable
fun AuthErrorBanner(
    message: String?,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Assertive },
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ) {
            Row(
                modifier = Modifier.padding(
                    horizontal = TodoTheme.spacing.lg,
                    vertical = TodoTheme.spacing.md,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TodoTheme.spacing.sm),
            ) {
                Icon(
                    imageVector = TodoIcons.Error,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                // The banner text can be long on small screens; it wraps instead of truncating.
                Text(
                    text = message.orEmpty(),
                    style = TodoTheme.typography.bodyMedium,
                )
            }
        }
    }
}

/**
 * Neutral informational panel used by the "check your inbox" screen. Same geometry as the error
 * banner so the two read as one family.
 */
@Composable
fun AuthInfoPanel(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(TodoTheme.spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(TodoTheme.spacing.md),
        ) {
            Icon(
                imageVector = TodoIcons.Mail,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Column {
                Text(
                    text = title,
                    style = TodoTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = message,
                    style = TodoTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
