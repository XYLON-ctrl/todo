-- Slice 4 database tests: public.profiles, trigger atomicity, privileges and RLS.
--
-- Authoritative run: the local Supabase stack, as in docs/SUPABASE-SETUP.md §3c:
--   supabase start
--   supabase db reset
--   docker exec supabase_db_todo psql -U supabase_admin -d postgres \
--     -c "grant supabase_auth_admin to postgres;"
--   supabase test db
-- Section 6 inserts as `supabase_auth_admin`, which the pgTAP runner (role `postgres`)
-- cannot switch to without that membership; `db reset` removes it again.
--
-- Everything runs inside one transaction and is rolled back, so the suite leaves no
-- data behind. Run it only against a local stack or a disposable database: it creates
-- a `pgtap` extension and injects a temporary `check (false)` constraint.
--
-- Execution status: 71/71 assertions pass under the real pgTAP extension on a local
-- Supabase stack (CLI 3.8.0, PostgreSQL 17.12, GoTrue v2.200.0, 2026-12-25). An earlier
-- 62-assertion revision was also run through a custom PostgreSQL harness (PostgreSQL 17
-- binaries, stand-in `auth` schema, shims for plan/is/ok/throws_ok/finish); that harness
-- is not maintained and cannot prove pgTAP semantics — it missed the two defects listed
-- in docs/PHASE1-AUTH.md.

begin;

create schema if not exists extensions;
create extension if not exists pgtap with schema extensions;

-- pgTAP must stay callable while a restricted role is active, so assertions can be
-- made from inside `set local role`. Both grants are rolled back with the rest.
--
-- Only functions this session owns are granted: a Supabase `extensions` schema also
-- holds platform functions owned by supabase_admin, and `grant execute on all
-- functions` fails on them. pgTAP's own functions are executable by PUBLIC by
-- PostgreSQL default, so this loop is a safety net for stacks that revoked it.
grant usage on schema extensions to public;

do $$
declare
    target record;
begin
    for target in
        select p.oid::regprocedure as signature
          from pg_proc p
         where p.pronamespace = 'extensions'::regnamespace
           and p.proowner = current_user::regrole
    loop
        execute format('grant execute on function %s to public', target.signature);
    end loop;
end;
$$;

select plan(71);

-- ===========================================================================
-- 1. Ownership: SECURITY DEFINER must run as the owner of public.profiles
-- ===========================================================================
select is(
    (select proowner from pg_proc where oid = 'public.handle_new_user()'::regprocedure),
    (select relowner from pg_class where oid = 'public.profiles'::regclass),
    'handle_new_user() is owned by the owner of public.profiles'
);

select is(
    (select prosecdef from pg_proc where oid = 'public.handle_new_user()'::regprocedure),
    true,
    'handle_new_user() is SECURITY DEFINER'
);

select is(
    (select relforcerowsecurity from pg_class where oid = 'public.profiles'::regclass),
    false,
    'public.profiles does not force RLS, so the owner can insert profiles'
);

-- PostgreSQL 17 writes `search_path=""` where older versions write `search_path=`, so the
-- assertion strips both the key and the quoting instead of matching one exact spelling.
select ok(
    exists (
        select 1
          from pg_proc p, unnest(p.proconfig) as setting
         where p.oid = 'public.handle_new_user()'::regprocedure
           and btrim(replace(setting, 'search_path=', ''), '"') = ''
    ),
    'handle_new_user() pins an empty search_path'
);

select is(
    (select relowner::regrole::text from pg_class where oid = 'public.profiles'::regclass)
        in ('anon', 'authenticated'),
    false,
    'public.profiles is not owned by an API role'
);

-- ===========================================================================
-- 2. Signup creates the profile in the same transaction
-- ===========================================================================
insert into auth.users (instance_id, id, aud, role, email, raw_app_meta_data, raw_user_meta_data)
values (
    '00000000-0000-0000-0000-000000000000',
    'aaaaaaaa-1111-4111-8111-111111111111',
    'authenticated', 'authenticated', 'ada@example.com',
    '{"provider":"email"}', '{"display_name":"  Ada  "}'
);

select is(
    (select count(*)::int from public.profiles
      where id = 'aaaaaaaa-1111-4111-8111-111111111111'),
    1,
    'signup creates exactly one profile row'
);

