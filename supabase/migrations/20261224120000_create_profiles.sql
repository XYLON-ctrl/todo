-- Slice 4: public.profiles, its trigger, privileges and row-level security.
--
-- Deterministic by design: no `if not exists`, no `or replace`, no `drop ... if exists`.
-- A conflicting object must abort the migration instead of silently keeping an
-- incompatible definition. This file is NOT rerunnable; see docs/SUPABASE-SETUP.md.
--
-- Object order matters: the table must exist before the normalization function is
-- used, and the trigger must exist only once the table and function are in place,
-- because a failing trigger blocks every new signup.

-- 1. Table -------------------------------------------------------------------
create table public.profiles (
    id           uuid primary key references auth.users (id) on delete cascade,
    display_name text,
    created_at   timestamptz not null default now(),
    updated_at   timestamptz not null default now(),
    constraint profiles_display_name_length
        check (display_name is null or char_length(display_name) between 1 and 60)
);

comment on table public.profiles is
    'One row per auth.users row: created by trigger, deleted by cascade.';
comment on column public.profiles.display_name is
    'User-editable display name; blank input is stored as NULL, never as an empty string.';

-- 2. Single source of truth for display-name normalization -------------------
-- Accepts a JSON string only; removes control characters; trims; caps at 60
-- characters; converts the empty result to NULL. The trigger and the backfill
-- both call this function, so the two paths cannot drift apart.
create function public.display_name_from_metadata(metadata jsonb)
returns text
language sql
immutable
strict
set search_path = ''
as $$
    select nullif(
        btrim(
            left(
                btrim(
                    regexp_replace(metadata ->> 'display_name', '[[:cntrl:]]', '', 'g')
                ),
                60
            )
        ),
        ''
    )
    where jsonb_typeof(metadata -> 'display_name') = 'string';
$$;

comment on function public.display_name_from_metadata(jsonb) is
    'Normalizes auth.users.raw_user_meta_data into a stored display name.';

-- 3. updated_at is owned by the database -------------------------------------
create function public.set_updated_at()
returns trigger
language plpgsql
security invoker
set search_path = ''
as $$
begin
    new.updated_at := now();
    return new;
end;
$$;

create trigger profiles_set_updated_at
    before update on public.profiles
    for each row
    execute function public.set_updated_at();

-- 4. Profile creation on signup ----------------------------------------------
-- SECURITY DEFINER: the INSERT into auth.users is executed by supabase_auth_admin,
-- which holds no privileges on public.profiles. The function must therefore run as
-- an owner that may write the table and that is exempt from its RLS policies.
--
-- No exception handler: a failure aborts the auth.users insert, so an account can
-- never exist without its profile. The failed attempt leaves no user row, so the
-- client can simply retry the same signup.
create function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    insert into public.profiles (id, display_name)
    values (new.id, public.display_name_from_metadata(new.raw_user_meta_data));
    return new;
end;
$$;

create trigger on_auth_user_created
    after insert on auth.users
    for each row
    execute function public.handle_new_user();

-- 5. Backfill users created before this migration ----------------------------
-- Same function, same input column as the trigger: no second copy of the rules.
insert into public.profiles (id, display_name)
select u.id, public.display_name_from_metadata(u.raw_user_meta_data)
from auth.users u;

-- 6. Ownership ---------------------------------------------------------------
-- The definer must be the owner of public.profiles: a table owner bypasses that
-- table's RLS policies (unless RLS is forced), which is exactly the privilege the
-- insert needs. Asserting it here means a deployment from a role that would
-- produce a different owner fails loudly instead of breaking the first signup.
do $$
declare
    profiles_owner oid;
    function_owner oid;
    forced_rls boolean;
begin
    select relowner, relforcerowsecurity
      into profiles_owner, forced_rls
      from pg_class
     where oid = 'public.profiles'::regclass;

    select proowner
      into function_owner
      from pg_proc
     where oid = 'public.handle_new_user()'::regprocedure;

    if function_owner <> profiles_owner then
        raise exception
            'handle_new_user() owner (%) differs from public.profiles owner (%); the SECURITY DEFINER insert would fail or bypass RLS unintentionally',
            function_owner::regrole, profiles_owner::regrole;
    end if;

    if forced_rls then
        raise exception
            'public.profiles has forced row level security; the definer could not insert profiles';
    end if;

    if profiles_owner::regrole::text in ('anon', 'authenticated') then
        raise exception 'public.profiles must not be owned by %', profiles_owner::regrole;
    end if;
end;
$$;

-- 7. Table and column privileges ---------------------------------------------
-- PUBLIC is revoked explicitly: Supabase grants on new public tables through
-- PUBLIC as well as through anon/authenticated, so revoking the two roles alone
-- would leave the table reachable.
revoke all on table public.profiles from public, anon, authenticated;

grant select on table public.profiles to authenticated;
grant update (display_name) on table public.profiles to authenticated;

-- 8. Function privileges -----------------------------------------------------
-- Without these revokes PostgREST would expose display_name_from_metadata as a
-- callable RPC endpoint for anonymous callers. Trigger functions are fired by the
-- system, not through role-checked calls, so revoking does not stop them firing.
revoke all on function public.display_name_from_metadata(jsonb) from public, anon, authenticated;
revoke all on function public.handle_new_user() from public, anon, authenticated;
revoke all on function public.set_updated_at() from public, anon, authenticated;

-- 9. Row level security ------------------------------------------------------
alter table public.profiles enable row level security;

create policy profiles_select_own on public.profiles
    for select
    to authenticated
    using ((select auth.uid()) = id);

create policy profiles_update_own on public.profiles
    for update
    to authenticated
    using ((select auth.uid()) = id)
    with check ((select auth.uid()) = id);

-- No INSERT or DELETE policy, and no grant for either: profiles are created by
-- the trigger and removed by the auth.users cascade.

-- PostgREST caches the schema; make the new table visible immediately.
notify pgrst, 'reload schema';
