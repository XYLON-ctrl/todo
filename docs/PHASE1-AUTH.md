# Phase 1 — Authentication

Approved scope for Phase 1. Implementation proceeds slice by slice; each slice is verified
before the next one starts.

## Scope

In: email + password registration, login, logout, Supabase Auth integration, Keystore-backed
session persistence, authentication state management, loading/error/success states,
authentication UI, input validation, tests.

Out: password reset (Phase 1.5), resend confirmation email (Phase 1.5), OAuth providers, magic
links/OTP, MFA, biometric app lock, multi-account switching, deep-link confirmation handling.

## Decisions

| Topic | Decision |
| --- | --- |
| Email confirmation | ON. Registration ends in a "check your inbox" screen showing the address the mail went to. Resending the confirmation is **not implemented** — deferred to Phase 1.5, since a resend call is only useful with server-side rate limiting. |
| Password reset | Deferred to Phase 1.5 (needs deep links and `PASSWORD_RECOVERY` handling). |
| Display name | Optional registration field, stored in `profiles.display_name`. |
| Supabase environment | Development project first. The app must run with fake repositories while credentials are absent. |
| Encryption at rest | No SQLCipher in v1. Room stays unencrypted in the app sandbox; the refresh token is protected by the Android Keystore. |
| Password limit | bcrypt's 72-**byte** UTF-8 limit, not 72 characters. |
| Secure flow | Email/password only, so no redirect handling exists yet; PKCE is enabled the moment a flow needs redirects (`FlowType.PKCE` + scheme/host). |
| `FLAG_SECURE` | **Not implemented.** No window flags are set anywhere in the app: the single `MainActivity` calls `enableEdgeToEdge()` and nothing else, so screenshots and screen recording are allowed on every screen, auth screens included. Blocking capture on auth screens is an open item, not current behaviour. |

## Architecture

```
core:auth (Android library, Hilt)
    SupabaseConfig / SupabaseEnvironment   credentials + unconfigured fallback
    SupabaseClientFactory                  single client, Auth plugin installed
    RedactingLoggingProcessor              strips tokens, emails, secrets from SDK logs
    session/KeystoreSessionManager         SessionManager over encrypted storage
    session/EncryptedSessionStore          AES-GCM blob in DataStore, fail-closed reads
    crypto/AesGcmSessionCipher             AES-256-GCM, fresh IV per write
    crypto/AndroidKeystoreSessionKeyProvider  non-exportable AES key
    auth/AuthRepository                    SessionStatus -> AuthState, sign in/up/out
    auth/CredentialsValidator              email/password/metadata rules (bcrypt 72 bytes)
    error/SupabaseErrorMapper              SDK + transport failures -> AppError
        ▲
     :app                                  AuthGate, screens, ViewModels, DI wiring
```

- `core:auth` never reads `BuildConfig`; the app supplies credentials through Hilt, so the
  module stays testable and reusable.
- The raw `SupabaseClient` does not leak to `:app`. `:app` consumes an `AuthRepository`
  interface, which keeps feature code free of SDK types.
- `AuthState` (`Initializing`, `Unauthenticated`, `Authenticated`, `SessionExpired`) is derived
  from the SDK's `sessionStatus` flow and is the single source of truth for navigation.

## Session storage

One preference (`session_blob`) holds `v1.<base64 iv>.<base64 ciphertext>`, written in a single
DataStore `edit`, so a reader can never pair one session's IV with another's ciphertext.

Failure handling is deliberately asymmetric: data that can never become readable again is
destroyed, data that is only unreachable right now is kept. Destroying a valid session because
the disk hiccuped would sign the user out for no reason; keeping provably dead data would repeat
the same failure on every launch.