select is(
    (select display_name from public.profiles
      where id = 'aaaaaaaa-1111-4111-8111-111111111111'),
    'Ada',
    'signup stores the trimmed display name'
);

-- ===========================================================================
-- 3. Normalization applied by the trigger
-- ===========================================================================
insert into auth.users (instance_id, id, aud, role, email, raw_app_meta_data, raw_user_meta_data)
values
    ('00000000-0000-0000-0000-000000000000', 'bbbbbbbb-2222-4222-8222-222222222222',
     'authenticated', 'authenticated', 'plain@example.com', '{}', '{"display_name":"Grace"}'),
    ('00000000-0000-0000-0000-000000000000', 'cccccccc-3333-4333-8333-333333333333',
     'authenticated', 'authenticated', 'blank@example.com', '{}', '{"display_name":"   "}'),
    ('00000000-0000-0000-0000-000000000000', 'dddddddd-4444-4444-8444-444444444444',
     'authenticated', 'authenticated', 'empty@example.com', '{}', '{"display_name":""}'),
    ('00000000-0000-0000-0000-000000000000', 'eeeeeeee-5555-4555-8555-555555555555',
     'authenticated', 'authenticated', 'control@example.com', '{}',
     jsonb_build_object('display_name', E'Ada\u0007Lovelace')),
    ('00000000-0000-0000-0000-000000000000', 'ffffffff-6666-4666-8666-666666666666',
     'authenticated', 'authenticated', 'long@example.com', '{}',
     jsonb_build_object('display_name', repeat('x', 100))),
    ('00000000-0000-0000-0000-000000000000', '11111111-7777-4777-8777-777777777777',
     'authenticated', 'authenticated', 'number@example.com', '{}', '{"display_name":42}'),
    ('00000000-0000-0000-0000-000000000000', '22222222-8888-4888-8888-888888888888',
     'authenticated', 'authenticated', 'object@example.com', '{}', '{"display_name":{"a":1}}'),
    ('00000000-0000-0000-0000-000000000000', '33333333-9999-4999-8999-999999999999',
     'authenticated', 'authenticated', 'array@example.com', '{}', '{"display_name":["a"]}'),
    ('00000000-0000-0000-0000-000000000000', '44444444-aaaa-4aaa-8aaa-aaaaaaaaaaaa',
     'authenticated', 'authenticated', 'nokey@example.com', '{}', '{}'),
    ('00000000-0000-0000-0000-000000000000', '55555555-bbbb-4bbb-8bbb-bbbbbbbbbbbb',
     'authenticated', 'authenticated', 'nometa@example.com', '{}', null);

select is(
    (select display_name from public.profiles where id = 'bbbbbbbb-2222-4222-8222-222222222222'),
    'Grace',
    'a plain name is stored unchanged'
);

select is(
    (select display_name from public.profiles where id = 'cccccccc-3333-4333-8333-333333333333'),
    null,
    'a whitespace-only name is stored as NULL'
);

select is(
    (select display_name from public.profiles where id = 'dddddddd-4444-4444-8444-444444444444'),
    null,
    'an empty name is stored as NULL'
);

select is(
    (select display_name from public.profiles where id = 'eeeeeeee-5555-4555-8555-555555555555'),
    'AdaLovelace',
    'control characters are removed'
);

select is(
    (select char_length(display_name) from public.profiles
      where id = 'ffffffff-6666-4666-8666-666666666666'),
    60,
    'an over-long name is truncated to 60 characters'
);

select is(
    (select display_name from public.profiles where id = '11111111-7777-4777-8777-777777777777'),
    null,
    'a JSON number is ignored'
);

select is(
    (select display_name from public.profiles where id = '22222222-8888-4888-8888-888888888888'),
    null,
    'a JSON object is ignored'
);

select is(
    (select display_name from public.profiles where id = '33333333-9999-4999-8999-999999999999'),
    null,
    'a JSON array is ignored'
);

select is(
    (select display_name from public.profiles where id = '44444444-aaaa-4aaa-8aaa-aaaaaaaaaaaa'),
    null,
    'missing metadata key yields NULL'
);

select is(
    (select display_name from public.profiles where id = '55555555-bbbb-4bbb-8bbb-bbbbbbbbbbbb'),
    null,
    'NULL metadata yields NULL'
);

