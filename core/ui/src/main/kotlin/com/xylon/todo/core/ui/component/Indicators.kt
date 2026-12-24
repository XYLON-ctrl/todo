package com.xylon.todo.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.xylon.todo.core.model.Priority
import com.xylon.todo.core.model.TaskStatus
import com.xylon.todo.core.ui.R
import com.xylon.todo.core.ui.theme.TodoIcons
import com.xylon.todo.core.ui.theme.TodoTheme

/** Resolves the semantic color for a priority; also used by filters and charts. */
@Composable
fun Priority.color(): Color = with(TodoTheme.colors) {
    when (this@color) {
        Priority.None -> priorityNone
        Priority.Low -> priorityLow
        Priority.Medium -> priorityMedium
        Priority.High -> priorityHigh
        Priority.Urgent -> priorityUrgent
    }
}

internal fun Priority.labelRes(): Int = when (this) {
    Priority.None -> R.string.todo_priority_none
    Priority.Low -> R.string.todo_priority_low
    Priority.Medium -> R.string.todo_priority_medium
    Priority.High -> R.string.todo_priority_high
    Priority.Urgent -> R.string.todo_priority_urgent
}

/**
 * Compact dot used inside list rows where space is tight. The surrounding row carries the
 * priority in text/semantics, so the dot itself is excluded from the accessibility tree.
 */
@Composable
fun PriorityDot(
    priority: Priority,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier = modifier
            .size(8.dp)
            .background(color = priority.color(), shape = CircleShape)
            .clearAndSetSemantics { },
    )
}

/**
 * Priority as a labelled badge: color dot, text, and a spoken "Priority: High" description.
 * Renders nothing for [Priority.None] so unprioritised rows stay quiet.
 */
@Composable
fun PriorityBadge(
    priority: Priority,
    modifier: Modifier = Modifier,
) {
    if (priority == Priority.None) return
    val label = stringResource(priority.labelRes())
    val description = stringResource(R.string.todo_priority_label, label)
    Row(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = description
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PriorityDot(priority)
        Text(
            text = label,
            style = TodoTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private data class ChipSpec(
    val container: Color,
    val content: Color,
    val icon: ImageVector,
    val labelRes: Int,
)

/**
 * Task status as a pill. Overdue outranks the stored status because that is the state the
 * user needs to notice.
 */
@Composable
fun StatusChip(
    status: TaskStatus,
    isOverdue: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = TodoTheme.colors
    val neutralContainer = MaterialTheme.colorScheme.surfaceVariant
    val neutralContent = MaterialTheme.colorScheme.onSurfaceVariant
    val spec = when {
        isOverdue -> ChipSpec(
            colors.overdueContainer,
            colors.onOverdueContainer,
            TodoIcons.Warning,
            R.string.todo_status_overdue,
        )

        status == TaskStatus.Done -> ChipSpec(
            colors.successContainer,
            colors.onSuccessContainer,
            TodoIcons.CheckCircle,
            R.string.todo_status_done,
        )

        status == TaskStatus.Archived -> ChipSpec(
            neutralContainer,
            neutralContent,
            TodoIcons.Inbox,
            R.string.todo_status_archived,
        )

        else -> ChipSpec(
            neutralContainer,
            neutralContent,
            TodoIcons.Schedule,
            R.string.todo_status_open,
        )
    }
    ChipPill(spec = spec, label = stringResource(spec.labelRes), modifier = modifier)
}

/** Category label with its user-chosen color; the name is always present, so color is optional. */
@Composable
fun CategoryLabel(
    name: String,
    colorArgb: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Spacer(
            modifier = Modifier
                .size(8.dp)
                .background(Color(colorArgb), CircleShape)
                .clearAndSetSemantics { },
        )
        Text(
            text = name,
            style = TodoTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Sync feedback for the settings screen. Syncing is background work, so it is reported as
 * text plus icon rather than an overlay that blocks the user.
 */
@Composable
fun SyncStatusChip(
    pendingCount: Int,
    conflictCount: Int,
    isOffline: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = TodoTheme.colors
    val neutralContainer = MaterialTheme.colorScheme.surfaceVariant
    val neutralContent = MaterialTheme.colorScheme.onSurfaceVariant
    val (spec, label) = when {
        isOffline -> ChipSpec(
            neutralContainer,
            neutralContent,
            TodoIcons.Offline,
            R.string.todo_offline_message,
        ) to stringResource(R.string.todo_offline_message)

        conflictCount > 0 -> ChipSpec(
            colors.overdueContainer,
            colors.onOverdueContainer,
            TodoIcons.Warning,
            R.string.todo_sync_conflict,
        ) to stringResource(R.string.todo_sync_conflict, conflictCount)

        pendingCount > 0 -> ChipSpec(
            neutralContainer,
            neutralContent,
            TodoIcons.Sync,
            R.string.todo_sync_pending,
        ) to stringResource(R.string.todo_sync_pending, pendingCount)

        else -> ChipSpec(
            colors.successContainer,
            colors.onSuccessContainer,
            TodoIcons.Synced,
            R.string.todo_sync_synced,
        ) to stringResource(R.string.todo_sync_synced)
    }
    ChipPill(spec = spec, label = label, modifier = modifier)
}

@Composable
private fun ChipPill(
    spec: ChipSpec,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = TodoTheme.pill,
        color = spec.container,
        contentColor = spec.content,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = spec.icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
            Text(text = label, style = TodoTheme.typography.labelMedium)
        }
    }
}
