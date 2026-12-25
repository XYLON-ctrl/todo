package com.xylon.todo.core.auth.profile

import com.xylon.todo.core.common.AppError
import com.xylon.todo.core.common.TodoResult

/**
 * Used when the build has no Supabase credentials. Like `UnconfiguredAuthRepository` it fails
 * closed, so a misconfigured build can never present an empty profile as if it were real data.
 */
class UnconfiguredProfileRepository : ProfileRepository {

    override suspend fun profile(userId: String): TodoResult<UserProfile?> =
        TodoResult.Failure(AppError.Unknown)
}
