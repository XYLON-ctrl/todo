package com.xylon.todo.core.auth.profile

import com.xylon.todo.core.auth.client.SupabaseClientProvider
import com.xylon.todo.core.auth.error.SupabaseErrorMapper
import com.xylon.todo.core.common.TodoResult
import com.xylon.todo.core.common.todoRunCatching
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Reads profiles over PostgREST. Only the two columns the app uses are requested, so a schema
 * change elsewhere cannot break decoding.
 */
class SupabaseProfileRepository(
    private val clientProvider: SupabaseClientProvider,
) : ProfileRepository {

    override suspend fun profile(userId: String): TodoResult<UserProfile?> =
        todoRunCatching(SupabaseErrorMapper::map) {
            clientProvider.requireClient()
                .postgrest
                .from(PROFILES_TABLE)
                .select(Columns.list("id", "display_name")) {
                    filter { eq("id", userId) }
                }
                .decodeSingleOrNull<ProfileRow>()
                ?.toDomain()
        }

    private companion object {
        const val PROFILES_TABLE = "profiles"
    }
}

@Serializable
private data class ProfileRow(
    val id: String,
    @SerialName("display_name") val displayName: String? = null,
)

private fun ProfileRow.toDomain() = UserProfile(
    id = id,
    displayName = displayName?.takeIf { it.isNotBlank() },
)
