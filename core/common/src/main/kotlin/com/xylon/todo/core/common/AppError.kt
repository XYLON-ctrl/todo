package com.xylon.todo.core.common

/**
 * Domain-level failure taxonomy. UI layers map these to localized strings; nothing here
 * carries a user-facing message, and nothing exposes server internals or stack traces.
 */
sealed class AppError(
    val retryable: Boolean,
) {
    /** The device could not reach the network, or the request timed out. */
    data object Network : AppError(retryable = true)

    /** Authentication is missing, expired, or was revoked. */
    data object Unauthorized : AppError(retryable = false)

    /** Authenticated, but not allowed to perform this action. */
    data object Forbidden : AppError(retryable = false)

    data object NotFound : AppError(retryable = true)

    /** Optimistic-concurrency conflict: the record changed elsewhere. */
    data object Conflict : AppError(retryable = true)

    /** Input rejected before or at the boundary. */
    data class Validation(
        val fieldErrors: Map<String, String> = emptyMap(),
    ) : AppError(retryable = false)

    /** Remote failure we could not classify. */
    data class Server(
        val statusCode: Int? = null,
    ) : AppError(retryable = true)

    /** Local persistence failure (disk full, corruption). */
    data object Local : AppError(retryable = true)

    data object Unknown : AppError(retryable = true)
}