| Situation | Kind | Behaviour |
| --- | --- | --- |
| No blob | absent | `NoStoredSessionException` / null, nothing purged |
| Bad version, bad base64, wrong part count | dead | purge, signed out |
| Authentication tag mismatch, truncated tag, bad IV length | dead (`Integrity`) | purge, signed out |
| Key deleted, invalidated or unrecoverable | dead (`KeyInvalid`) | key dropped, purge, signed out |
| Decrypts, but the plaintext is not a `UserSession` | dead | purge, signed out |
| DataStore read or write fails (`IOException`) | transient | `SessionStorageException`, ciphertext kept |
| Keystore busy, locked or provider missing | transient (`Unavailable`) | `SessionStorageException`, key and ciphertext kept |
| Coroutine cancelled mid-operation | cancellation | `CancellationException` rethrown, nothing purged |
| DataStore file corrupt | dead (structural) | `ReplaceFileCorruptionHandler` → empty preferences → signed out |

A transient failure surfaces as "signed out for this launch": `loadSessionOrNull` returns null
while the ciphertext stays on disk, so the next launch restores the session once the disk or the
keystore cooperates. `loadSessionOrNull` is overridden because the SDK default catches every
`Exception`, which on the JVM includes `CancellationException`.

The key is deliberately not deleted on a normal logout: the ciphertext is gone, so the key has
nothing to decrypt, and keeping it avoids racing an in-flight token refresh.

`KeystoreSessionManager` serialises every operation behind a `Mutex`. Without it a refresh
landing after a logout could write the old session back.

### Keystore backing and StrongBox

The session key requests nothing optional: no `setIsStrongBoxBacked`, no
`setUserAuthenticationRequired`, no attestation. StrongBox is separate hardware that most devices
do not have and requesting it makes key generation fail there; without the flag the platform uses
a TEE-backed key where one exists and software-backed Keystore otherwise, so one code path runs
on every device from API 26 up. Not requiring user authentication keeps the session restorable
before the first unlock after a reboot.

The key spec (AES-256, GCM, no padding, randomised IVs required, no StrongBox, no user auth) is
asserted in `AndroidKeystoreSessionKeyProviderTest`. The JVM has no `AndroidKeyStore` provider,
so key material itself is covered with a JCE-backed fake; the real keystore needs an
instrumented test on a device.

## Security requirements

1. Access token in memory only; refresh token encrypted with an AES-256-GCM key in the Android
   Keystore. No plaintext token in `SharedPreferences` or `DataStore`.
2. Corrupted ciphertext, a missing key, or `KeyPermanentlyInvalidatedException` must fail
   closed (session dropped, user sent to login).
3. SDK logging passes through a redacting processor; tokens, bearer headers, JSON credential
   fields and email addresses never reach logcat.
4. Neutral error copy: registration does not reveal whether an address exists; login does not
   distinguish unknown address from wrong password.
5. `profiles` writes are limited to user-editable columns; RLS denies everything else, and
   `PUBLIC`/`anon` hold no privilege at all (Supabase grants new tables through `PUBLIC` too, so
   revoking only `anon`/`authenticated` would not be enough).
6. The `SECURITY DEFINER` definer must own `public.profiles`: only ownership, not
   superuser-ness, justifies bypassing that table's RLS. The migration and the deployment
   checklist both assert it.
7. Secrets live in `~/.gradle/gradle.properties`, never in git. The anon key is public by
   design; RLS is the actual boundary.

## Database

Implemented by `supabase/migrations/20261224120000_create_profiles.sql`; deployment, ownership
checks and rollback notes are in `docs/SUPABASE-SETUP.md`.

- `profiles` keyed by `auth.users(id)` with `on delete cascade`, `display_name`, `created_at`,
  `updated_at`. `display_name` is `NULL` or 1–60 characters: blank input is stored as `NULL`,
  never as an empty string, so "no name" has exactly one representation.
- `display_name_from_metadata(jsonb)` is the single normalization rule (JSON string only,
  control characters removed, trimmed, capped at 60, empty → `NULL`). The signup trigger and
  the backfill both call it, so the two paths cannot drift.
- Inserts come only from `handle_new_user()`, a `security definer` trigger with `search_path =
  ''` and fully qualified names. It has **no** exception handler: profile creation is atomic
  with the `auth.users` insert, a failure aborts the signup, and the client can retry the same
  address because no user row was left behind.
