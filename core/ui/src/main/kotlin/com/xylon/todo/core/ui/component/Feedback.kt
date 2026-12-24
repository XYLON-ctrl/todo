package com.xylon.todo.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xylon.todo.core.ui.theme.TodoIcons
import com.xylon.todo.core.ui.theme.TodoTheme

/** Severity of a user-facing message; drives icon choice so meaning never depends on color. */
enum class TodoMessageKind { Success, Info, Error }

data class TodoSnackbarVisuals(
    override val message: String,
    val kind: TodoMessageKind = TodoMessageKind.Info,
) : SnackbarVisuals {
    override val actionLabel: String? = null
    override val withDismissAction: Boolean = false
    override val duration: SnackbarDuration = SnackbarDuration.Short
}

/**
 * Snackbar host for transient confirmations and errors. Consistent shape and icon per
 * severity, appearing above the FAB and bottom bars through the scaffold slot.
 */
@Composable
fun TodoSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        val visuals = data.visuals
        if (visuals is TodoSnackbarVisuals) {
            Snackbar(
                shape = MaterialTheme.shapes.small,
                containerColor = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(TodoTheme.spacing.sm),
                ) {
                    Icon(
                        imageVector = when (visuals.kind) {
                            TodoMessageKind.Success -> TodoIcons.CheckCircle
                            TodoMessageKind.Info -> TodoIcons.Schedule
                            TodoMessageKind.Error -> TodoIcons.Error
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(text = visuals.message, style = TodoTheme.typography.bodyMedium)
                }
            }
        } else {
            Snackbar(snackbarData = data)
        }
    }
}

/** Shows a themed snackbar and suspends until it is dismissed. */
suspend fun SnackbarHostState.showTodoMessage(
    message: String,
    kind: TodoMessageKind = TodoMessageKind.Info,
): SnackbarResult = showSnackbar(TodoSnackbarVisuals(message = message, kind = kind))
