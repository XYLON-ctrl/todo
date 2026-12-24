package com.xylon.todo.core.common

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Single place where infrastructure exceptions become domain errors. Phase 3+ extends this
 * with HTTP status and serialization failures from the Supabase client.
 */
object ErrorMapper {
    fun map(throwable: Throwable): AppError = when (throwable) {
        is SocketTimeoutException -> AppError.Network
        is UnknownHostException -> AppError.Network
        is IOException -> AppError.Network
        is IllegalArgumentException -> AppError.Validation()
        is UnsupportedOperationException -> AppError.Unknown
        else -> AppError.Unknown
    }

    fun mapHttpStatus(status: Int): AppError = when (status) {
        401 -> AppError.Unauthorized
        403 -> AppError.Forbidden
        404 -> AppError.NotFound
        409 -> AppError.Conflict
        422 -> AppError.Validation()
        in 500..599 -> AppError.Server(status)
        else -> AppError.Server(status)
    }
}
