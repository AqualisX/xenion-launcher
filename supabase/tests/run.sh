#!/bin/sh
# Runs one SQL test file against a fresh local database (Postgres 16): sh supabase/tests/run.sh accounts_test.sql
set -e
cd "$(dirname "$0")/../.."
su postgres -c "dropdb --if-exists aqtest && createdb aqtest"
su postgres -c "psql -X -q -v ON_ERROR_STOP=1 -d aqtest -f supabase/tests/$1"
