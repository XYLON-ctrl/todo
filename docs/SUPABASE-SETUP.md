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

SQL lives in `supabase/migrations/`. Apply with either:

```bash
# with the Supabase CLI linked to the project
supabase link --project-ref <project-ref>
supabase db push
```

or paste the migration into the dashboard SQL editor and run it. Verify afterwards that
`public.profiles` has RLS enabled and that only `select`/`update` policies exist.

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
- Never commit `.env`, `supabase/.temp`, service-role keys, or Gradle properties with values.
- Every table the app touches needs RLS enabled and a policy scoped to `auth.uid()`; a table
  without RLS is a data leak, not a bug.
