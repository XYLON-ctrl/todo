@file:OptIn(kotlin.time.ExperimentalTime::class)

package com.xylon.todo.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.xylon.todo.R
import com.xylon.todo.core.model.Category
import com.xylon.todo.core.model.Priority
import com.xylon.todo.core.model.Task
import com.xylon.todo.core.model.TaskStatus
import com.xylon.todo.core.ui.component.CategoryLabel
import com.xylon.todo.core.ui.component.EmptyState
import com.xylon.todo.core.ui.component.ErrorState
import com.xylon.todo.core.ui.component.LoadingTaskList
import com.xylon.todo.core.ui.component.MetricRow
import com.xylon.todo.core.ui.component.MetricTile
import com.xylon.todo.core.ui.component.OfflineBanner
import com.xylon.todo.core.ui.component.PriorityBadge
import com.xylon.todo.core.ui.component.SectionHeader
import com.xylon.todo.core.ui.component.StatusChip
import com.xylon.todo.core.ui.component.SyncStatusChip
import com.xylon.todo.core.ui.component.TaskRow
import com.xylon.todo.core.ui.component.TodoButton
import com.xylon.todo.core.ui.component.TodoButtonVariant
import com.xylon.todo.core.ui.component.TodoCard
import com.xylon.todo.core.ui.component.TodoMessageKind
import com.xylon.todo.core.ui.component.TodoScaffold
import com.xylon.todo.core.ui.component.TodoSearchField
import com.xylon.todo.core.ui.component.TodoSnackbarHost
import com.xylon.todo.core.ui.component.TodoTextField
import com.xylon.todo.core.ui.component.TodoIconButton
import com.xylon.todo.core.ui.component.TodoTopAppBar
import com.xylon.todo.core.ui.component.showTodoMessage
import com.xylon.todo.core.ui.theme.TodoIcons
import com.xylon.todo.core.ui.theme.TodoTheme
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/**
 * Living documentation for the design system: every component with realistic data and live
 * interactions, so layout, contrast, and accessibility can be checked in one place.
 *
 * Replaced by the task list in Phase 2; keep it in the debug variant as a reference.
 */
