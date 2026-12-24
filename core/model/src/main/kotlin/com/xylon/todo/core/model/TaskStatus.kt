package com.xylon.todo.core.model

enum class TaskStatus {
    Open,
    Done,
    Archived;

    val isCompleted: Boolean get() = this == Done
}
