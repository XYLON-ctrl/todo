package com.xylon.todo.navigation

import kotlinx.serialization.Serializable

/**
 * Type-safe navigation routes. They carry no secrets: the confirmation screen receives the email
 * so it can show where the mail went, and nothing else crosses a destination boundary.
 */
@Serializable
data object LoginRoute

@Serializable
data object RegisterRoute

@Serializable
data class CheckEmailRoute(val email: String)

@Serializable
data object AccountRoute

/** Reachable only from debug builds; see `AppNavHost`. */
@Serializable
data object DesignSystemRoute
