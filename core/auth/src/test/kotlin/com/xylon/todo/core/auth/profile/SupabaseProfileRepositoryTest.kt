@file:OptIn(kotlin.time.ExperimentalTime::class)

package com.xylon.todo.core.auth.profile

import com.xylon.todo.core.auth.client.SupabaseClientProvider
import com.xylon.todo.core.auth.crypto.AesGcmSessionCipher
import com.xylon.todo.core.auth.logging.LogSink
import com.xylon.todo.core.auth.logging.RedactingLoggingProcessor
import com.xylon.todo.core.auth.session.EncryptedSessionStore
import com.xylon.todo.core.auth.session.KeystoreSessionManager
import com.xylon.todo.core.auth.session.createDataStore
import com.xylon.todo.core.auth.testing.TestKeyProvider
import com.xylon.todo.core.common.AppError
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.FlowType
import io.github.jan.supabase.auth.MemoryCodeVerifierCache
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.logging.LogLevel
import io.github.jan.supabase.postgrest.Postgrest
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.io.File
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SupabaseProfileRepositoryTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private lateinit var sessionManager: KeystoreSessionManager

    @Before
    fun createSessionManager() {
        sessionManager = KeystoreSessionManager(
            EncryptedSessionStore(
                dataStore = createDataStore(File(temporaryFolder.newFolder(), "session.preferences_pb")),
                cipher = AesGcmSessionCipher(TestKeyProvider()),
            ),
        )
    }

    @Test
    fun `requests only the columns the app uses and decodes the row`() = runBlocking {
        val engine = profileEngine("""[{"id":"$USER_ID","display_name":"Ada"}]""")
        val client = signedInClient(engine)

        val result = SupabaseProfileRepository(SupabaseClientProvider(client)).profile(USER_ID)

        assertEquals(UserProfile(id = USER_ID, displayName = "Ada"), result.getOrNull())
        val request = engine.requestHistory.last()
        assertEquals("/rest/v1/profiles", request.url.encodedPath)
        assertEquals(HttpMethod.Get, request.method)
        assertEquals("id,display_name", request.url.parameters["select"])
        assertEquals("eq.$USER_ID", request.url.parameters["id"])
    }

    @Test
    fun `a missing row is null rather than an error`() = runBlocking {
        val client = signedInClient(profileEngine("[]"))

        val result = SupabaseProfileRepository(SupabaseClientProvider(client)).profile(USER_ID)

        assertTrue(result.isSuccess)
        assertNull(result.getOrNull())
    }

    @Test
    fun `a blank stored name decodes as null`() = runBlocking {
        val client = signedInClient(profileEngine("""[{"id":"$USER_ID","display_name":"  "}]"""))

        val result = SupabaseProfileRepository(SupabaseClientProvider(client)).profile(USER_ID)

        assertEquals(UserProfile(id = USER_ID, displayName = null), result.getOrNull())
    }

    @Test
    fun `maps a policy rejection to forbidden`() = runBlocking {
        val client = signedInClient(
            profileEngine("""{"message":"permission denied for table profiles"}""", HttpStatusCode.Forbidden),
        )

        val result = SupabaseProfileRepository(SupabaseClientProvider(client)).profile(USER_ID)

        assertEquals(AppError.Forbidden, result.errorOrNull())
    }

    @Test
    fun `maps a server failure without exposing its message`() = runBlocking {
        val client = signedInClient(
            profileEngine(
                """{"message":"duplicate key value violates unique constraint profiles_pkey"}""",
                HttpStatusCode.InternalServerError,
            ),
        )

        val result = SupabaseProfileRepository(SupabaseClientProvider(client)).profile(USER_ID)

        assertEquals(AppError.Server(500), result.errorOrNull())
    }

    @Test
    fun `without a session the request fails locally as unauthorized`() = runBlocking {
        val engine = profileEngine("""[{"id":"$USER_ID","display_name":"Ada"}]""")
        val client = client(engine, sessionManager)

        val result = SupabaseProfileRepository(SupabaseClientProvider(client)).profile(USER_ID)

        assertEquals(AppError.Unauthorized, result.errorOrNull())
        assertTrue(
            "no HTTP request may be sent without a session",
            engine.requestHistory.isEmpty(),
        )
    }

    @Test
    fun `an expired session is unauthorized and never reaches the network`() = runBlocking {
        val engine = MockEngine { request ->
            if (request.url.encodedPath.endsWith("/token")) {
                // Sign-in succeeds, the later forced refresh does not.
                if (engineTokenCalls++ == 0) {
                    respondJson(SESSION_JSON, HttpStatusCode.OK)
                } else {
                    respondJson("""{"error_code":"refresh_token_not_found"}""", HttpStatusCode.BadRequest)
                }
            } else {
                respondJson("[]", HttpStatusCode.OK)
            }
        }
        val client = client(engine, sessionManager)
        signIn(client)
        // Replace the in-memory session with an expired one: the next request must refresh first,
        // and that refresh fails here, so no request may reach PostgREST.
        client.auth.importSession(
            sessionManager.loadSession()!!.copy(
                expiresIn = 0,
                expiresAt = kotlin.time.Clock.System.now() - 60.seconds,
            ),
            autoRefresh = false,
        )

        val result = SupabaseProfileRepository(SupabaseClientProvider(client)).profile(USER_ID)

        assertEquals(AppError.Unauthorized, result.errorOrNull())
        assertTrue(
            "an expired session must never be sent as an anonymous request",
            engine.requestHistory.none { it.url.encodedPath.contains("/rest/v1/profiles") },
        )
    }

    private var engineTokenCalls = 0

    private suspend fun signIn(client: SupabaseClient) {
        client.auth.signInWith(Email) {
            email = "ada@example.com"
            password = "correct horse battery staple"
        }
    }

    private suspend fun signedInClient(engine: MockEngine): SupabaseClient =
        client(engine, sessionManager).also { signIn(it) }

    private fun profileEngine(
        body: String,
        status: HttpStatusCode = HttpStatusCode.OK,
    ): MockEngine = MockEngine { request ->
        if (request.url.encodedPath.endsWith("/token")) {
            respondJson(SESSION_JSON, HttpStatusCode.OK)
        } else {
            respondJson(body, status)
        }
    }

    private fun client(engine: MockEngine, sessionManager: SessionManager): SupabaseClient = createSupabaseClient(
        supabaseUrl = "https://test.supabase.co",
        supabaseKey = "eyJhbGciOiJIUzI1NiJ9.eyJyb2xlIjoiYW5vbiJ9.c2lnbmF0dXJlLXNlZ21lbnQ",
    ) {
        httpEngine = engine
        defaultLogLevel = LogLevel.NONE
        defaultLoggingFactory = { level -> RedactingLoggingProcessor(level, LogSink { _, _, _, _ -> }) }
        install(Auth) {
            // Local parameter, not the outer property: the lambda's receiver shadows it.
            this.sessionManager = sessionManager
            alwaysAutoRefresh = true
            flowType = FlowType.IMPLICIT
            codeVerifierCache = MemoryCodeVerifierCache()
        }
        install(Postgrest) {
            requireValidSession = true
        }
    }

    private fun MockRequestHandleScope.respondJson(body: String, status: HttpStatusCode) =
        respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))

    private companion object {
        const val USER_ID = "11111111-1111-1111-1111-111111111111"
        val SESSION_JSON = """
            {
              "access_token": "access-1",
              "token_type": "bearer",
              "expires_in": 3600,
              "refresh_token": "refresh-1",
              "user": {
                "id": "$USER_ID",
                "aud": "authenticated",
                "email": "ada@example.com",
                "app_metadata": {"provider": "email"},
                "user_metadata": {"display_name": "Ada"}
              }
            }
        """.trimIndent()
    }
}
