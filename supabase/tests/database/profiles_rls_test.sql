-- Slice 4 database tests: public.profiles, trigger atomicity, privileges and RLS.
--
-- Run against a real PostgreSQL with the Supabase `auth` schema:
--   supabase start && supabase test db          (authoritative)
--   psql -v ON_ERROR_STOP=1 -f this-file        (containerised fallback)
--
-- Everything runs inside one transaction and is rolled back, so the suite is safe
-- to run against a development project. It has NOT been executed in the Android
-- sandbox: see docs/SUPABASE-SETUP.md for the verification status.

begin;

create schema if not exists extensions;
create extension if not exists pgtap with schema extensions;

-- pgTAP must stay callable while a restricted role is active, so assertions can
-- be made from inside `set local role`. Both grants are rolled back with the rest.
grant usage on schema extensions to public;
grant execute on all functions in schema extensions to public;

select plan(62);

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
    '23514',
    'a profile failure propagates to the auth.users insert'
);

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
-- 6. Privileges: PUBLIC and anon expose nothing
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
-- 7. Policies: select and update only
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
-- 8. RLS as an authenticated user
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

select throws_ok($$ select * from public.profiles $$, '42501',
    'anon cannot select profiles even without a filter');
select throws_ok(
    $$ insert into public.profiles (id, display_name)
       values ('bbbbbbbb-2222-4222-8222-222222222222', 'x') $$,
    '42501', 'anon cannot insert profiles');
select throws_ok(
    $$ update public.profiles set display_name = 'x' $$,
    '42501', 'anon cannot update profiles');
select throws_ok($$ delete from public.profiles $$, '42501',
    'anon cannot delete profiles');

reset role;

set local role authenticated;

select throws_ok(
    $$ insert into public.profiles (id, display_name)
       values ('bbbbbbbb-2222-4222-8222-222222222222', 'x') $$,
    '42501', 'an authenticated user cannot insert profiles');
select throws_ok($$ delete from public.profiles $$, '42501',
    'an authenticated user cannot delete profiles');
select throws_ok(
    $$ update public.profiles set created_at = now() $$,
    '42501', 'created_at cannot be written by a client');
select throws_ok(
    $$ update public.profiles set updated_at = now() $$,
    '42501', 'updated_at cannot be written by a client');
select throws_ok(
    $$ update public.profiles set id = 'bbbbbbbb-2222-4222-8222-222222222222' $$,
    '42501', 'the row id cannot be reassigned by a client');

reset role;

-- ===========================================================================
-- 9. updated_at is maintained by the database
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
-- 10. Deleting the user removes the profile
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
