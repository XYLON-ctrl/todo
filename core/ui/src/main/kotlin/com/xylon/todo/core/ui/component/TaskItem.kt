@file:OptIn(kotlin.time.ExperimentalTime::class)

package com.xylon.todo.core.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xylon.todo.core.model.Category
import com.xylon.todo.core.model.Priority
import com.xylon.todo.core.model.Task
import com.xylon.todo.core.ui.R
import com.xylon.todo.core.ui.theme.TodoIcons
import com.xylon.todo.core.ui.theme.TodoTheme
import com.xylon.todo.core.ui.theme.rememberAnimationsEnabled
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Completion control with a 48dp hit target and a checkbox role, so TalkBack announces
 * "checked"/"not checked" and toggling is a single accessible action.
 */
@Composable
fun TaskCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val scale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.92f,
        animationSpec = if (animationsEnabled) tween(TodoTheme.motion.fast) else snap(),
        label = "task-checkbox-scale",
    )
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .toggleable(
                value = checked,
                onValueChange = onCheckedChange,
                enabled = enabled,
                role = Role.Checkbox,
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (checked) TodoIcons.CheckCircle else TodoIcons.Unchecked,
            contentDescription = null,
            modifier = Modifier
                .size(26.dp)
                .scale(scale),
            tint = if (checked) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            },
        )
    }
}

/**
 * One task in a list: completion, title, and a metadata line with due date, category and
 * priority. The whole row is tappable to edit; the checkbox remains an independent target.
 */
@Composable
fun TaskRow(
    task: Task,
    now: Instant,
    timeZone: TimeZone,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    category: Category? = null,
) {
    val overdue = task.isOverdue(now)
    val completed = task.isCompleted
    val editLabel = stringResource(R.string.todo_action_edit_task)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClickLabel = editLabel, onClick = onClick)
            .padding(
                horizontal = TodoTheme.spacing.screenGutter,
                vertical = TodoTheme.spacing.md,
            ),
        verticalAlignment = Alignment.Top,
    ) {
        TaskCheckbox(
            checked = completed,
            onCheckedChange = { onToggle() },
            contentDescription = task.title,
        )
        Spacer(Modifier.width(TodoTheme.spacing.sm))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = task.title,
                style = TodoTheme.typography.bodyLarge,
                color = if (completed) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                textDecoration = if (completed) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!task.notes.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = task.notes.orEmpty(),
                    style = TodoTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val hasMeta = task.dueAt != null || category != null || task.priority != Priority.None
            if (hasMeta) {
                Spacer(Modifier.height(TodoTheme.spacing.xs + 2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(TodoTheme.spacing.md),
                ) {
                    task.dueAt?.let { dueAt ->
                        DueLabel(dueAt = dueAt, now = now, timeZone = timeZone, isCompleted = completed)
                    }
                    category?.let {
                        CategoryLabel(name = it.name, colorArgb = it.colorArgb)
                    }
                    if (task.priority != Priority.None) {
                        PriorityBadge(priority = task.priority)
                    }
                }
            }
        }
    }
}

/**
 * Human due-date label: relative for today/tomorrow/yesterday, explicit date otherwise, and
 * an error-colored "Overdue" prefix once the due instant has passed. Locale-aware time is
 * formatted in the user's time zone, not the device's fixed offset.
 */
@Composable
fun DueLabel(
    dueAt: Instant,
    now: Instant,
    timeZone: TimeZone,
    modifier: Modifier = Modifier,
    isCompleted: Boolean = false,
) {
    val colors = TodoTheme.colors
    val dueLocal = dueAt.toLocalDateTime(timeZone)
    val nowLocal = now.toLocalDateTime(timeZone)
    val dayDelta = dueLocal.date.toEpochDays() - nowLocal.date.toEpochDays()
    val overdue = dayDelta < 0L && !isCompleted

    val timeText = java.time.LocalTime.of(dueLocal.hour, dueLocal.minute)
        .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
    val locale = LocalConfiguration.current.locales[0]
    val dateText = java.time.LocalDate.of(
        dueLocal.year,
        dueLocal.month.ordinal + 1,
        dueLocal.day,
    ).format(DateTimeFormatter.ofPattern("EEE, MMM d", locale))

    val text = when {
        overdue -> stringResource(R.string.todo_due_overdue, dateText, timeText)
        dayDelta == 0L -> stringResource(R.string.todo_due_today, timeText)
        dayDelta == 1L -> stringResource(R.string.todo_due_tomorrow, timeText)
        dayDelta == -1L -> stringResource(R.string.todo_due_yesterday, timeText)
        else -> "$dateText · $timeText"
    }
    val tint = when {
        overdue -> colors.overdue
        isCompleted -> MaterialTheme.colorScheme.onSurfaceVariant
        dayDelta == 0L -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = if (overdue) TodoIcons.Warning else TodoIcons.Calendar,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = tint,
        )
        Text(text = text, style = TodoTheme.typography.labelMedium, color = tint)
    }
}
