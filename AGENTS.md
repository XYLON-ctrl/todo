# AGENTS.md

Repository notes for future sessions. Keep this file short and factual.

## Build environment (this sandbox)

The sandbox may be reprovisioned without a JDK or Android SDK. If `java` is missing, install:

```bash
# JDK 17 (Debian trixie only ships JDK 21; AGP needs a 17 toolchain)
curl -sL -o /tmp/jdk17.tgz https://corretto.aws/downloads/latest/amazon-corretto-17-x64-linux-jdk.tar.gz
mkdir -p ~/tools && tar xzf /tmp/jdk17.tgz -C ~/tools
export JAVA_HOME=$(ls -d ~/tools/amazon-corretto-17*/ | head -1)

# Android SDK
curl -sL -o /tmp/cmdline.zip https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip
mkdir -p ~/android-sdk/cmdline-tools && unzip -q /tmp/cmdline.zip -d /tmp/ce && mv /tmp/ce/cmdline-tools ~/android-sdk/cmdline-tools/latest
yes | ~/android-sdk/cmdline-tools/latest/bin/sdkmanager --licenses
~/android-sdk/cmdline-tools/latest/bin/sdkmanager "platform-tools" "platforms;android-37.2" "build-tools;37.0.0"
export ANDROID_HOME=$HOME/android-sdk ANDROID_SDK_ROOT=$HOME/android-sdk
```

- `local.properties` (`sdk.dir=...`) is git-ignored and created as needed.
- No `/dev/kvm`, so no emulator and no instrumented tests here. JVM/Robolectric tests only.
- Use `./gradlew` (wrapper committed); it downloads Gradle 9.6.0 on first run.

Useful commands:

```bash
./gradlew :app:assembleDevDebug
./gradlew :app:lintDevDebug
./gradlew :core:common:test :core:model:test
./gradlew :app:testDevDebugUnitTest   # Robolectric Compose tests
./gradlew test lint                   # everything
```

## Toolchain constraints (important)

- AGP 9.5.3 has **built-in Kotlin**. Never apply `org.jetbrains.kotlin.android`.
- Kotlin/KSP versions must match AGP's runtime KGP: `kotlin = 2.2.10`, `ksp = 2.2.10-2.0.2`.
  The Compose compiler plugin (`org.jetbrains.kotlin.plugin.compose`) is still required.
- `android.disallowKotlinSourceSets=false` in `gradle.properties` is required because KSP
  2.0.x registers generated sources through `kotlin.sourceSets`. Remove once KSP supports
  `android.sourceSets`.
- `compileSdk = 37`, `compileSdkMinor = 2` (see `AndroidConfig.kt`); latest AndroidX AARs
  refuse to be consumed below that.
- `supabase-kt` is pinned to 3.6.0: 3.7.0+ ship Kotlin 2.4 metadata and KGP 2.2.10 refuses to
  read it (`expected version is 2.2.0`). Do not bump it without bumping Kotlin first.
- Hilt 2.61 depends on `kotlin-stdlib` 2.3.21, so the app runtime resolves stdlib 2.3.21 while
  the compiler stays at KGP 2.2.10. Compiles clean today; raise `kotlin`/`ksp` together if
  metadata warnings ever appear.

## Code conventions

- Package root `com.xylon.todo`. Modules: `app`, `core:auth`, `core:common`, `core:model`,
  `core:ui`. `core:auth` owns every Supabase type; `:app` must never import the SDK.
- `core:common` and `core:model` must stay pure Kotlin (no Android imports) so they run as JVM
  tests.
- `kotlin.time.Instant` is used (not `kotlinx.datetime.Instant`); JVM modules opt in via
  `-opt-in=kotlin.time.ExperimentalTime`, Android files use `@file:OptIn(...)`.
- Compose tests use `androidx.compose.ui.test.junit4.v2.createComposeRule` (the non-v2 rule is
  deprecated in Compose 1.13) with `@Config(sdk = [34])` under Robolectric.
- UI strings live in resources (`core/ui/src/main/res/values/strings.xml`,
  `app/src/main/res/values/strings.xml`), never inline in composables.
- Design tokens come from `TodoTheme` (`colors`, `spacing`, `motion`, `typography`); no literal
  colors, dp values or durations in screen code.
- Accessibility is part of done: touch targets >= 48dp, `contentDescription` on icon-only
  actions, priority/status always encoded by text or icon as well as color, animations respect
  "remove animations".

## Auth UI conventions (Slice 3)

- Screens under `app/.../feature/auth/*` are **stateless**: they take a `*UiState` plus
  callbacks. State lives in the ViewModel only, which is what makes rotation loss-free.
- `AuthGate` picks the whole navigation tree from `AuthState`. Never `navigate` between the
  signed-out and signed-in trees; recomposition is the switch. `AuthNavHost` owns login/register/
  check-email, `AppNavHost` owns the signed-in destinations.
- Navigation and snackbars are one-shot `Channel` events, never part of `UiState`.
- Domain errors stay as keys (`AuthErrorKeys`) or `AppError`. Only `feature/auth/AuthMessages.kt`
  turns them into strings; unknown keys and server strings fall back to generic copy.
- `AuthViewModels` is the seam used by `AuthGate`/nav hosts to obtain ViewModels. Production uses
  `HiltAuthViewModels` (`hiltViewModel()`); tests pass real ViewModels over
  `app/src/test/.../testing/FakeAuthRepository.kt` so the real graph is exercised without Hilt.
