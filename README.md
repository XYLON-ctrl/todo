# Todo

A native Android task manager: Kotlin, Jetpack Compose, MVVM, Supabase (Postgres + Auth),
Room + WorkManager for offline-first operation.

Current state: **Phase 1 in progress** — authentication screens are in place (register, confirm,
login, account) and the database profile table with row-level security is migrated. Task
screens come in Phase 2.

## Stack

| Layer | Choice |
| --- | --- |
| Language / UI | Kotlin 2.2.10, Jetpack Compose (Material 3) |
| Build | AGP 9.5.3 (built-in Kotlin), Gradle 9.6.0, version catalog, convention plugins |
| DI | Hilt (KSP) |
| Local data | Room (unencrypted, app-private sandbox), DataStore for preferences |
| Remote | Supabase (Postgres + Row Level Security, Auth, Realtime, Edge Functions) |
| Background | WorkManager (sync, reminders), AlarmManager for exact reminders |
| Testing | JUnit4, kotlinx-coroutines-test, Robolectric + Compose UI tests (wired); Turbine, Room in-memory, PIT (planned) |

## Modules

```
app/                 Android application: navigation, screens, ViewModels, DI wiring
core/common/         Pure Kotlin: Result type, error model, error mapping, dispatchers
core/model/          Pure Kotlin: Task, Category, Priority, filters, time helpers
core/ui/             Design system: theme tokens, components, state views
core/auth/           Supabase client, credentials, session storage, auth repository
build-logic/         Convention plugins (android-app, android-library, compose, hilt, jvm)
```

Dependency rule: `app -> core:ui -> core:model`, `app -> core:model`, everything may depend on
`core:common`. `core:model` and `core:common` stay free of Android APIs so they are testable on
the JVM and reusable.

## Local setup

Requirements: JDK 17, Android SDK with API 37.2 (`platforms;android-37.2`), Gradle wrapper.

```bash
# Point the build at your SDK (or create local.properties with sdk.dir=...)
export ANDROID_HOME=$HOME/android-sdk

./gradlew :app:assembleDevDebug        # debug APK (dev flavor)
./gradlew :app:lintDevDebug            # Android lint
./gradlew :core:common:test :core:model:test   # JVM unit tests
./gradlew :core:auth:testDebugUnitTest      # auth unit tests
./gradlew test                         # all unit tests
```

Supabase credentials are not committed. Provide them per machine, per flavor:

```properties
# ~/.gradle/gradle.properties
todo.supabase.dev.url=https://<project>.supabase.co
todo.supabase.dev.anonKey=<anon key>
todo.supabase.prod.url=
todo.supabase.prod.anonKey=
```

Without credentials the app builds and runs in unconfigured mode. See
[docs/SUPABASE-SETUP.md](docs/SUPABASE-SETUP.md).

The database tests run against a local Supabase stack (Docker and the Supabase CLI required):

```bash
supabase start
supabase db reset
# once per fresh stack: the pgTAP runner is not a member of supabase_auth_admin by default
docker exec supabase_db_todo psql -U supabase_admin -d postgres -c "grant supabase_auth_admin to postgres;"
supabase test db
```

Prerequisites, failure inspection and the difference between harness, local and hosted runs are
in [docs/SUPABASE-SETUP.md](docs/SUPABASE-SETUP.md) §3c.

`local.properties` and `~/.gradle/gradle.properties` are git-ignored.

## Phase status

| Phase | Scope | Status |
| --- | --- | --- |
| 0 | Toolchain, modules, domain model, design system | done |
| 1 | Authentication (Supabase Auth, secure session, screens, profiles + RLS) | in progress (slices 1-4) |
| 2 | Tasks CRUD against Room, list/detail/composer UI | not started |
| 3 | Cloud sync: pull/push, tombstones, conflict resolution | not started |
| 4 | Categories, priorities, filtering and search | not started |
| 5 | Due dates, reminders, notification permissions | not started |
| 6 | Dashboard statistics | not started |
| 7 | Hardening: RLS verification, perf, release build, security review | not started |

Architecture, database schema, security model, and testing strategy live in
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md). The authentication plan is in
[docs/PHASE1-AUTH.md](docs/PHASE1-AUTH.md), and Supabase provisioning in
[docs/SUPABASE-SETUP.md](docs/SUPABASE-SETUP.md).

## Notes

- **Encryption at rest (decided):** no SQLCipher in v1. Task data relies on the Android
  application sandbox (`allowBackup=false`, data-extraction rules exclude app data). The
  Supabase refresh token is the only secret worth encrypting, and it is protected with the
  Android Keystore rather than by encrypting the whole database. Revisit SQLCipher only if a
  requirement for data-at-rest encryption of task content appears.
