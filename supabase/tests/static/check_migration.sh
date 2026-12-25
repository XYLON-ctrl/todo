#!/usr/bin/env bash
# Static checks on the Slice 4 migration.
#
# Supplementary only: these greps catch a deleted revoke or a reintroduced
# `if not exists`, but they cannot prove a policy is correct. The security gate is
# supabase/tests/database/profiles_rls_test.sql on a real PostgreSQL.
set -uo pipefail

root=$(cd "$(dirname "$0")/../../.." && pwd)
migration="$root/supabase/migrations/20261224120000_create_profiles.sql"
tests="$root/supabase/tests/database/profiles_rls_test.sql"

# Comments describe the rules, so they must not satisfy or trip a check.
sql=$(mktemp)
trap 'rm -f "$sql"' EXIT
grep -v -E '^[[:space:]]*--' "$migration" >"$sql"

failures=0

require() {
    local pattern=$1 description=$2
    if ! grep -qF -- "$pattern" "$sql"; then
        echo "FAIL  missing: $description"
        failures=$((failures + 1))
    fi
}

forbid() {
    local pattern=$1 description=$2
    if grep -qF -- "$pattern" "$sql"; then
        echo "FAIL  forbidden: $description"
        failures=$((failures + 1))
    fi
}

# --- required security properties ------------------------------------------
require "create table public.profiles" "profiles table is created"
require "references auth.users (id) on delete cascade" "profiles cascade with the user"
require "check (display_name is null or char_length(display_name) between 1 and 60)" \
    "display_name length constraint"
require "create function public.display_name_from_metadata(metadata jsonb)" \
    "single normalization function"
require "set search_path = ''" "empty search_path"
require "security definer" "trigger runs as its owner"
require "after insert on auth.users" "trigger fires on signup"
require "revoke all on table public.profiles from public, anon, authenticated" \
    "PUBLIC and API roles are revoked"
require "grant select on table public.profiles to authenticated" "authenticated may read"
require "grant update (display_name) on table public.profiles to authenticated" \
    "authenticated may update display_name only"
require "revoke all on function public.handle_new_user() from public, anon, authenticated" \
    "trigger function is not callable"
require "revoke all on function public.display_name_from_metadata(jsonb) from public, anon, authenticated" \
    "normalization function is not callable (no RPC exposure)"
require "alter table public.profiles enable row level security" "RLS enabled"
require "using ((select auth.uid()) = id)" "select policy scoped to the caller"
require "with check ((select auth.uid()) = id)" "update policy cannot reassign id"
require "notify pgrst, 'reload schema'" "PostgREST schema reload"
require "handle_new_user() owner (%) differs from public.profiles owner" \
    "ownership is asserted at migration time"

# --- forbidden patterns -----------------------------------------------------
forbid "grant insert" "INSERT must not be granted"
forbid "grant delete" "DELETE must not be granted"
forbid "to anon" "no privilege may target anon"
forbid "if not exists" "migration must be deterministic, not idempotent"
forbid "or replace" "migration must not silently redefine objects"
forbid "drop trigger if exists" "migration must not paper over existing triggers"
forbid "when others" "the trigger must propagate failures"
forbid "on conflict" "conflicts must surface, not be ignored"

# --- trigger and backfill share one normalization path ---------------------
trigger_calls=$(grep -c "public.display_name_from_metadata(new.raw_user_meta_data)" "$sql")
backfill_calls=$(grep -c "public.display_name_from_metadata(u.raw_user_meta_data)" "$sql")
if [ "$trigger_calls" -ne 1 ]; then
    echo "FAIL  trigger must call display_name_from_metadata exactly once (found $trigger_calls)"
    failures=$((failures + 1))
fi
if [ "$backfill_calls" -ne 1 ]; then
    echo "FAIL  backfill must call display_name_from_metadata exactly once (found $backfill_calls)"
    failures=$((failures + 1))
fi

# --- the pgTAP suite still covers each approved case ------------------------
for case in \
    "handle_new_user() is owned by the owner of public.profiles" \
    "a profile failure propagates to the auth.users insert" \
    "the failed signup leaves no auth.users row" \
    "trigger output matches public.display_name_from_metadata" \
    "PUBLIC holds no table privilege" \
    "anon cannot select profiles even without a filter" \
    "authenticated cannot insert profiles" \
    "the test runner may switch to supabase_auth_admin" \
    "supabase_auth_admin holds no direct INSERT privilege on public.profiles" \
    "the profile is created although the inserting role had no privileges on it" \
    "a profile failure aborts a signup performed by supabase_auth_admin" \
    "the failed signup by supabase_auth_admin leaves no auth.users row" \
    "the caller cannot see another user profile" \
    "updating another user profile changes nothing" \
    "updated_at is overwritten by the trigger"
do
    if ! grep -qF -- "$case" "$tests"; then
        echo "FAIL  pgTAP case missing: $case"
        failures=$((failures + 1))
    fi
done

if [ "$failures" -ne 0 ]; then
    echo "static migration checks: $failures failure(s)"
    exit 1
fi

echo "static migration checks: OK"
