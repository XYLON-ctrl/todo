# Phase 1 — Authentication

Approved scope for Phase 1. Implementation proceeds slice by slice; each slice is verified
before the next one starts.

## Scope

In: email + password registration, login, logout, Supabase Auth integration, Keystore-backed
session persistence, authentication state management, loading/error/success states,
authentication UI, input validation, tests.

Out: password reset (Phase 1.5), OAuth providers, magic links/OTP, MFA, biometric app lock,
multi-account switching, deep-link confirmation handling.

## Decisions

| Topic | Decision |
| --- | --- |
| Email confirmation | ON. Registration ends in a "check your inbox" state with a rate-limited resend. |
| Password reset | Deferred to Phase 1.5 (needs deep links and `PASSWORD_RECOVERY` handling). |
| Display name | Optional registration field, stored in `profiles.display_name`. |
| Supabase environment | Development project first. The app must run with fake repositories while credentials are absent. |
| Encryption at rest | No SQLCipher in v1. Room stays unencrypted in the app sandbox; the refresh token is protected by the Android Keystore. |
| Password limit | bcrypt's 72-**byte** UTF-8 limit, not 72 characters. |
| Secure flow | Email/password only, so no redirect handling exists yet; PKCE is enabled the moment a flow needs redirects (`FlowType.PKCE` + scheme/host). |
| `FLAG_SECURE` | Not applied globally. Scoped to authentication screens only. |

## Architecture

```
core:auth (Android library, Hilt)
    SupabaseConfig / SupabaseEnvironment   credentials + unconfigured fallback
    SupabaseClientFactory                  single client, Auth plugin installed
    RedactingLoggingProcessor              strips tokens, emails, secrets from SDK logs
    SessionManager (Keystore, Slice 2)     encrypted refresh-token storage
    AuthRepository (Slice 2)               SessionStatus -> AuthState, error mapping
        ▲
     :app                                  AuthGate, screens, ViewModels, DI wiring
```

- `core:auth` never reads `BuildConfig`; the app supplies credentials through Hilt, so the
  module stays testable and reusable.
- The raw `SupabaseClient` does not leak to `:app`. `:app` consumes an `AuthRepository`
  interface, which keeps feature code free of SDK types.
- `AuthState` (`Initializing`, `Unauthenticated`, `Authenticated`, `SessionExpired`) is derived
  from the SDK's `sessionStatus` flow and is the single source of truth for navigation.

## Security requirements

1. Access token in memory only; refresh token encrypted with an AES-256-GCM key in the Android
   Keystore. No plaintext token in `SharedPreferences` or `DataStore`.
2. Corrupted ciphertext, a missing key, or `KeyPermanentlyInvalidatedException` must fail
   closed (session dropped, user sent to login).
3. SDK logging passes through a redacting processor; tokens, bearer headers, JSON credential
   fields and email addresses never reach logcat.
4. Neutral error copy: registration does not reveal whether an address exists; login does not
   distinguish unknown address from wrong password.
5. `profiles` writes are limited to user-editable columns; RLS denies everything else.
6. Secrets live in `~/.gradle/gradle.properties`, never in git. The anon key is public by
   design; RLS is the actual boundary.

## Database

- `profiles` table keyed by `auth.users(id)` with `display_name`, `created_at`, `updated_at`.
- RLS enabled; `select`/`update` policies scoped to `id = auth.uid()`.
- Inserts come only from a `security definer` trigger with a fixed `search_path` and fully
  qualified table names. No insert policy for clients.
- Column-level protection: `update` is granted only on `display_name` (and `updated_at` via the
  trigger), so a client cannot rewrite `id` or `created_at`.

## Dependencies (exact versions)

| Artifact | Version | Module |
| --- | --- | --- |
| `io.github.jan-tennert.supabase:auth-kt` | 3.6.0 | `core:auth` |
| `io.ktor:ktor-client-okhttp` | 3.6.3 | `core:auth` |
| `org.jetbrains.kotlinx:kotlinx-serialization-json` | 1.11.0 | `core:auth` |
| `androidx.datastore:datastore-preferences` | 1.3.0 | `core:auth` (Slice 2) |
| `org.jetbrains.kotlinx:kotlinx-coroutines-test` | 1.11.0 | tests |
| `app.cash.turbine:turbine` | 1.2.1 | tests |

SDK version note: 3.7.0 and newer are compiled with Kotlin 2.4 metadata, which KGP 2.2.10
(readable up to 2.3) rejects, so the SDK is pinned to 3.6.0 — the newest release built with
Kotlin 2.3.21. kotlinx-serialization-json follows the same rule (pinned to 1.11.0; 1.12.0+ are
built with Kotlin 2.4). Raising either requires raising Kotlin/KSP, which AGP's built-in Kotlin
gates.

SDK surface confirmed against the 3.6.0 sources: `createSupabaseClient(url, key)`,
`install(Auth)`, `Auth.sessionStatus: StateFlow<SessionStatus>` (`Initializing`,
`Authenticated(session, source)`, `NotAuthenticated(isSignOut)`, `RefreshFailure(cause)`),
`SessionManager` (`saveSession`/`loadSession`/`deleteSession`), `signInWith(Email)`,
`signUpWith(Email)`, `signOut(scope)`, `AuthErrorCode`, and
`SupabaseLoggingProcessor`/`LogLevel` for redacted logging. Default session storage is
`SettingsSessionManager`, which on Android writes to plain `SharedPreferences` — hence the
custom Keystore manager in Slice 2.

## Slices

| # | Scope | Status |
| --- | --- | --- |
| 1 | `core:auth` module, dependencies, client factory, DI, configuration handling, redacted logging | verified, awaiting review |
| 2 | Keystore `SessionManager`, `AuthRepository`, `AuthState` mapping, error mapper, storage tests | not started |
| 3 | Auth UI (login, register, check-email, account), ViewModels, `AuthGate`, type-safe navigation | not started |
| 4 | Supabase project docs, `profiles` migration, README/ARCHITECTURE updates | not started |
| 5 | Hardening: lint on all variants, release build, coverage | not started |

Slice 1 injects a `MemorySessionManager` and `MemoryCodeVerifierCache`, so the SDK never falls
back to its plaintext `SharedPreferences` storage. Slice 2 replaces the session-manager binding
with the Keystore implementation and adds the encryption tests.

## Verification

```bash
./gradlew :core:auth:testDebugUnitTest :app:testDevDebugUnitTest :app:assembleDevDebug :app:lintDevDebug
./gradlew clean test lint :app:assembleProdRelease
```

Instrumented tests are out of scope while the sandbox has no emulator; the live flow
(register → confirm → login → process death → logout) is a manual check against the
development Supabase project.
