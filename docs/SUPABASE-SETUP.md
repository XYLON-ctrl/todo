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

`supabase/tests/database/profiles_rls_test.sql` is the security gate for this slice: atomicity of
signup, normalization equivalence, PUBLIC/anon privileges, cross-user access, protected columns,
`updated_at` maintenance and ownership. It runs inside a transaction and rolls back.

```bash
supabase start
supabase test db
```

pgTAP must be enabled for the local database only (`create extension pgtap with schema
extensions`, done by the test file); never add it to a production migration.

`supabase/tests/static/check_migration.sh` re-checks the migration text (revokes present,
`INSERT`/`DELETE` absent, deterministic DDL, one normalization path). It is **supplementary**:
greps cannot prove a policy is correct, so passing it is not a substitute for 3c.

**Verification status:** the Android sandbox has no `supabase` CLI and no Docker daemon, so
`supabase test db` cannot run in it. The migration and this suite were instead executed against
a real PostgreSQL 17.12 with a stand-in for the Supabase objects (`auth.users`, `auth.uid()`,
the API roles, a non-superuser `postgres` owner) and pgTAP's `plan`/`is`/`ok`/`throws_ok`/
`finish` replaced by a local shim:

- the migration applies cleanly as a non-superuser `postgres`, including the ownership
  assertion in step 6;
- all 62 assertions pass;
- six deliberate regressions are caught (INSERT grant, permissive select policy, forced RLS,
  dropped `updated_at` trigger, table-wide UPDATE grant, EXECUTE on the normalization function),
  so the suite is not vacuous;
- the backfill produces one normalized profile per pre-existing user.

Still required before merge: the authoritative `supabase start && supabase test db` run against
the linked development project, recorded in the pull request. The stub harness matched Supabase's
role layout but cannot prove behaviour of the real platform (pgbouncer, PostgREST, GoTrue).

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
