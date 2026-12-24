package com.xylon.todo.core.model

/**
 * A user-owned task category. [colorArgb] is stored as a 32-bit ARGB value so the same
 * value round-trips between Postgres, Room and Compose without a color-name mapping.
 */
data class Category(
    val id: String,
    val name: String,
    val colorArgb: Int,
    val position: Int = 0,
    val isArchived: Boolean = false,
)
