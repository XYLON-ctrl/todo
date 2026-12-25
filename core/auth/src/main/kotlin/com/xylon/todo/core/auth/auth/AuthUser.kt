package com.xylon.todo.core.auth.auth

/** The signed-in user, reduced to what the UI needs. Never contains tokens. */
data class AuthUser(
    val id: String,
    val email: String?,
    val displayName: String?,
)
