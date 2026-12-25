#!/bin/sh
# Creates the two database roles and the database. Safe to run again.
# Needs: DB_NAME, DB_OWNER_PASSWORD, DB_APP_PASSWORD. Extra arguments go to psql.
set -eu
psql -v ON_ERROR_STOP=1 -v db="$DB_NAME" -v owner_pw="$DB_OWNER_PASSWORD" -v app_pw="$DB_APP_PASSWORD" "$@" <<'SQL'
select 'create role retailviya_owner login' where not exists (select from pg_roles where rolname = 'retailviya_owner') \gexec
select 'create role retailviya_app login' where not exists (select from pg_roles where rolname = 'retailviya_app') \gexec
alter role retailviya_owner password :'owner_pw';
alter role retailviya_app password :'app_pw';
select format('create database %I owner retailviya_owner', :'db') where not exists (select from pg_database where datname = :'db') \gexec
SQL
