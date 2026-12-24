package com.xylon.todo.core.model

/**
 * Query describing which tasks a screen wants. Kept as a value object so the same filter can
 * drive a Room query (Phase 3) and a list header ("3 of 12 tasks").
 */
data class TaskFilter(
    val status: StatusFilter = StatusFilter.Active,
    val categoryIds: Set<String> = emptySet(),
    val priorities: Set<Priority> = emptySet(),
    val query: String = "",
    val dueBefore: kotlin.time.Instant? = null,
) {
    val isEmpty: Boolean
        get() = status == StatusFilter.All && categoryIds.isEmpty() &&
            priorities.isEmpty() && query.isBlank() && dueBefore == null

    enum class StatusFilter { Active, Completed, All }

    fun matches(task: Task): Boolean {
        val statusMatches = when (status) {
            StatusFilter.Active -> task.status == TaskStatus.Open
            StatusFilter.Completed -> task.status == TaskStatus.Done
            StatusFilter.All -> task.status != TaskStatus.Archived
        }
        if (!statusMatches) return false
        if (categoryIds.isNotEmpty() && task.categoryId !in categoryIds) return false
        if (priorities.isNotEmpty() && task.priority !in priorities) return false
        if (query.isNotBlank() && !task.title.contains(query.trim(), ignoreCase = true) &&
            task.notes?.contains(query.trim(), ignoreCase = true) != true
        ) {
            return false
        }
        if (dueBefore != null && (task.dueAt == null || task.dueAt >= dueBefore)) return false
        return true
    }
}
