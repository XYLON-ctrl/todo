# Architecture

## 1. Goals

Offline-first task management for a single user across multiple devices, with a UI that stays
responsive at thousands of tasks. Requirements that shape every decision:

- Edits must work with no network and appear instantly.
- Multiple devices may edit the same task; the losing version must not be silently destroyed.
- Authentication and task data must be protected against a compromised client or a shared DB.
- Reminders must be reliable without draining the battery.

## 2. System shape

```
┌─────────────────────────────── Android app ────────────────────────────────┐
│  Compose UI (screens, design system)                                       │
│        │ ui state / events                                                 │
│  ViewModel (StateFlow, no Android deps beyond lifecycle)                    │
│        │ domain calls                                                      │
│  Repository ── single source of truth: Room ──▶ Flow<Task> to UI            │
│        │ writes: Room (in transaction) + sync outbox entry                 │
│        │                                                                   │
│  Sync engine (WorkManager) ── push outbox / pull deltas ──┐                │
└────────────────────────────────────────────────────────────┼───────────────┘
                                                             │ HTTPS (TLS 1.2+)
                                                    ┌────────▼────────┐
                                                    │ Supabase        │
                                                    │ Postgres + RLS  │
                                                    │ Auth (JWT)      │
                                                    │ Realtime        │
                                                    └─────────────────┘
```

Principles:

1. **Room is the source of truth.** UI never reads the network directly; it observes local
   queries. A successful remote write is only reflected in the UI after it lands in Room.
2. **Writes are local-first.** Every mutation is a Room transaction that also appends to an
   outbox table, so a crash mid-sync cannot lose an edit.
3. **Sync is converge-to-server.** Push outbox entries, then pull rows changed since the last
   cursor (`updated_at`, server-assigned). Conflicts are resolved by version comparison.
4. **Identity is per-user.** Row ids are device-generated UUIDs; ownership is enforced by
   `user_id` + RLS on the server, and by the local DB being bound to one account at a time.

## 3. Module responsibilities

| Module | Contents | Constraints |
| --- | --- | --- |
| `core:common` | `TodoResult`, `AppError`, error mapping | Pure JVM, no Android |
| `core:model` | `Task`, `Category`, `Priority`, `TaskStatus`, `TaskFilter`, time helpers | Pure JVM, immutable data classes |
| `core:ui` | `TodoTheme` (color, type, spacing, shape, elevation, motion), components, state views | No business logic, no ViewModels |
| `core:auth` | Supabase client, credentials model, Keystore session storage, `AuthRepository`, auth error mapping | Owns every SDK type; `:app` sees only repositories |
| `app` | Navigation, ViewModels, repositories, Room, workers, DI | The only module that knows Android + network |

`core:auth` is the first such split (Phase 1). Remaining future split: `core:database`,
`core:network`, `feature:tasks`, `feature:dashboard`. Convention plugins make it mechanical.

## 4. Database schema (Postgres / Supabase)

All tables live in `public` with RLS enabled and `user_id = auth.uid()` policies.

```sql
-- Implemented in Slice 4 (supabase/migrations/20261224120000_create_profiles.sql)
create table profiles (
  id           uuid primary key references auth.users(id) on delete cascade,
  display_name text check (display_name is null
                           or char_length(display_name) between 1 and 60),
  created_at   timestamptz not null default now(),
  updated_at   timestamptz not null default now()
);
-- Written only by the security-definer trigger `handle_new_user()` on auth.users, which calls
-- `display_name_from_metadata()` so the signup path and the backfill normalize identically.
-- Clients: select + update(display_name) only; PUBLIC and anon hold nothing.

create table categories (
  id          uuid primary key,
  user_id     uuid not null references auth.users(id) on delete cascade,
  name        text not null check (char_length(name) between 1 and 60),
  color       integer not null,              -- 0xAARRGGBB
  position    integer not null default 0,
  is_archived boolean not null default false,
  created_at  timestamptz not null default now(),
  updated_at  timestamptz not null default now(),
  deleted_at  timestamptz                    -- soft delete (tombstone)
);

create table tasks (
  id            uuid primary key,
  user_id       uuid not null references auth.users(id) on delete cascade,
  title         text not null check (char_length(title) between 1 and 200),
  notes         text check (char_length(notes) <= 4000),
  category_id   uuid references categories(id) on delete set null,
  priority      smallint not null default 0 check (priority between 0 and 4),
  status        smallint not null default 0 check (status between 0 and 2), -- open/done/archived
  due_at        timestamptz,
  remind_at     timestamptz,
  completed_at  timestamptz,
  created_at    timestamptz not null default now(),
  updated_at    timestamptz not null default now(),
  server_version bigint not null default 1,   -- optimistic concurrency
  deleted_at    timestamptz
);

create index tasks_user_status_due on tasks (user_id, status, due_at) where deleted_at is null;
create index tasks_user_updated   on tasks (user_id, updated_at);
create index categories_user      on categories (user_id, position);
```

Trigger `set_updated_at` bumps `updated_at` and `server_version` on update. Deleting a task
sets `deleted_at` and `completed_at` stays untouched, so offline devices can converge instead of
resurrecting rows.