- Test doubles live in `app/src/test` only. Never add a fake auth repository to `main`.
- Routes are `@Serializable` objects in `navigation/Routes.kt`; the app module applies
  `alias(libs.plugins.kotlin.serialization)`. `hiltViewModel` comes from
  `androidx.hilt.lifecycle.viewmodel.compose` (the navigation-compose one is deprecated).
- Compose field tests: assert masking via the rendered `EditableText` (dots vs plain text).
  `onNodeWithText` matches `InputText`, which stays unmasked even when the UI shows dots.

## Supabase client gotchas

- The SDK defaults (`SettingsSessionManager`, `SettingsCodeVerifierCache`) need an Android
  `Context`, so a plain JVM test that creates a client must inject a `SessionManager` and a
  `CodeVerifierCache`; otherwise creation throws `Failed to create default settings`.
- `install(Auth)` logs through the client's `defaultLoggingFactory`, so tests that build a
  client need a silent `LogSink` (`android.util.Log` is not mocked in unit tests).
- Session storage is `KeystoreSessionManager` (AES-256-GCM key in the Keystore, one encrypted
  blob in DataStore). Never re-enable the SDK default: it writes the refresh token to plain
  `SharedPreferences`.
- The SDK's Android `setupPlatform` never completes under Robolectric, so `awaitInitialization`
  stays `Initializing` in JVM tests. Import a stored session with `Auth.loadFromStorage(false)`
  instead; keep device-only verification in the manual checklist.
- `java.util.Base64` is used for the blob (minSdk 26), not `android.util.Base64`, so the crypto
  and storage tests run without Robolectric where possible.
- Robolectric has no `AndroidKeyStore` provider, so real key creation cannot be unit tested.
  `TestKeyProvider` fakes the key with JCE AES; key-spec assertions cover the security
  parameters. Anything that needs a hardware-backed key belongs in an instrumented test.
- Session storage only destroys data it can prove dead (bad envelope, bad tag, unusable key,
  unparsable session). I/O errors and a busy keystore throw `SessionStorageException` and keep
  the ciphertext. Never "fix" a failing read by clearing the store.

## Database (Supabase/Postgres)

- SQL is the source of truth and lives in `supabase/migrations/`. Migrations are deterministic:
  no `create ... if not exists`, no `create or replace`, no `drop ... if exists`. A conflicting
  object must abort the migration. Do not make a migration "idempotent" to work around a failed
  run: inspect, repair, or add a follow-up file.
- `public.profiles` is written only by `handle_new_user()`, a `SECURITY DEFINER` trigger on
  `auth.users`. It deliberately has **no** exception handler: profile creation is atomic with
  signup, and a failure must abort the `auth.users` insert. Never re-add `when others`/`on
  conflict` there.
- The definer must be the owner of `public.profiles` (owners bypass that table's RLS unless
  `FORCE ROW LEVEL SECURITY` is on). The migration asserts owner equality, `relforcerowsecurity
  = false`, and that the owner is not `anon`/`authenticated`; `docs/SUPABASE-SETUP.md` §3b
  repeats the check for deployments.
- Every new `public` table needs `revoke all ... from public, anon, authenticated` before the
  narrow grants: Supabase grants new tables through PUBLIC as well as through the API roles.
- `display_name_from_metadata(jsonb)` is the only normalization rule; the trigger and any
  backfill call it. Do not inline a second copy of the trim/control-character/60-char logic.
- Ownership, RLS and privileges cannot be verified from JVM tests. `supabase test db` (pgTAP,
  `supabase/tests/database/`) is the gate; `supabase/tests/static/check_migration.sh` only checks
  the migration text.
- Docker and the Supabase CLI are available in this sandbox, so the gate is runnable here:
  `/tmp/sbcli/supabase start`, `supabase db reset`, then
  `docker exec supabase_db_todo psql -U supabase_admin -d postgres -c "grant supabase_auth_admin to postgres;"`
  and `supabase test db`. The grant is required because the pgTAP runner connects as `postgres`,
  which is not a member of `supabase_auth_admin`, and `db reset` drops it again.
- A stub harness (PostgreSQL binaries, a stand-in `auth` schema, pgTAP shims) is still useful when
  Docker is missing, but it does not validate pgTAP semantics: the real run caught a blanket
  `grant execute on all functions` that fails on Supabase's shared `extensions` schema and a
  `throws_ok` arity where the description was matched as an error message. Do not treat harness
  output as the gate.
- PostgREST client notes: `core:auth` installs `Postgrest` with `requireValidSession = true`, so a
  missing session fails locally instead of being sent with the anon key. The SDK's default
  serializer is already `KotlinXSerializer(Json { ignoreUnknownKeys = true })` — do not add a
  serializer config or a ContentNegotiation plugin. `SessionRequiredException` and
  `TokenExpiredException` are plain `Exception`s, not `RestException`s, so they are mapped
  explicitly to `AppError.Unauthorized` in `SupabaseErrorMapper`; keep it that way.

## Process

- Work phase by phase; do not start the next phase without explicit user approval.
- After each phase: run tests and lint, then report what changed, test output, and open issues.
- Local-first: Room is the source of truth; never render unconfirmed network responses.
