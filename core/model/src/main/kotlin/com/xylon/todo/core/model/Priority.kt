package com.xylon.todo.core.model

/**
 * Task priority. [level] is persisted and used for ordering, so values must remain stable
 * across releases (they mirror the Postgres enum ordering in Phase 1).
 */
enum class Priority(val level: Int) {
    None(0),
    Low(1),
    Medium(2),
    High(3),
    Urgent(4);

    companion object {
        fun fromLevel(level: Int): Priority = entries.firstOrNull { it.level == level } ?: None
    }
}
