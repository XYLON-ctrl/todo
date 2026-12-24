# AGENTS.md

Repository notes for future sessions. Keep this file short and factual.

## Build environment (this sandbox)

- JDK 17: `$HOME/tools/jdk-17.0.21.1+2` (`export JAVA_HOME=...`, required).
- Android SDK: `$HOME/android-sdk` (`export ANDROID_HOME=$HOME/android-sdk ANDROID_SDK_ROOT=$HOME/android-sdk`).
- Platform needed: `platforms;android-37.2` (Compose 1.13 requires compileSdk 37.1+).
- No `/dev/kvm`, so no emulator and no instrumented tests here. JVM/Robolectric tests only.
- Use `./gradlew` (wrapper committed) or `~/tools/gradle-9.6.0/bin/gradle`.

Useful commands:

```bash
./gradlew :app:assembleDevDebug
./gradlew :app:lintDevDebug
./gradlew :core:common:test :core:model:test
./gradlew :core:ui:testDebugUnitTest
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

## Code conventions

- Package root `com.xylon.todo`. Modules: `app`, `core:common`, `core:model`, `core:ui`.
- `core:common` and `core:model` must stay pure Kotlin (no Android imports) so they run as JVM
  tests.
- `kotlin.time.Instant` is used (not `kotlinx.datetime.Instant`); JVM modules opt in via
  `-opt-in=kotlin.time.ExperimentalTime`, Android files use `@file:OptIn(...)`.
- UI strings live in resources (`core/ui/src/main/res/values/strings.xml`,
  `app/src/main/res/values/strings.xml`), never inline in composables.
- Design tokens come from `TodoTheme` (`colors`, `spacing`, `motion`, `typography`); no literal
  colors, dp values or durations in screen code.
- Accessibility is part of done: touch targets >= 48dp, `contentDescription` on icon-only
  actions, priority/status always encoded by text or icon as well as color, animations respect
  "remove animations".

## Process

- Work phase by phase; do not start the next phase without explicit user approval.
- After each phase: run tests and lint, then report what changed, test output, and open issues.
- Local-first: Room is the source of truth; never render unconfirmed network responses.