@Composable
fun DesignSystemScreen(
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    val spacing = TodoTheme.spacing
    val colors = TodoTheme.colors
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val fabMessage = stringResource(R.string.catalog_fab_message)
    val timeZone = remember { TimeZoneContext.System.currentTimeZone() }
    val now = remember { Instant.fromEpochMilliseconds(System.currentTimeMillis()) }
    val gutter = Modifier.padding(horizontal = spacing.screenGutter)

    val categories = remember {
        listOf(
            Category(id = "c1", name = "Work", colorArgb = 0xFF2F5EA8.toInt()),
            Category(id = "c2", name = "Home", colorArgb = 0xFF2F7D68.toInt()),
            Category(id = "c3", name = "Health", colorArgb = 0xFF8A5300.toInt()),
        )
    }
    var tasks by remember {
        mutableStateOf(
            listOf(
                Task(
                    id = "t1",
                    title = "Share standup notes with the team",
                    notes = "Summarize blockers from yesterday",
                    categoryId = "c1",
                    priority = Priority.High,
                    dueAt = now - 3.hours,
                ),
                Task(
                    id = "t2",
                    title = "Review pull request #482",
                    categoryId = "c1",
                    priority = Priority.Medium,
                    dueAt = now + 2.hours,
                ),
                Task(
                    id = "t3",
                    title = "Send March invoice",
                    categoryId = "c2",
                    priority = Priority.Urgent,
                    dueAt = now + 26.hours,
                ),
                Task(
                    id = "t4",
                    title = "Book gym session",
                    categoryId = "c3",
                    priority = Priority.Low,
                    status = TaskStatus.Done,
                    completedAt = now - 1.hours,
                    dueAt = now - 1.hours,
                ),
            ),
        )
    }
    var offline by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var fieldValue by remember { mutableStateOf("") }

    TodoScaffold(
        modifier = modifier,
        topBar = {
            TodoTopAppBar(
                title = stringResource(R.string.catalog_title),
                subtitle = stringResource(R.string.catalog_subtitle),
                navigationIcon = onBack?.let {
                    {
                        TodoIconButton(
                            icon = TodoIcons.Back,
                            contentDescription = stringResource(com.xylon.todo.core.ui.R.string.todo_dismiss),
                            onClick = it,
                        )
                    }
                },
            )
        },
        snackbarHost = { TodoSnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { scope.launch { snackbarHostState.showTodoMessage(fabMessage) } },
                shape = TodoTheme.pill,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Icon(
                    imageVector = TodoIcons.Add,
                    contentDescription = stringResource(com.xylon.todo.core.ui.R.string.todo_action_add_task),
                )
            }
        },
    ) { padding ->
        Column(modifier = Modifier.padding(top = padding.calculateTopPadding())) {
            OfflineBanner(
                visible = offline,
                onRetry = {
                    scope.launch {
                        snackbarHostState.showTodoMessage("Still offline", TodoMessageKind.Error)
                    }
                },
            )
            LazyColumn(
                contentPadding = PaddingValues(
                    top = spacing.sm,
                    bottom = padding.calculateBottomPadding() + 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                item {
                    MetricRow(modifier = gutter) {
                        MetricTile(
                            label = stringResource(R.string.catalog_open_tasks),
                            value = "12",
                            icon = TodoIcons.Inbox,
                            supporting = stringResource(R.string.catalog_supporting_up),
                            supportingColor = colors.success,
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            label = stringResource(R.string.catalog_due_today),
                            value = "4",
                            icon = TodoIcons.Schedule,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                item {
                    MetricRow(modifier = gutter) {
                        MetricTile(
                            label = stringResource(R.string.catalog_overdue),
                            value = "2",
                            icon = TodoIcons.Warning,
                            accent = colors.overdue,
                            supporting = "Oldest 3 days",
                            supportingColor = colors.overdue,
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            label = stringResource(R.string.catalog_completed_week),
                            value = "18",
                            icon = TodoIcons.Trend,
                            accent = colors.success,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                item { SectionHeader(title = stringResource(R.string.catalog_section_typography)) }
                item {
                    TodoCard(modifier = gutter.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(spacing.lg)) {
                            Text(
                                text = stringResource(R.string.catalog_typography_heading),
                                style = TodoTheme.typography.headlineSmall,
                            )
                            Spacer(Modifier.height(spacing.sm))
                            Text(
                                text = stringResource(R.string.catalog_typography_body),
                                style = TodoTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(spacing.md))
                            Text(
                                text = stringResource(R.string.catalog_typography_label),
                                style = TodoTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                item { SectionHeader(title = stringResource(R.string.catalog_section_buttons)) }
                item {
                    Column(
                        modifier = gutter,
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            TodoButton(
                                text = stringResource(R.string.catalog_primary_action),
                                onClick = {},
                                icon = TodoIcons.Add,
                                modifier = Modifier.weight(1f),
                            )
                            TodoButton(
                                text = stringResource(R.string.catalog_saving),
                                onClick = {},
                                loading = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            TodoButton(
                                text = stringResource(R.string.catalog_tonal_action),
                                onClick = {},
                                variant = TodoButtonVariant.Tonal,
                                icon = TodoIcons.Schedule,
                                modifier = Modifier.weight(1f),
                            )
                            TodoButton(
                                text = stringResource(R.string.catalog_outlined_action),
                                onClick = {},
                                variant = TodoButtonVariant.Outlined,
                                icon = TodoIcons.Filter,
                                modifier = Modifier.weight(1f),
                            )
                            TodoButton(
                                text = stringResource(R.string.catalog_text_action),
                                onClick = {},
                                variant = TodoButtonVariant.Text,
                            )
                        }
                    }
                }

                item { SectionHeader(title = stringResource(R.string.catalog_section_inputs)) }
                item {
                    Column(
                        modifier = gutter,
                        verticalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        TodoTextField(
                            value = fieldValue,
                            onValueChange = { fieldValue = it },
                            label = stringResource(R.string.catalog_field_label),
                            placeholder = stringResource(R.string.catalog_field_placeholder),
                            supportingText = stringResource(R.string.catalog_field_support),
                            leadingIcon = TodoIcons.Edit,
                        )
                        TodoTextField(
                            value = "",
                            onValueChange = {},
                            label = stringResource(R.string.catalog_field_label),
                            supportingText = stringResource(R.string.catalog_field_error),
                            isError = true,
                        )
                        TodoSearchField(query = searchQuery, onQueryChange = { searchQuery = it })
                    }
                }

                item { SectionHeader(title = stringResource(R.string.catalog_section_badges)) }
                item {
                    Column(
                        modifier = gutter,
                        verticalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                            PriorityBadge(priority = Priority.Low)
                            PriorityBadge(priority = Priority.Medium)
                            PriorityBadge(priority = Priority.High)
                            PriorityBadge(priority = Priority.Urgent)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            StatusChip(status = TaskStatus.Open, isOverdue = false)
                            StatusChip(status = TaskStatus.Open, isOverdue = true)
                            StatusChip(status = TaskStatus.Done, isOverdue = false)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.lg)) {
                            categories.forEach { CategoryLabel(name = it.name, colorArgb = it.colorArgb) }
                        }
                        SyncStatusChip(pendingCount = 0, conflictCount = 0, isOffline = false)
                        SyncStatusChip(pendingCount = 3, conflictCount = 0, isOffline = false)
                        SyncStatusChip(pendingCount = 0, conflictCount = 1, isOffline = false)
                    }
                }

                item { SectionHeader(title = stringResource(R.string.catalog_section_tasks)) }
                items(tasks.size) { index ->
                    val task = tasks[index]
                    TaskRow(
                        task = task,
                        now = now,
                        timeZone = timeZone,
                        category = categories.firstOrNull { it.id == task.categoryId },
                        onToggle = {
                            tasks = tasks.toMutableList().also { list ->
                                list[index] = task.copy(
                                    status = if (task.isCompleted) TaskStatus.Open else TaskStatus.Done,
                                    completedAt = if (task.isCompleted) null else now,
                                )
                            }
                        },
                        onClick = {
                            scope.launch {
                                snackbarHostState.showTodoMessage(
                                    message = "Editing lands in Phase 2",
                                    kind = TodoMessageKind.Info,
                                )
                            }
                        },
                    )
                }

                item { SectionHeader(title = stringResource(R.string.catalog_section_states)) }
                item {
                    TodoCard(modifier = gutter.fillMaxWidth()) {
                        EmptyState(
                            icon = TodoIcons.Inbox,
                            title = stringResource(R.string.catalog_empty_title),
                            message = stringResource(R.string.catalog_empty_message),
                            action = {
                                TodoButton(
                                    text = stringResource(R.string.catalog_primary_action),
                                    onClick = {},
                                    icon = TodoIcons.Add,
                                )
                            },
                        )
                    }
                }
                item {
                    TodoCard(modifier = gutter.fillMaxWidth()) {
                        ErrorState(
                            title = stringResource(R.string.catalog_error_title),
                            message = stringResource(R.string.catalog_error_message),
                            onRetry = {},
                        )
                    }
                }
                item {
                    TodoCard(modifier = gutter.fillMaxWidth()) {
                        LoadingTaskList(rowCount = 3, modifier = Modifier.padding(vertical = spacing.sm))
                    }
                }

                item { SectionHeader(title = stringResource(R.string.catalog_section_offline)) }
                item {
                    Row(
                        modifier = gutter.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.catalog_offline_toggle),
                            style = TodoTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = offline, onCheckedChange = { offline = it })
                    }
                }
            }
        }
    }
}
