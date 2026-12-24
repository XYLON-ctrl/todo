package com.xylon.todo.core.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.xylon.todo.core.ui.R
import com.xylon.todo.core.ui.theme.TodoIcons
import com.xylon.todo.core.ui.theme.TodoTheme
import com.xylon.todo.core.ui.theme.rememberAnimationsEnabled

/**
 * Empty state for a screen that legitimately has nothing to show (no tasks, no results).
 * Explains why the screen is empty and offers the single next action as an explicit slot, so
 * there are never dead controls.
 */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    action: @Composable (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = TodoTheme.spacing.xxl, vertical = TodoTheme.spacing.huge),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(TodoTheme.spacing.lg))
        Text(
            text = title,
            style = TodoTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(TodoTheme.spacing.xs))
        Text(
            text = message,
            style = TodoTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 320.dp),
        )
        if (action != null) {
            Spacer(Modifier.height(TodoTheme.spacing.lg))
            action()
        }
    }
}

/**
 * Failure state. Shows what failed in plain language and always offers a retry when the
 * error is retryable; details stay in logs, never on screen.
 */
@Composable
fun ErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    retryLabel: String = stringResource(R.string.todo_retry),
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = TodoTheme.spacing.xxl, vertical = TodoTheme.spacing.huge),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(
                    color = TodoTheme.colors.overdueContainer,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = TodoIcons.Error,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = TodoTheme.colors.onOverdueContainer,
            )
        }
        Spacer(Modifier.height(TodoTheme.spacing.lg))
        if (title != null) {
            Text(
                text = title,
                style = TodoTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(TodoTheme.spacing.xs))
        }
        Text(
            text = message,
            style = TodoTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 320.dp),
        )
        Spacer(Modifier.height(TodoTheme.spacing.lg))
        TodoButton(
            text = retryLabel,
            onClick = onRetry,
            variant = TodoButtonVariant.Tonal,
            icon = TodoIcons.Refresh,
        )
    }
}

/**
 * Persistent, non-blocking offline notice. Announced politely by TalkBack when it appears so
 * the user understands why edits are not reaching other devices yet.
 */
@Composable
fun OfflineBanner(
    visible: Boolean,
    modifier: Modifier = Modifier,
    message: String = stringResource(R.string.todo_offline_message),
    onRetry: (() -> Unit)? = null,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val motion = TodoTheme.motion
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (animationsEnabled) {
            expandVertically(animationSpec = tween(motion.short)) + fadeIn(tween(motion.short))
        } else {
            EnterTransition.None
        },
        exit = if (animationsEnabled) {
            shrinkVertically(animationSpec = tween(motion.short)) + fadeOut(tween(motion.short))
        } else {
            ExitTransition.None
        },
    ) {
        Surface(
            color = TodoTheme.colors.warningContainer,
            contentColor = TodoTheme.colors.onWarningContainer,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = TodoTheme.spacing.screenGutter,
                        end = TodoTheme.spacing.sm,
                        top = TodoTheme.spacing.sm,
                        bottom = TodoTheme.spacing.sm,
                    )
                    .semantics { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TodoTheme.spacing.sm),
            ) {
                Icon(
                    imageVector = TodoIcons.Offline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = message,
                    style = TodoTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                if (onRetry != null) {
                    TodoIconButton(
                        icon = TodoIcons.Refresh,
                        contentDescription = stringResource(R.string.todo_retry),
                        onClick = onRetry,
                    )
                }
            }
        }
    }
}

/**
 * Skeleton list shown while the first page of tasks loads from disk. Uses a slow opacity
 * pulse; with animations disabled it renders as static blocks instead (no motion sickness,
 * no battery cost).
 */
@Composable
fun LoadingTaskList(
    modifier: Modifier = Modifier,
    rowCount: Int = 6,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val pulseAlpha = if (animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "skeleton")
        val alpha by transition.animateFloat(
            initialValue = 0.4f,
            targetValue = 0.85f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "skeleton-alpha",
        )
        alpha
    } else {
        0.6f
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(TodoTheme.spacing.md),
    ) {
        repeat(rowCount) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = TodoTheme.spacing.screenGutter,
                        vertical = TodoTheme.spacing.sm,
                    )
                    .alpha(pulseAlpha),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(24.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
                )
                Spacer(Modifier.width(TodoTheme.spacing.md))
                Column(Modifier.weight(1f)) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.72f)
                            .height(14.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceContainerHigh,
                                MaterialTheme.shapes.extraSmall,
                            ),
                    )
                    Spacer(Modifier.height(TodoTheme.spacing.sm))
                    Box(
                        Modifier
                            .fillMaxWidth(0.4f)
                            .height(10.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceContainerHigh,
                                MaterialTheme.shapes.extraSmall,
                            ),
                    )
                }
            }
        }
    }
}
