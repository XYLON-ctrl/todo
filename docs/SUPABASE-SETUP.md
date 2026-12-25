# Supabase setup

How to provision the development project and point the app at it. The app never stores
credentials in git: they arrive through Gradle properties at build time.

## 1. Create the project

1. Create a project in the Supabase dashboard, for example `todo-dev`, in the closest region.
2. Keep the database password in a password manager. It is not needed by the app and must never
   be committed.
3. From **Project Settings → API**, copy:
   - **Project URL** — `https://<project-ref>.supabase.co`
   - **anon / publishable key** — the legacy JWT anon key or the `sb_publishable_…` key

The anon key ships inside the APK by design. Data protection comes from Row Level Security, so
a leaked anon key cannot read other users' rows. The **service_role / secret** key must never
appear on a device or in this repository.

## 2. Authentication settings

Configure these in **Authentication → Providers / Settings** before running the client:

| Setting | Value | Why |
| --- | --- | --- |
| Email provider | enabled | only provider in v1 |
| Confirm email | **on** | prevents unverified addresses; drives the "check your inbox" state |
| Minimum password length | 12 | policy is mirrored client-side |
| Leaked password protection | on | rejects passwords known from breaches |
| JWT expiry | 3600 s | bounded access-token lifetime; refresh handles renewal |
| Refresh token rotation | on, 10 s reuse interval | old refresh tokens die after use |
| Session timebox / inactivity timeout | 0 (disabled) | the app relies on rotation and refresh failure instead |
| Rate limits | defaults | client maps 429 to a retryable error |
| SMTP | default for dev, custom for prod | confirmation mail must be deliverable for testers |

Client-side validation enforces the bcrypt 72-**byte** UTF-8 password ceiling, so the two
layers agree and no password is silently truncated.

## 3. Apply migrations

SQL lives in `supabase/migrations/`. The Slice 4 migration is
`20261224120000_create_profiles.sql`; it is deterministic (no `if not exists`, no
`or replace`) and **not rerunnable by design**. Apply it once, either with the CLI:

```bash
supabase link --project-ref <project-ref>
supabase db push
```

or by pasting the file into the dashboard SQL editor wrapped in a transaction:

```sql
begin;
-- ... contents of 20261224120000_create_profiles.sql ...
commit;
```

The CLI runs a migration file inside an implicit transaction, so a failure mid-file leaves
nothing behind and the version is not recorded; the SQL editor path needs the explicit
`begin; … commit;` because it otherwise sends statements one at a time.

If the file fails, do not edit it in place: inspect the state with the queries below, remove the
partial objects (or write a follow-up migration), and re-apply. A conflicting pre-existing
object aborts the migration on purpose.

### 3a. Ownership is part of the security design

`handle_new_user()` is `SECURITY DEFINER`; the trigger fires on inserts into `auth.users`
performed by `supabase_auth_admin`, which has no privileges on `public.profiles`. The function
therefore has to run as a role that (a) may write the table and (b) is exempt from its RLS
policies — in PostgreSQL that means the **owner** of `public.profiles` (owners bypass RLS unless
`FORCE ROW LEVEL SECURITY` is set).

The migration asserts this instead of assuming the connection is `postgres`: it raises an
exception if the function owner differs from the table owner, if the table forces RLS, or if the
owner is `anon`/`authenticated`. Do not run the migration as a role whose ownership would break
that invariant; if it does, the migration fails loudly rather than breaking the first signup.

### 3b. Verify after applying

```sql
-- RLS on, not forced
select relrowsecurity, relforcerowsecurity, relowner::regrole
  from pg_class where oid = 'public.profiles'::regclass;

-- Function owner must equal the table owner, and it must be SECURITY DEFINER
select p.proowner::regrole, p.prosecdef, p.proconfig
  from pg_proc p where p.oid = 'public.handle_new_user()'::regprocedure;

-- Triggers present on the auth table and on profiles
select tgname from pg_trigger where tgrelid = 'auth.users'::regclass and not tgisinternal;
select tgname from pg_trigger where tgrelid = 'public.profiles'::regclass and not tgisinternal;

-- Privileges: PUBLIC and anon must have no row here; authenticated only the two grants
select grantee, privilege_type, column_name
  from information_schema.column_privileges
 where table_schema = 'public' and table_name = 'profiles'
 order by grantee, privilege_type, column_name;

-- Only select + update policies
select polname, polcmd from pg_policy where polrelid = 'public.profiles'::regclass;

-- Invariant: every auth user has a profile (must be 0)
select count(*) from auth.users u
  left join public.profiles p on p.id = u.id
 where p.id is null;
```

### 3c. Database tests (pgTAP)