-- Trigger and backfill call the same function: the stored value must equal it.
select is(
    (select display_name from public.profiles where id = 'eeeeeeee-5555-4555-8555-555555555555'),
    public.display_name_from_metadata(jsonb_build_object('display_name', E'Ada\u0007Lovelace')),
    'trigger output matches public.display_name_from_metadata'
);

select is(
    (select display_name from public.profiles where id = 'ffffffff-6666-4666-8666-666666666666'),
    public.display_name_from_metadata(jsonb_build_object('display_name', repeat('x', 100))),
    'trigger truncation matches public.display_name_from_metadata'
);

-- ===========================================================================
-- 4. Normalization function used by the backfill
-- ===========================================================================
-- The JSON escape is deliberate: it exercises jsonb's \u decoding. The expected value is
-- written as the character itself, because a plain (non-E) literal would keep the escape.
select is(
    public.display_name_from_metadata('{"display_name":"  Jos\u00e9  "}'),
    'José',
    'the function trims and keeps multi-byte characters'
);

select is(
    public.display_name_from_metadata('{"display_name":42}'),
    null,
    'the function rejects non-string values'
);

select is(
    public.display_name_from_metadata(null),
    null,
    'the function returns NULL for NULL metadata (STRICT)'
);

select is(
    char_length(public.display_name_from_metadata(jsonb_build_object('display_name', repeat('y', 100)))),
    60,
    'the function enforces the 60-character ceiling'
);

-- ===========================================================================
-- 5. Atomicity: a failing trigger must abort the auth.users insert
-- ===========================================================================
alter table public.profiles
    add constraint test_force_failure check (false) not valid;

select throws_ok(
    $$ insert into auth.users (instance_id, id, aud, role, email, raw_app_meta_data, raw_user_meta_data)
       values ('00000000-0000-0000-0000-000000000000', '66666666-cccc-4ccc-8ccc-cccccccccccc',
               'authenticated', 'authenticated', 'atomic@example.com', '{}', '{"display_name":"Atomic"}') $$,
    '23514', null, 'a profile failure propagates to the auth.users insert');

select is(
    (select count(*)::int from auth.users where id = '66666666-cccc-4ccc-8ccc-cccccccccccc'),
    0,
    'the failed signup leaves no auth.users row'
);

select is(
    (select count(*)::int from public.profiles where id = '66666666-cccc-4ccc-8ccc-cccccccccccc'),
    0,
    'the failed signup leaves no profile row'
);

alter table public.profiles drop constraint test_force_failure;

insert into auth.users (instance_id, id, aud, role, email, raw_app_meta_data, raw_user_meta_data)
values ('00000000-0000-0000-0000-000000000000', '66666666-cccc-4ccc-8ccc-cccccccccccc',
        'authenticated', 'authenticated', 'atomic@example.com', '{}', '{"display_name":"Atomic"}');

select is(
    (select count(*)::int from public.profiles where id = '66666666-cccc-4ccc-8ccc-cccccccccccc'),
    1,
    'signup succeeds once the injected failure is removed'
);

-- ===========================================================================
-- 6. The SECURITY DEFINER boundary: signup as the role GoTrue actually uses
-- ===========================================================================
-- The migration exists so that an INSERT into auth.users performed by
-- supabase_auth_admin still creates a profile. supabase_auth_admin owns the auth
-- schema and holds nothing on public.profiles. Inserting as postgres (the migration
-- runner, and the owner of public.profiles) would prove nothing about that boundary,
-- so this section switches role for the insert itself.
select ok(
    pg_has_role(current_user, 'supabase_auth_admin', 'MEMBER'),
    'the test runner may switch to supabase_auth_admin'
);

set local role supabase_auth_admin;

select is(
    current_user::text,
    'supabase_auth_admin',
    'the statements below really run as supabase_auth_admin'
);

select is(
    has_table_privilege(current_user, 'public.profiles', 'INSERT'),
    false,
    'supabase_auth_admin holds no direct INSERT privilege on public.profiles'
);

select is(
    has_table_privilege(current_user, 'public.profiles', 'SELECT'),
    false,
    'supabase_auth_admin cannot read public.profiles either'
);

insert into auth.users (instance_id, id, aud, role, email, raw_app_meta_data, raw_user_meta_data)
values (
    '00000000-0000-0000-0000-000000000000',
    '77777777-dddd-4ddd-8ddd-dddddddddddd',
    'authenticated', 'authenticated', 'definer@example.com',
    '{"provider":"email"}', '{"display_name":"Definer"}'
);

