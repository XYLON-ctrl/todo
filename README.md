# Todo

A native Android task manager: Kotlin, Jetpack Compose, MVVM, Supabase (Postgres + Auth),
Room + WorkManager for offline-first operation.

Current state: **Phase 0 complete** — build, module scaffolding, domain model, and the design
system. No product features are implemented yet; the app opens a design-system catalog screen.

## Stack

| Layer | Choice |
| --- | --- |
| Language / UI | Kotlin 2.2.10, Jetpack Compose (Material 3) |
| Build | AGP 9.5.3 (built-in Kotlin), Gradle 9.6.0, version catalog, convention plugins |
| DI | Hilt (KSP) |
| Local data | Room (SQLCipher decision pending, see below), DataStore for session/preferences |
| Remote | Supabase (Postgres + Row Level Security, Auth, Realtime, Edge Functions) |
| Background | WorkManager (sync, reminders), AlarmManager for exact reminders |
| Testing | JUnit4, kotlinx-coroutines-test, Turbine, Room in-memory, Robolectric, Compose UI tests, PIT mutation testing |

## Modules

```
app/                 Android application: navigation, screens, ViewModels, DI wiring
core/common/         Pure Kotlin: Result type, error model, error mapping, dispatchers
core/model/          Pure Kotlin: Task, Category, Priority, filters, time helpers
core/ui/             Design system: theme tokens, components, state views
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
./gradlew test                         # all unit tests
```

Supabase credentials are not committed. Provide them per machine:

```properties
# ~/.gradle/gradle.properties
todo.supabase.url=https://<project>.supabase.co
todo.supabase.anonKey=<anon key>
```

`local.properties` and `~/.gradle/gradle.properties` are git-ignored.

## Phase status

| Phase | Scope | Status |
| --- | --- | --- |
| 0 | Toolchain, modules, domain model, design system | done |
| 1 | Authentication (Supabase Auth, secure session, screens) | not started |
| 2 | Tasks CRUD against Room, list/detail/composer UI | not started |
| 3 | Cloud sync: pull/push, tombstones, conflict resolution | not started |
| 4 | Categories, priorities, filtering and search | not started |
| 5 | Due dates, reminders, notification permissions | not started |
| 6 | Dashboard statistics | not started |
| 7 | Hardening: encryption, RLS verification, perf, release build | not started |

Architecture, database schema, security model, and testing strategy live in
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Notes

- **SQLCipher** (encrypted Room) is not wired yet. Decision deferred to Phase 7 so it is made
  against real data sizes and migration cost: SQLCipher adds ~3 MB, slows open/migration, and
  requires a key-management path through the Android Keystore. Because tasks can contain
  sensitive notes, the plan is to enable it unless the user opts out.
- AGP 9 compiles Kotlin itself: do **not** apply `org.jetbrains.kotlin.android`. KGP/KSP
  versions must match AGP's runtime KGP (2.2.10 / 2.2.10-2.0.2). KSP still registers generated
  sources through `kotlin.sourceSets`, hence `android.disallowKotlinSourceSets=false`.