`supabase/tests/database/profiles_rls_test.sql` is the security gate for this slice: ownership
and definer equality, trigger atomicity, normalization, `PUBLIC`/`anon` privileges, the
`SECURITY DEFINER` boundary for the role GoTrue actually uses, cross-user isolation, protected
columns, `updated_at` maintenance and cascade delete. It runs inside one transaction and rolls
back, so it leaves no data behind.

#### Prerequisites

- **Docker** (Docker Desktop, Colima, or any daemon reachable on `/var/run/docker.sock`).
  `supabase start` runs the whole stack in containers.
- **Supabase CLI** — `supabase --version` (the workflow below was verified with 3.8.0).
- **Disk and memory** — roughly 4 GB of images; the database container alone asks for ~1 GB of RAM.
- `psql` is *not* required on the host: everything below can run through `docker exec`.

#### One-time setup (already committed)

The CLI configuration is checked in, so a fresh clone needs no `supabase init`:

| File | Purpose |
| --- | --- |
| `supabase/config.jsonc` | project config: ports, Postgres major version 17, auth and API settings |
| `supabase/.gitignore` | keeps `.temp/` and `.branches/` (CLI state) out of git |
| `supabase/seed.sql` | intentionally empty; tests create and roll back their own rows |

CLI 3.x generates **`config.jsonc`** (older CLIs generate `config.toml`); both are the same
non-secret project configuration. Neither may hold a key: secrets go through `env(NAME)`
substitution, as the committed file does for `OPENAI_API_KEY` and the S3 credentials. Do not
re-run `supabase init` here — `--force` would replace the committed configuration.

The auth block is still the CLI default (`enable_confirmations = false`), which differs from the
settings in §2. That does not affect the database tests, but align it with §2 before using the
local stack for app-level signup or confirmation testing; the stack includes Mailpit on
`http://127.0.0.1:54324` for the mails.

#### Run the suite

```bash
# 1. start the stack (skip containers you do not need to keep the pull small)
supabase start -x studio,realtime,storage-api,imgproxy,edge-runtime,logflare,vector,supavisor,postgres-meta

# 2. recreate the local database and apply every migration in order
supabase db reset

# 3. once per fresh local stack: let the pgTAP runner switch to supabase_auth_admin
docker exec supabase_db_todo psql -U supabase_admin -d postgres \
  -c "grant supabase_auth_admin to postgres;"

# 4. run every file under supabase/tests/database/
supabase test db
```

Expected result:

```
/workspace/project/todo/supabase/tests/database/profiles_rls_test.sql .. ok
All tests successful.
Files=1, Tests=71,  0 wallclock secs
Result: PASS
```

The container name follows the project id, so a project id other than `todo` changes
`supabase_db_todo`. `docker ps --format '{{.Names}}'` lists the actual name.

`supabase db reset` re-applies the stack's `roles.sql`, which drops that membership: re-run step 3
after every `reset`. Without it the suite fails loudly at assertion 28
(`the test runner may switch to supabase_auth_admin`) and then aborts with
`ERROR: permission denied to set role "supabase_auth_admin"`.

#### Why step 3 exists

Section 6 of the suite exists to prove the boundary the migration is built around, so the INSERT
into `auth.users` must be *initiated* by `supabase_auth_admin` — not by the table owner. On a
Supabase stack the pgTAP runner connects as `postgres`, and these were measured on the local
stack rather than assumed:

| Fact | Value |
| --- | --- |
| `postgres` attributes | CREATEROLE, CREATEDB, BYPASSRLS — **not** superuser |
| `pg_has_role('postgres', 'supabase_auth_admin', 'MEMBER')` | `false` by default |
| `set role supabase_auth_admin` as `postgres` | `ERROR: permission denied to set role` |
| `supabase_admin` | superuser; can switch to that role |
| owner of `auth.users` | `supabase_auth_admin` |
| `has_table_privilege('supabase_auth_admin', 'public.profiles', 'INSERT' / 'SELECT')` | `false` / `false` |

GoTrue connects as `supabase_auth_admin`, which is exactly why the trigger function has to be
`SECURITY DEFINER` running as the owner of `public.profiles`. Granting membership is a
**local test-environment** step: it is not in a migration, not in the app, and never exists on a
hosted project. If your pgTAP runner is already a superuser (`supabase_admin`), the grant is
unnecessary — the suite's guard assertion passes either way.

#### Inspecting a failure

- One file only: `supabase test db supabase/tests/database/profiles_rls_test.sql`.
- The full TAP stream (each assertion with its number and description):

  ```bash
  docker exec -i supabase_db_todo psql -U postgres -d postgres -v ON_ERROR_STOP=1 -f - \
    < supabase/tests/database/profiles_rls_test.sql
  ```

- `# Failed test 34: "a profile failure aborts a signup performed by supabase_auth_admin"` names
  the property that broke; `planned 71 but ran 28` means the file aborted early (usually a hard
  SQL error such as the missing role membership).