reset role;

select is(
    (select count(*)::int from auth.users where id = '77777777-dddd-4ddd-8ddd-dddddddddddd'),
    1,
    'supabase_auth_admin can create the auth user'
);

select is(
    (select display_name from public.profiles where id = '77777777-dddd-4ddd-8ddd-dddddddddddd'),
    'Definer',
    'the profile is created although the inserting role had no privileges on it'
);

-- Same boundary, failing path. The constraint is injected by the table owner, before
-- the role switch, so the failure happens inside the definer's INSERT and must abort
-- the auth.users insert as well.
alter table public.profiles
    add constraint test_force_definer_failure check (false) not valid;

set local role supabase_auth_admin;

select throws_ok(
    $$ insert into auth.users (instance_id, id, aud, role, email, raw_app_meta_data, raw_user_meta_data)
       values ('00000000-0000-0000-0000-000000000000', '88888888-eeee-4eee-8eee-eeeeeeeeeeee',
               'authenticated', 'authenticated', 'definer-atomic@example.com', '{}', '{"display_name":"Atomic"}') $$,
    '23514', null, 'a profile failure aborts a signup performed by supabase_auth_admin');

reset role;

alter table public.profiles drop constraint test_force_definer_failure;

select is(
    (select count(*)::int from auth.users where id = '88888888-eeee-4eee-8eee-eeeeeeeeeeee'),
    0,
    'the failed signup by supabase_auth_admin leaves no auth.users row'
);

select is(
    (select count(*)::int from public.profiles where id = '88888888-eeee-4eee-8eee-eeeeeeeeeeee'),
    0,
    'the failed signup by supabase_auth_admin leaves no profile row'
);

-- ===========================================================================
-- 7. Privileges: PUBLIC and anon expose nothing
-- ===========================================================================
select is(
    (select count(*)::int from information_schema.table_privileges
      where table_schema = 'public' and table_name = 'profiles' and grantee = 'PUBLIC'),
    0,
    'PUBLIC holds no table privilege on public.profiles'
);

select is(
    (select count(*)::int from information_schema.column_privileges
      where table_schema = 'public' and table_name = 'profiles' and grantee = 'PUBLIC'),
    0,
    'PUBLIC holds no column privilege on public.profiles'
);

select is(has_table_privilege('anon', 'public.profiles', 'SELECT'), false,
    'anon cannot select profiles');
select is(has_table_privilege('anon', 'public.profiles', 'INSERT'), false,
    'anon cannot insert profiles');
select is(has_table_privilege('anon', 'public.profiles', 'UPDATE'), false,
    'anon cannot update profiles');
select is(has_table_privilege('anon', 'public.profiles', 'DELETE'), false,
    'anon cannot delete profiles');

select is(has_table_privilege('authenticated', 'public.profiles', 'SELECT'), true,
    'authenticated can select profiles');
select is(has_table_privilege('authenticated', 'public.profiles', 'INSERT'), false,
    'authenticated cannot insert profiles');
select is(has_table_privilege('authenticated', 'public.profiles', 'DELETE'), false,
    'authenticated cannot delete profiles');
select is(has_table_privilege('authenticated', 'public.profiles', 'UPDATE'), false,
    'authenticated has no table-wide update privilege');
select is(has_column_privilege('authenticated', 'public.profiles', 'display_name', 'UPDATE'), true,
    'authenticated can update display_name only');
select is(has_column_privilege('authenticated', 'public.profiles', 'id', 'UPDATE'), false,
    'authenticated cannot update id');
select is(has_column_privilege('authenticated', 'public.profiles', 'created_at', 'UPDATE'), false,
    'authenticated cannot update created_at');
select is(has_column_privilege('authenticated', 'public.profiles', 'updated_at', 'UPDATE'), false,
    'authenticated cannot update updated_at');

select is(
    has_function_privilege('anon', 'public.display_name_from_metadata(jsonb)', 'EXECUTE'),
    false,
    'anon cannot execute the normalization function (no RPC exposure)'
);
select is(
    has_function_privilege('authenticated', 'public.handle_new_user()', 'EXECUTE'),
    false,
    'authenticated cannot execute the trigger function'
);

select is(has_schema_privilege('anon', 'public', 'USAGE'), true,
    'anon keeps schema usage for PostgREST');
