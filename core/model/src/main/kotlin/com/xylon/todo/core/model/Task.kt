package com.xylon.todo.core.model

import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * A single task. [id] is generated on the device (UUID) so tasks can be created while
 * offline; [version] is the server-side optimistic concurrency token (Phase 3+).
 */
data class Task(
    val id: String,
    val title: String,
    val notes: String? = null,
    val categoryId: String? = null,
    val priority: Priority = Priority.None,
    val status: TaskStatus = TaskStatus.Open,
    val dueAt: Instant? = null,
    val remindAt: Instant? = null,
    val completedAt: Instant? = null,
    val createdAt: Instant = Instant.parse("1970-01-01T00:00:00Z"),
    val updatedAt: Instant = createdAt,
    val version: Int = 0,
) {
    val isCompleted: Boolean get() = status.isCompleted

    fun isOverdue(now: Instant): Boolean =
        status == TaskStatus.Open && dueAt != null && dueAt < now

    fun dueDate(timeZone: TimeZone): LocalDate? = dueAt?.toLocalDateTime(timeZone)?.date

    fun isDueToday(now: Instant, timeZone: TimeZone): Boolean =
        dueDate(timeZone) != null && dueDate(timeZone) == now.toLocalDateTime(timeZone).date

    /** Effective due date used for ordering: completed tasks sort by completion time. */
    fun sortInstant(): Instant = completedAt ?: dueAt ?: createdAt
}