- Container logs: `docker logs supabase_db_todo`, `supabase status`.
- `supabase stop` tears the stack down; `supabase stop --no-backup` also discards the volume.

#### Never apply this migration blindly to a shared project

The migration is deterministic and deliberately **not rerunnable**: a conflicting object aborts it
instead of being silently kept. Before pointing it at any project that may already hold data:

```sql
select to_regclass('public.profiles')      as profiles_table,
       to_regprocedure('public.handle_new_user()') as trigger_function,
       (select count(*) from auth.users)   as existing_users;
```

- Non-null table or function → do not run the migration; write a follow-up migration that adopts
  the existing objects instead.
- Non-zero `existing_users` → the backfill will create one profile per user, which is the intended
  behaviour, but check the result with the invariant query in 3b (it must return 0).
- Rehearse on the local stack first (`supabase db reset` applies the migration to a throwaway
  database), then apply with `supabase db push`.
- The test suite injects a temporary `check (false)` constraint and creates a `pgtap` extension
  inside its transaction. Run it only against the local stack or a disposable database — never
  against a project real users depend on.

#### Three different kinds of verification

Keep these apart when reading any status report; they prove different things.

| Tier | Command | What it proves | Status for this slice |
| --- | --- | --- | --- |
| Custom PostgreSQL harness | ad-hoc: PostgreSQL 17 binaries + stub `auth` schema + pgTAP assertion shims | the SQL logic and privilege model on a plain PostgreSQL server | passed on the 62-assertion revision (before section 6 existed); the current 71-assertion file has **not** been re-run under it |
| Real pgTAP on the local Supabase stack | the four steps above | everything above **plus** real pgTAP semantics, the real `auth` schema, real roles, and `set role supabase_auth_admin` | **PASS — 71/71**, 2026-12-25, CLI 3.8.0, Supabase Postgres 17.12 (`postgres:17.12.0.012`), GoTrue v2.200.0 |
| Live hosted project | `supabase link` + `supabase db push`, then the queries in 3b | the platform: pgbouncer, PostgREST, GoTrue against the deployed schema | **not performed** — no project credentials in this environment, and pgTAP is not installed on hosted instances, so `supabase test db --remote` cannot replace the local run |

Two defects were found only by the real run, which is why it is the gate: the suite's blanket
`grant execute on all functions in schema extensions` fails on a Supabase stack (that schema also
holds platform functions owned by `supabase_admin`), and `throws_ok(sql, '23514', 'description')`
is `(sql, errcode, errmsg)` in real pgTAP, so the description was being matched as an error
message. Both are fixed; see `docs/PHASE1-AUTH.md`.

`supabase/tests/static/check_migration.sh` re-checks the migration text (revokes present,
`INSERT`/`DELETE` absent, deterministic DDL, one normalization path) and that the pgTAP file still
covers each approved case. It is **supplementary**: greps cannot prove a policy is correct, and
passing it is not a substitute for the pgTAP run.

## 4. Point the app at the project

Add the values to `~/.gradle/gradle.properties` (machine-local, never committed):

```properties
# development flavor
todo.supabase.dev.url=https://<project-ref>.supabase.co
todo.supabase.dev.anonKey=<anon or publishable key>

# production flavor (leave empty until the release project exists)
todo.supabase.prod.url=
todo.supabase.prod.anonKey=
```

`todo.supabase.url` / `todo.supabase.anonKey` are accepted as a fallback for both flavors.
`local.properties` and `~/.gradle/gradle.properties` are git-ignored; CI supplies the same keys
as environment-backed Gradle properties.

## 5. Unconfigured mode

With no credentials, the build still compiles and the app still starts:

- `SupabaseEnvironment.Unconfigured` is injected, no client is created, nothing touches the
  network.
- Feature slices fall back to fake repositories, so screens and tests remain usable without a
  live project.

A malformed value is different from a missing one: the build succeeds, but the app fails fast
with an `IllegalArgumentException` that names the failing rule and never echoes the key.

## 6. Verify connectivity

```bash
curl -s -o /dev/null -w "%{http_code}\n" \
  -H "apikey: $SUPABASE_ANON_KEY" "$SUPABASE_URL/auth/v1/health"
# 200 = reachable
```

## 7. Key handling rules

- Rotate the anon key in the dashboard if it is ever paired with a missing or permissive RLS
  policy; rotate the database password if it leaks.
- Re-run the ownership queries in 3b after any manual `ALTER TABLE ... OWNER`, restore, or
  `pg_dump`/`pg_restore` round trip: a restored database can change object owners, and a wrong
  `handle_new_user()` owner either breaks signup or bypasses RLS unintentionally.
- Never commit `.env`, `supabase/.temp`, service-role keys, or Gradle properties with values.
- Every table the app touches needs RLS enabled and a policy scoped to `auth.uid()`; a table
  without RLS is a data leak, not a bug.