### Local schema (Room)

Same tables, plus sync metadata:

- `tasks` / `categories` mirror the server columns (`priority`/`status` stored as ints with
  converters; timestamps stored as epoch millis).
- `outbox(id, entity_type, entity_id, operation, payload, attempt_count, created_at)` —
  pending local writes.
- `sync_state(key, value)` — last pull cursor, last successful sync time.
- Room indices: `(status, dueAt)`, `(categoryId)`, `(updatedAt)`.

Task ids are UUIDs generated on the device, so creating a task offline never blocks on the
server. `server_version` comes back on push and is stored locally.

## 5. Sync protocol

1. **Push**: read outbox in `created_at` order; for each entry send an upsert with
   `If-Match: server_version`-style check (`update ... where id = ? and server_version = ?`).
   - Success → store returned `server_version`, remove outbox entry, upsert into Room.
   - `409` conflict → fetch server row, run resolution, write merged row locally, retry once.
2. **Pull**: `select * from tasks where user_id = auth.uid() and updated_at > :cursor order by
   updated_at limit 500`, page until exhausted; apply into Room in one transaction, skipping
   rows with pending outbox entries (local edits win until pushed).
3. **Realtime** (optional, Phase 6+): subscribe to `tasks` changes for the current user and
   trigger a pull; never apply payloads directly.
4. Retries: exponential backoff with jitter, network-constrained and battery-not-low
   constraints; a unique work name per user prevents duplicate syncs.

### Conflict resolution

Field-level last-write-wins is tempting but loses data. Chosen rule:

- If the local row has no pending edits → server wins.
- If both changed → compare `updated_at`; newer wins wholesale, but preserve a copy of the
  losing version in `task_revisions` (local only, 30-day retention) and surface a
  "restored from another device" note on the task.
- Deletions are tombstones; a tombstone always beats an edit older than the tombstone, and an
  edit newer than the tombstone resurrects the task (matching user intent).

## 6. Security model

| Risk | Control |
| --- | --- |
| Credential theft | Supabase Auth issues short-lived JWTs; refresh token stored in `EncryptedSharedPreferences`/Keystore-backed storage, never in plain DataStore or logs. |
| Token leakage in transit | HTTPS only; `network_security_config` blocks cleartext; certificate validation is left to the platform (no custom trust anchors). |
| Unauthorized data access | RLS on every table (`user_id = auth.uid()`), anon key only in the app; no service-role key on device. |
| Local data at rest | App-private storage only: no SQLCipher in v1 (decided). `allowBackup=false` + data-extraction rules exclude app data from cloud backup and device transfer. The refresh token is stored Keystore-backed, not in plain DataStore. |
| Injection | Supabase client uses parameterised queries; no string-built SQL. |
| Input abuse | Client validation (length, enum ranges) mirrored by DB `check` constraints. |
| Sensitive logging | Release builds strip logs; errors are mapped to `AppError` categories without payloads or tokens. |
| Auth UX | Session expiry handled by a single interceptor that refreshes once, then signs out with an explanation. |
| Web/API surface | Edge Functions and any future web client are explicitly out of scope until a threat model exists for them. |

Reminders: scheduling is local (AlarmManager + WorkManager). Notification content avoids task
notes on the lock screen by default (`VISIBILITY_PRIVATE`).

## 7. Testing strategy

| Level | Tooling | What it covers |
| --- | --- | --- |
| Pure unit | JUnit4 + kotlinx-coroutines-test | `core:common`, `core:model`: Result/error mapping, filters, date logic, conflict resolver (deterministic, no Android) |
| Data layer | Room in-memory + fake Supabase data source | DAO queries, outbox writes, transaction atomicity, sync apply order |
| ViewModel | Turbine + fake repositories | State emissions, error states, one-shot effects |
| UI component | Robolectric + Compose UI test | Component behaviour, semantics (checkbox role, content descriptions), theme contrast |
| End-to-end | Instrumented tests on emulator | Auth flow, offline edit → reconnect → sync, reminders |
| Mutation | PIT (JVM modules) | Guards against tests that execute code without asserting |

Rules: deterministic time via injected `Clock`/`Instant`; no mocks of the class under test;
network faked at the client boundary, not inside repositories. Coverage targets: 90%+ for
`core:common`/`core:model`, 80%+ for ViewModels and sync logic.

## 8. Observability and performance

- Baseline Profiles for startup; Compose stability verified via compiler reports.
- Lazy list keys are task ids; paging (Paging 3) for lists beyond a few hundred rows.
- Sync debug screen (debug builds only) shows outbox depth, last cursor, conflict count.
- Crash reporting and analytics are out of scope for Phase 0 and must be revisited with a
  privacy review before release.

## 9. Deferred decisions

1. ~~**SQLCipher** for Room~~ — decided against for v1: the app sandbox plus Keystore-backed
   token storage is the threat-model-appropriate control. Reopen only if task content needs
   data-at-rest encryption beyond the sandbox.
2. **Multi-account switching** — schema supports it (`user_id`), UI does not.
3. **Sharing/collaboration** — would need a membership table and RLS redesign; explicitly out.
4. **Web client** — none planned; API is consumed only by the app for now.
