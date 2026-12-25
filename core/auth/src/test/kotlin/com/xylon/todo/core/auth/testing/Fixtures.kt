@file:OptIn(kotlin.time.ExperimentalTime::class)

package com.xylon.todo.core.auth.testing

import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.auth.user.UserSession
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun testUserInfo(
    id: String = "11111111-1111-1111-1111-111111111111",
    email: String? = "ada@example.com",
    displayName: String? = "Ada",
): UserInfo = UserInfo(
    id = id,
    aud = "authenticated",
    email = email,
    appMetadata = buildJsonObject { put("provider", "email") },
    userMetadata = displayName?.let { buildJsonObject { put("display_name", it) } },
)

internal fun testSession(
    accessToken: String = "access-token-value",
    refreshToken: String = "refresh-token-value",
): UserSession = UserSession(
    accessToken = accessToken,
    refreshToken = refreshToken,
    expiresIn = 3600,
    tokenType = "bearer",
    user = testUserInfo(),
)
