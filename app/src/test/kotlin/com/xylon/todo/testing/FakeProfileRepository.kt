package com.xylon.todo.testing

import com.xylon.todo.core.auth.profile.ProfileRepository
import com.xylon.todo.core.auth.profile.UserProfile
import com.xylon.todo.core.common.AppError
import com.xylon.todo.core.common.TodoResult

/**
 * Test double for [ProfileRepository]. Like the other fakes it lives in test sources only, so no
 * build can ship a fake profile.
 */
class FakeProfileRepository(
    var result: TodoResult<UserProfile?> = TodoResult.Success(null),
) : ProfileRepository {

    var calls: Int = 0
        private set
    var lastUserId: String? = null
        private set

    override suspend fun profile(userId: String): TodoResult<UserProfile?> {
        calls++
        lastUserId = userId
        return result
    }

    fun fail(error: AppError = AppError.Network) {
        result = TodoResult.Failure(error)
    }
}