- Ownership: the definer must own `public.profiles` (owners bypass that table's RLS unless it
  is forced), `FORCE ROW LEVEL SECURITY` must be off, and the owner must not be an API role.
  The migration raises an exception instead of assuming the deploying role is `postgres`.
- Privileges: `revoke all` from `PUBLIC`, `anon` and `authenticated`, then `select` plus
  column-level `update (display_name)` to `authenticated`. No `INSERT`/`DELETE` grant and no
  policy for either: rows are created by the trigger and removed by the cascade.
- RLS: `select` and `update` policies scoped to `(select auth.uid()) = id`, with `with check` on
  update so a row cannot be reassigned. `updated_at` is written only by the trigger.
- Functions are revoked from the API roles so PostgREST does not expose them as RPC endpoints.

### Slice 4 test inventory

| Suite | Where | Covers |
| --- | --- | --- |
| `profiles_rls_test.sql` (71 assertions) | database (`supabase test db`) | ownership and definer equality, empty `search_path`, trigger atomicity (a forced profile failure aborts the `auth.users` insert and leaves no rows), normalization of trimmed/blank/control-character/over-long/non-string/absent metadata, trigger output identical to `display_name_from_metadata`, the `SECURITY DEFINER` boundary exercised with an insert initiated by `supabase_auth_admin` (role switch, no privileges on `profiles`, success path, and failure path leaving neither row), `PUBLIC` and `anon` privileges, `authenticated` column-level update only, policies (select + update, no insert/delete), cross-user isolation, `updated_at` maintenance, cascade delete |
| `SupabaseProfileRepositoryTest` (7) | `:core:auth` | request shape (`select=id,display_name`, `id=eq.<uuid>`), row decoding, no row → `Success(null)`, blank name → `null`, 403 → `Forbidden`, 500 → `Server` without the message, no session → `Unauthorized` with no HTTP request, expired session → `Unauthorized` with no HTTP request |
| `SupabaseErrorMapperTest` (+1) | `:core:auth` | `SessionRequiredException`/`TokenExpiredException` → `Unauthorized` (they are plain `Exception`s, so without a branch they fell through to `Unknown`) |
| `AccountViewModelTest` (5) | `:app` | profile name loaded for the signed-in user, missing row and failed load leave the metadata fallback intact, signed-out state never queries the table, one load per user across session emissions |
| `AccountScreenTest` (+4) | `:app` | profile name wins over metadata, metadata fallback, email fallback, avatar initial from the profile name |
| `supabase/tests/static/check_migration.sh` | script | supplementary text checks: revokes present, `INSERT`/`DELETE` absent, deterministic DDL, one normalization path, the approved pgTAP cases still exist |

`test lint` at the end of this slice: 320 JVM/Robolectric tests, 0 failures; lint clean apart
from pre-existing dependency-version warnings.

### Slice 4 database verification

Three kinds of run exist for this suite. They are not interchangeable, and only the second one is
the gate.

**1. Custom PostgreSQL harness (first signal, pre-Docker).** PostgreSQL 17.12 binaries, a stand-in
for the Supabase objects (`auth.users`, `auth.uid()`, the API roles, a non-superuser `postgres`
owner) and pgTAP's `plan`/`is`/`ok`/`throws_ok`/`finish` replaced by local shims.

- migration applies cleanly as a non-superuser `postgres`, including the ownership assertion;
- all 62 assertions of that revision passed;
- six deliberate regressions were caught (INSERT grant, permissive select policy, forced RLS,
  dropped `updated_at` trigger, table-wide UPDATE grant, EXECUTE on the normalization function);
- the backfill created one normalized profile per pre-existing user, identical to the shared
  function's output.

The harness is not a committed artifact, and the current 71-assertion file has not been re-run
under it; the two defects it could not catch are listed under (2).

**2. Real pgTAP on a local Supabase stack (the gate).** `supabase start` / `supabase db reset` /
`supabase test db`, with Docker available, on 2026-12-25:

| Item | Value |
| --- | --- |
| Supabase CLI | 3.8.0 |
| Database image | `public.ecr.aws/supabase/postgres:17.12.0.012` (PostgreSQL 17.12) |
| Auth / REST | GoTrue v2.200.0, PostgREST v16.8 |
| Result | **71/71 assertions pass**, `Result: PASS` |
| Static checks | `static migration checks: OK` |

Prerequisite that is easy to miss: the pgTAP runner connects as `postgres`, which on a Supabase
stack is **not** a member of `supabase_auth_admin`, so section 6 cannot switch role until the local
stack grants membership (`docker exec supabase_db_todo psql -U supabase_admin -d postgres -c
"grant supabase_auth_admin to postgres;"`). `supabase db reset` drops that grant again. The suite
fails loudly — assertion 28 then `permission denied to set role` — rather than skipping, and
`docs/SUPABASE-SETUP.md` §3c documents the workflow.

That run found two real defects in the suite, both fixed:

- `grant execute on all functions in schema extensions to public` fails on a Supabase stack: the
  `extensions` schema also holds platform functions owned by `supabase_admin`, which `postgres`
  may not grant on. Replaced by a loop that grants only on functions the session owns; pgTAP's
  own functions are executable by `PUBLIC` by PostgreSQL default.
- `throws_ok(sql, '23514', 'description')` is `(sql, errcode, **errmsg**)` in real pgTAP, so every
  description was being matched as a regular expression against the error message. All eleven
  calls now pass the description as the fourth argument with an explicit `NULL` for `errmsg`.

Mutation checks against the same stack confirm the new section is not vacuous: making
`handle_new_user()` swallow profile failures for the `supabase_auth_admin` path fails assertions
34–35, and making the trigger skip the insert for that path fails 33–35.

**3. Hosted project.** Not performed: there are no project credentials in this environment, and
pgTAP is not installed on hosted Supabase instances, so `supabase test db --remote` cannot stand
in for the local run. Deploying with `supabase link` + `supabase db push` and re-running the
queries in `docs/SUPABASE-SETUP.md` §3b remains the last unchecked step, and it tests the platform
(pgbouncer, PostgREST, GoTrue), not the SQL.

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
| 2 | Keystore `SessionManager`, `AuthRepository`, `AuthState` mapping, error mapper, storage tests | reviewed, merged |
| 3 | Auth UI (login, register, check-email, account), ViewModels, `AuthGate`, type-safe navigation | reviewed, merged |
| 4 | `profiles` migration + RLS + ownership assertion, Postgrest read path, account screen uses the stored name, docs | implemented, awaiting review |
| 5 | Hardening: lint on all variants, release build, coverage | not started |

Slice 1 injected a `MemorySessionManager`; Slice 2 replaced that binding with
`KeystoreSessionManager`, so the SDK still never falls back to its plaintext
`SharedPreferences` storage, and the refresh token now survives process death.

### Slice 2 test inventory (`:core:auth:testDebugUnitTest`, 110 tests)