select is(has_schema_privilege('anon', 'public', 'CREATE'), false,
    'anon cannot create objects in public');

-- ===========================================================================
-- 8. Policies: select and update only
-- ===========================================================================
select is(
    (select count(*)::int from pg_policy
      where polrelid = 'public.profiles'::regclass and polcmd = 'r'),
    1,
    'exactly one SELECT policy exists'
);

select is(
    (select count(*)::int from pg_policy
      where polrelid = 'public.profiles'::regclass and polcmd in ('a', 'd')),
    0,
    'no INSERT or DELETE policy exists'
);

-- ===========================================================================
-- 9. RLS as an authenticated user
-- ===========================================================================
set local request.jwt.claims =
    '{"sub":"aaaaaaaa-1111-4111-8111-111111111111","role":"authenticated"}';
set local role authenticated;

select is(
    (select count(*)::int from public.profiles),
    1,
    'a full table scan returns only the caller row'
);

select is(
    (select count(*)::int from public.profiles
      where id = 'bbbbbbbb-2222-4222-8222-222222222222'),
    0,
    'the caller cannot see another user profile'
);

update public.profiles set display_name = 'Ada Updated'
 where id = 'aaaaaaaa-1111-4111-8111-111111111111';

reset role;

select is(
    (select display_name from public.profiles
      where id = 'aaaaaaaa-1111-4111-8111-111111111111'),
    'Ada Updated',
    'the caller can update their own display name'
);

set local role authenticated;

update public.profiles set display_name = 'Hijacked'
 where id = 'bbbbbbbb-2222-4222-8222-222222222222';

reset role;

select is(
    (select display_name from public.profiles
      where id = 'bbbbbbbb-2222-4222-8222-222222222222'),
    'Grace',
    'updating another user profile changes nothing'
);

-- Expired or missing session is a client-side concern; at the database level an
-- anonymous caller must be stopped by privileges.
set local role anon;

select throws_ok(
    $$ select * from public.profiles $$,
    '42501', null,
    'anon cannot select profiles even without a filter');
select throws_ok(
    $$ insert into public.profiles (id, display_name)
       values ('bbbbbbbb-2222-4222-8222-222222222222', 'x') $$,
    '42501', null, 'anon cannot insert profiles');
select throws_ok(
    $$ update public.profiles set display_name = 'x' $$,
    '42501', null, 'anon cannot update profiles');
select throws_ok($$ delete from public.profiles $$, '42501', null, 'anon cannot delete profiles');

reset role;

set local role authenticated;

select throws_ok(
    $$ insert into public.profiles (id, display_name)
       values ('bbbbbbbb-2222-4222-8222-222222222222', 'x') $$,
    '42501', null, 'an authenticated user cannot insert profiles');
select throws_ok(
    $$ delete from public.profiles $$,
    '42501', null,
    'an authenticated user cannot delete profiles');
select throws_ok(
    $$ update public.profiles set created_at = now() $$,
    '42501', null, 'created_at cannot be written by a client');
select throws_ok(
    $$ update public.profiles set updated_at = now() $$,
    '42501', null, 'updated_at cannot be written by a client');
select throws_ok(
    $$ update public.profiles set id = 'bbbbbbbb-2222-4222-8222-222222222222' $$,
    '42501', null, 'the row id cannot be reassigned by a client');

reset role;

-- ===========================================================================
-- 10. updated_at is maintained by the database
-- ===========================================================================
update public.profiles
   set updated_at = now() - interval '1 day'
 where id = 'aaaaaaaa-1111-4111-8111-111111111111';

set local role authenticated;

update public.profiles set display_name = 'Ada Again'
 where id = 'aaaaaaaa-1111-4111-8111-111111111111';

reset role;

select ok(
    (select updated_at > now() - interval '1 minute' from public.profiles
      where id = 'aaaaaaaa-1111-4111-8111-111111111111'),
    'updated_at is overwritten by the trigger, not by the backdated value'
);

-- ===========================================================================
-- 11. Deleting the user removes the profile
-- ===========================================================================
delete from auth.users where id = 'bbbbbbbb-2222-4222-8222-222222222222';

select is(
    (select count(*)::int from public.profiles
      where id = 'bbbbbbbb-2222-4222-8222-222222222222'),
    0,
    'deleting the auth user cascades to the profile'
);

select * from finish();

rollback;
