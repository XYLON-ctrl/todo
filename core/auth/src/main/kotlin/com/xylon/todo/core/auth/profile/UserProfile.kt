package com.xylon.todo.core.auth.profile

/**
 * Profile data owned by the signed-in user. Deliberately minimal: only what a screen
 * displays today. Timestamps and other columns stay in the database until a feature needs
 * them.
 */
data class UserProfile(
    val id: String,
    val displayName: String?,
)