| Suite | Covers |
| --- | --- |
| `AesGcmSessionCipherTest` (13) | roundtrip, fresh IVs, no plaintext in ciphertext, corrupted ciphertext, truncated tag, swapped IV, wrong-length IV, foreign key, invalidated key (key dropped), busy keystore and missing provider (key kept, `Unavailable` not `Integrity`) |
| `EncryptedSessionStoreTest` (16) | roundtrip, ciphertext-only on disk, missing blob, clear, invalid base64, wrong version, truncated blob, tampered ciphertext, foreign key, restore from copied bytes, decryptable-but-not-a-session payload purged, unreadable disk keeps the record, failed write keeps the previous record, busy keystore keeps record and key, missing provider keeps the record, cancellation purges nothing |
| `KeystoreSessionManagerTest` (12) | save/load, dedicated "nothing stored" exception, logout cleanup, restore after restart, invalidated key purges, 24 concurrent saves, save-vs-logout race, concurrent reads/writes, disk failure keeps the session, failed refresh keeps the old session, cancellation is not reported as "no session" |
| `SupabaseAuthRepositoryTest` (8) | real SDK against a MockEngine: sign-in persists + publishes the user, `invalid_credentials` → `Unauthorized`, invalid input sends no request, sign-up confirmation path, `display_name` metadata, sign-out clears storage, session restore on a fresh client, corrupt blob never trusted |
| `CredentialsValidatorTest` (13) | email shapes, 72-byte UTF-8 ceiling (2-byte and 4-byte characters), 12-character floor, confirmation match, optional display name |
| `AuthStateMapperTest` (7) | initializing, signed out, authenticated, session without user, blank display name, network and server refresh failures |
| `AndroidKeystoreSessionKeyProviderTest` (5) | AES-256/GCM/no-padding/random IV spec, StrongBox never requested, no user-auth requirement, missing platform keystore surfaces as `Unavailable` and keeps a stored session |
| `SupabaseErrorMapperTest` (11) | email_exists, invalid_credentials, email_not_confirmed, weak password, banned/disabled, rate limit, expired sessions, unknown codes by status, transport failures |

Robolectric limitation: the SDK's Android platform setup (`setupPlatform`, deep-link handling)
does not finish in a JVM test, so `awaitInitialization()` never leaves `Initializing` there.
Session import is therefore exercised through the public `loadFromStorage`, which is the same
code path `init()` uses. The device-level flow stays in the manual checklist.

### Slice 3: authentication UI and navigation

| Piece | Where |
| --- | --- |
| Shared auth components | `core:ui` — `AuthScaffold`, `AuthBrandMark`, `TodoPasswordField`, `AuthErrorBanner`, `AuthInfoPanel`, `AuthFooterLink`, `PasswordRequirementHint` |
| Screens (stateless) | `app/feature/auth/{login,register,checkemail,account}` |
| State holders | `LoginUiState`, `RegisterUiState`, `AccountUiState` + their ViewModels |
| Gate | `feature/auth/AuthGate.kt`, `AuthGateViewModel` |
| Navigation | `navigation/AuthNavHost.kt`, `navigation/AppNavHost.kt`, `navigation/Routes.kt` (type-safe, `@Serializable`) |
| Error copy | `feature/auth/AuthMessages.kt` — domain carries keys, `strings.xml` carries prose |

```
AuthState ──┬─ Initializing ──── AuthLoadingScreen
            ├─ Unauthenticated ── AuthNavHost   (Login → Register → CheckEmail)
            ├─ SessionExpired ── AuthNavHost + one-shot snackbar
            └─ Authenticated ─── AppNavHost    (Account; design catalog in debug only)
```

Design decisions worth knowing:

* The gate switches trees by **recomposition**, not by `navigate`. A signed-in user has no login
  destination in any back stack, so back cannot return them to the form.
* Field errors from `CredentialsValidator` are keys, never sentences. `AuthMessages` maps keys to
  resources, and unknown keys fall back to a neutral message, so a server error string can never
  reach the screen.
* Passwords are held in ViewModel memory only. They are never persisted, never written to logs
  (`toString()` on both form states redacts them), and never passed through navigation: the only
  route argument is the email address shown on the confirmation screen. Lifetime differs by
  screen, because the two flows need different things on failure:
  * **Registration** clears both password fields — and their visibility flags — on success.
  * **Login** clears the password on success, and keeps it after a failed attempt so the user can
    retry without retyping.
* Navigation and snackbars are one-shot `Channel` events, so a configuration change cannot
  replay them.
* `AuthViewModels` is a one-line seam over `hiltViewModel()`. Production injects Hilt; tests
  inject the real ViewModels over `FakeAuthRepository`, which lets the actual navigation graph
  run under test without duplicating it.

### Slice 3 test inventory (`:app:testDevDebugUnitTest`, 78 new tests; 80 in the module)

