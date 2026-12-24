package com.xylon.todo.core.common

/** A result type that never throws across layer boundaries. */
sealed interface TodoResult<out T> {
    data class Success<out T>(val data: T) : TodoResult<T>
    data class Failure(val error: AppError) : TodoResult<Nothing>

    val isSuccess: Boolean get() = this is Success

    fun getOrNull(): T? = (this as? Success)?.data

    fun errorOrNull(): AppError? = (this as? Failure)?.error

    fun <R> map(transform: (T) -> R): TodoResult<R> = when (this) {
        is Success -> Success(transform(data))
        is Failure -> this
    }

    fun onSuccess(action: (T) -> Unit): TodoResult<T> {
        if (this is Success) action(data)
        return this
    }

    fun onFailure(action: (AppError) -> Unit): TodoResult<T> {
        if (this is Failure) action(error)
        return this
    }
}

/**
 * Runs [block], converting any failure into [TodoResult.Failure] using [mapThrowable].
 * CancellationException is rethrown so structured concurrency keeps working.
 */
inline fun <T> todoRunCatching(
    mapThrowable: (Throwable) -> AppError = ErrorMapper::map,
    block: () -> T,
): TodoResult<T> = try {
    TodoResult.Success(block())
} catch (cancellation: kotlinx.coroutines.CancellationException) {
    throw cancellation
} catch (throwable: Throwable) {
    TodoResult.Failure(mapThrowable(throwable))
}
