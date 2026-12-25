@file:OptIn(kotlin.time.ExperimentalTime::class)

package com.xylon.todo.core.auth.auth

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.xylon.todo.core.auth.client.SupabaseClientProvider
import com.xylon.todo.core.auth.crypto.AesGcmSessionCipher
import com.xylon.todo.core.auth.logging.LogSink
import com.xylon.todo.core.auth.logging.RedactingLoggingProcessor
import com.xylon.todo.core.auth.session.EncryptedSessionStore
import com.xylon.todo.core.auth.session.KeystoreSessionManager
import com.xylon.todo.core.auth.session.createDataStore
import com.xylon.todo.core.auth.session.storedBlob
import com.xylon.todo.core.auth.session.writeCorruptBlob
import com.xylon.todo.core.auth.testing.TestKeyProvider
import com.xylon.todo.core.common.AppError
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.FlowType
import io.github.jan.supabase.auth.MemoryCodeVerifierCache
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.logging.LogLevel
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SupabaseAuthRepositoryTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val keys = TestKeyProvider()
    private val cipher = AesGcmSessionCipher(keys)
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var sessionManager: KeystoreSessionManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Before
    fun setUp() {
        dataStore = createDataStore(File(temporaryFolder.newFolder(), "session.preferences_pb"))
        sessionManager = KeystoreSessionManager(EncryptedSessionStore(dataStore, cipher))
    }

    @Test
    fun `signs in, publishes the user and persists the session`() = runBlocking {
        val engine = happyEngine()
        val repository = repository(engine)

        val result = repository.signIn("ada@example.com", "correct horse battery staple")

        assertTrue(result.isSuccess)
        assertEquals("refresh-1", sessionManager.loadSession().refreshToken)
        val state = withTimeout(5_000) { repository.authState.first { it is AuthState.Authenticated } }
        assertEquals(
            AuthUser(id = USER_ID, email = "ada@example.com", displayName = "Ada"),
            (state as AuthState.Authenticated).user,
        )
    }

    @Test
    fun `maps rejected credentials and persists nothing`() = runBlocking {
        val repository = repository(
            engineFor { request ->
                if (request.url.encodedPath.endsWith("/token")) {
                    respondJson("""{"error_code":"invalid_credentials","msg":"Invalid login credentials"}""", HttpStatusCode.BadRequest)
                } else {
                    respondJson("", HttpStatusCode.NoContent)
                }
            },
        )

        val result = repository.signIn("ada@example.com", "wrong password entirely")

        assertEquals(AppError.Unauthorized, result.errorOrNull())
        assertNull(sessionManager.loadSessionOrNull())
    }

    @Test
    fun `rejects invalid input before any request`() = runBlocking {
        val engine = happyEngine()
        val repository = repository(engine)

        val result = repository.signIn("not-an-email", "correct horse battery staple")

        assertEquals(AppError.Validation(mapOf(AuthFields.EMAIL to AuthErrorKeys.EMAIL_INVALID)), result.errorOrNull())
        assertTrue("no request may be sent", engine.requestHistory.isEmpty())
    }

    @Test
    fun `reports confirmation required when sign-up yields no session`() = runBlocking {
        val repository = repository(
            engineFor { request ->
                when {
                    request.url.encodedPath.endsWith("/signup") -> respondJson(
                        """{"id":"$USER_ID","aud":"authenticated","email":"ada@example.com"}""",
                        HttpStatusCode.OK,
                    )
                    else -> respondJson("", HttpStatusCode.NoContent)
                }
            },
        )

        val result = repository.signUp("ada@example.com", "correct horse battery staple", "Ada")

        assertEquals(SignUpOutcome.CONFIRMATION_REQUIRED, result.getOrNull())
        assertNull(sessionManager.loadSessionOrNull())
    }

    @Test
    fun `forwards the display name as user metadata`() = runBlocking {
        val engine = happyEngine()
        val repository = repository(engine)

        repository.signUp("ada@example.com", "correct horse battery staple", "  Ada Lovelace  ")

        val signUpBody = engine.requestHistory
            .first { it.url.encodedPath.endsWith("/signup") }
            .body as TextContent
        assertTrue(signUpBody.text.contains(""""display_name":"Ada Lovelace""""))
        assertFalse(signUpBody.text.contains("  Ada Lovelace  "))
    }

    @Test
    fun `sign out clears the persisted session`() = runBlocking {
        val repository = repository(happyEngine())
        repository.signIn("ada@example.com", "correct horse battery staple")
        assertNotNull(sessionManager.loadSessionOrNull())

        val result = repository.signOut()

        assertTrue(result.isSuccess)
        assertNull(sessionManager.loadSessionOrNull())
        assertNull(dataStore.storedBlob())
    }

    @Test
    fun `restores the session on a fresh client`() = runBlocking {
        repository(happyEngine()).signIn("ada@example.com", "correct horse battery staple")

        // New process: new client, new manager, same persisted ciphertext and Keystore key.
        val restoredManager = KeystoreSessionManager(EncryptedSessionStore(dataStore, cipher))
        val restoredClient = client(happyEngine(), restoredManager)
        val restored = restoredClient.auth.loadFromStorage(autoRefresh = false)

        assertTrue("a stored session must be imported", restored)
        val status = restoredClient.auth.sessionStatus.value
        assertTrue("restored status was $status", status is SessionStatus.Authenticated)
        assertEquals("ada@example.com", restoredClient.auth.currentUserOrNull()?.email)
    }

    @Test
    fun `a corrupt stored session is never trusted`() = runBlocking {
        dataStore.writeCorruptBlob()
        val client = client(happyEngine(), sessionManager)

        val restored = client.auth.loadFromStorage(autoRefresh = false)

        assertFalse("corrupt data must not produce a session", restored)
        assertNull(client.auth.currentSessionOrNull())
        assertNull(sessionManager.loadSessionOrNull())
        assertNull(dataStore.storedBlob())
    }

    private fun repository(engine: MockEngine): SupabaseAuthRepository = SupabaseAuthRepository(
        clientProvider = SupabaseClientProvider(client(engine, sessionManager)),
        sessionManager = sessionManager,
        scope = scope,
    )

    private fun client(engine: MockEngine, sessionManager: SessionManager): SupabaseClient = createSupabaseClient(
        supabaseUrl = "https://test.supabase.co",
        supabaseKey = "eyJhbGciOiJIUzI1NiJ9.eyJyb2xlIjoiYW5vbiJ9.c2lnbmF0dXJlLXNlZ21lbnQ",
    ) {
        httpEngine = engine
        defaultLogLevel = LogLevel.NONE
        defaultLoggingFactory = { level -> RedactingLoggingProcessor(level, LogSink { _, _, _, _ -> }) }
        install(Auth) {
            this.sessionManager = sessionManager
            alwaysAutoRefresh = false
            flowType = FlowType.IMPLICIT
            codeVerifierCache = MemoryCodeVerifierCache()
        }
    }

    private fun happyEngine(): MockEngine = engineFor { request ->
        when {
            request.url.encodedPath.endsWith("/token") -> respondJson(SESSION_JSON, HttpStatusCode.OK)
            request.url.encodedPath.endsWith("/signup") -> respondJson(
                """{"id":"$USER_ID","aud":"authenticated","email":"ada@example.com"}""",
                HttpStatusCode.OK,
            )
            else -> respondJson("", HttpStatusCode.NoContent)
        }
    }

    private fun engineFor(handler: MockRequestHandler): MockEngine = MockEngine(handler)

    private fun MockRequestHandleScope.respondJson(
        body: String,
        status: HttpStatusCode,
    ) = respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))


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