| Suite | Covers |
| --- | --- |
| `LoginViewModelTest` (11) | blank/malformed email, empty password, valid sign-in clears the password, repository validation onto fields, network failure as banner, editing clears errors, duplicate submit collapsed, visibility toggle, `toString` redaction, submit guard |
| `RegisterViewModelTest` (12) | mismatch, short password, 72-byte ceiling, single confirmation event, passwords wiped, immediate sign-in emits nothing, duplicate submit collapsed, email-in-use on the field, 429 as banner, display name forwarding, redaction, one-shot events |
| `LoginScreenTest` (14) | rendering, controlled typing, submit gating, loading disables the form, field and banner errors, masking → reveal, state description, IME next/done, autofill content types, no password in copy |
| `RegisterScreenTest` (11) | all fields, mismatch and length copy using the real limit, submit gating, submitting state, two independent toggles, server error banner, footer link, autofill hints, controlled typing |
| `CheckEmailScreenTest` (4) | shows the address, back action, no recovery affordance yet, no password |
| `AccountScreenTest` (8) | name and email, email fallback + avatar initial, no tokens rendered, sign-out tap, disabled while in flight, debug catalog entry present/absent |
| `AuthNavigationTest` (12) | signed-out landing, login ↔ register, back from register, confirmation → check-email (form replaced), check-email → login, sign-in swaps the tree, back never reveals login, sign-out → login, live session expiry, expired session message, form rebuilt from ViewModel state (rotation), loading state |
| `AuthThemeTest` (5) | dark mode login and register with visible errors, 200% font scale, long error wrapping, scrollability |
| `AuthSmallScreenTest` (1) | 320dp × 480dp: submit reachable by scrolling |

Known gaps, deliberate for this slice:

* No **resend confirmation email** on the check-email screen; it is deferred to Phase 1.5 with
  password reset, and needs a repository call plus server-side rate limiting.
* No password reset link (Phase 1.5, as agreed).
* `FLAG_SECURE` is not applied on any screen, so screenshots and screen recording are not
  blocked (see Decisions).
* Instrumented (device) tests remain out of scope while the sandbox has no emulator.

## Test counts

Read from the JUnit XML that `./gradlew test` writes under `build/test-results/**`, after Slice 4:

| Module | Task | Tests | Classes |
| --- | --- | --- | --- |
| `:app` | `testDevDebugUnitTest` | 89 | 11 |
| `:app` | `testProdDebugUnitTest` | 89 | 11 |
| `:core:auth` | `testDebugUnitTest` | 118 | 12 |
| `:core:common` | `test` | 10 | 2 |
| `:core:model` | `test` | 14 | 2 |
| **Test executions** | | **320** | |

The `:app` suite holds 89 tests: 9 added in Slice 4 (5 `AccountViewModelTest`, 4
`AccountScreenTest` cases) on top of the 80 from Slice 3. The two totals describe different
things:

* **320 test executions.** Gradle runs the app suite once per debug variant
  (`testDevDebugUnitTest` and `testProdDebugUnitTest`), so those 89 tests are executed twice —
  178 executions — plus 118 from `:core:auth` (only `testDebugUnitTest` exists as a task there),
  10 from `:core:common` and 14 from `:core:model`.
* **231 distinct tests.** The same app suite counted once: 89 + 118 + 10 + 14.

The 71 database assertions are additional and run outside Gradle, through pgTAP on the local
Supabase stack (see Slice 4 database verification).

Every execution passed (`failures = 0`, `errors = 0`). The prod release build and full lint are
separate verification steps and are not included in these counts.

## Verification

```bash
./gradlew :core:auth:testDebugUnitTest :app:testDevDebugUnitTest :app:assembleDevDebug :app:lintDevDebug
./gradlew clean test lint :app:assembleProdRelease
./supabase/tests/static/check_migration.sh
```

Database (needs Docker or a reachable PostgreSQL, not available in this sandbox):

```bash
supabase start && supabase test db
```

Instrumented tests are out of scope while the sandbox has no emulator; the live flow
(register → confirm → login → process death → logout) is a manual check against the
development Supabase project. Keystore behaviour (hardware-backed key creation, invalidation on
lock-screen change) can only be verified there.
