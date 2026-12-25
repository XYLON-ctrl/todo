package com.xylon.todo.core.auth.profile

import com.xylon.todo.core.common.TodoResult

/**
 * Reads the caller's own profile row. Row-level security on the server restricts the result to
 * that row, so passing another user's id yields nothing rather than their data.
 *
 * `Success(null)` means "no row", which is not an error: the caller falls back to the display
 * name in the session metadata.
 */
interface ProfileRepository {

    suspend fun profile(userId: String): TodoResult<UserProfile?>
}
