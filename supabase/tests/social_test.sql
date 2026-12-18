-- Run: sh supabase/tests/run.sh social_test.sql
\set QUIET on
\i supabase/tests/_prelude.sql
\i supabase/migrations/20261210000000_aqualis_players.sql
\i supabase/migrations/20261217000000_aqualis_gloves.sql
\i supabase/migrations/20261218000000_aqua_coins.sql
\i supabase/migrations/20261219000000_aqualis_wear.sql
\i supabase/migrations/20261220000000_redeem_gloves.sql
\i supabase/migrations/20261221000000_close_wear_items.sql
\i supabase/migrations/20261222000000_vampire_wings.sql
\i supabase/migrations/20261223000000_accounts.sql
\i supabase/migrations/20261223000100_social.sql

insert into auth.users (id) values
  ('00000000-0000-0000-0000-0000000000a1'), ('00000000-0000-0000-0000-0000000000b2'), ('00000000-0000-0000-0000-0000000000c3');
create function pg_temp.as_user(u text) returns void language sql as $$ select set_config('request.jwt.claim.sub', u, false) $$;
\set A '\'00000000-0000-0000-0000-0000000000a1\''
\set B '\'00000000-0000-0000-0000-0000000000b2\''
\set C '\'00000000-0000-0000-0000-0000000000c3\''

set role authenticated;
-- signed out: nothing
do $$ begin
  assert public.profile_me() is null, 'profile needs a user';
  assert (select count(*) from public.friends_list()) = 0, 'list needs a user';
end $$;

select pg_temp.as_user(:B);
do $$ begin
  assert public.profile_update('Bee_2', 'aurora', true) = 'ok', 'B name';
  assert length(public.profile_me()->>'friend_code') = 8, 'code made';
end $$;
select pg_temp.as_user(:C);
do $$ begin assert public.profile_update('Cee_3', 'tide', true) = 'ok', 'C name'; end $$;

select pg_temp.as_user(:A);
do $$
declare code_b text;
begin
  assert public.profile_me()->>'name' is null, 'new profile has no name';
  assert public.profile_update('ab', 'tide', true) = 'bad_name', 'short name';
  assert public.profile_update('Xeno_F1', 'sunset!', true) = 'bad_banner', 'bad banner';
  assert public.profile_update('Xeno_F1', 'abyss', true) = 'ok', 'A name';
  assert public.friend_request('Xeno_F1') = 'not_found', 'not yourself';
  assert public.friend_request('nobody_here') = 'not_found', 'unknown name';
  reset role;
  select friend_code into code_b from public.profiles where user_id = '00000000-0000-0000-0000-0000000000b2';
  set role authenticated;
  assert public.friend_request(lower(code_b)) = 'sent', 'by code (any case)';
  assert public.friend_request('bee_2') = 'already', 'asked already';
end $$;

select pg_temp.as_user(:C);
do $$ begin
  assert public.profile_update('XENO_f1', 'tide', true) = 'name_taken', 'name taken ignoring case';
end $$;

select pg_temp.as_user(:B);
do $$
declare r record;
begin
  select * into r from public.friends_list() where name = 'Xeno_F1';
  assert r.state = 'incoming', 'B sees incoming: ' || coalesce(r.state, 'none');
  assert public.friend_respond(r.id, true), 'B accepts';
end $$;

select pg_temp.as_user(:A);
do $$
declare r record;
begin
  select * into r from public.friends_list() where name = 'Bee_2';
  assert r.state = 'friend' and not r.online, 'A sees friend offline';
  assert public.presence_beat('1.21.11', 'play.example.net'), 'A beats';
end $$;

select pg_temp.as_user(:B);
do $$
declare r record;
begin
  select * into r from public.friends_list() where name = 'Xeno_F1';
  assert r.state = 'friend' and r.online and r.version = '1.21.11' and r.server = 'play.example.net', 'B sees A playing';
  assert r.banner = 'abyss', 'banner shown';
end $$;

-- a raw IP is never stored; a second beat within 30 s is ignored
reset role;
update public.presence set updated_at = now() - interval '1 minute';
set role authenticated;
select pg_temp.as_user(:A);
do $$ begin assert public.presence_beat('1.21.11', '192.168.1.5'); end $$;
reset role;
do $$ begin assert (select server from public.presence where user_id = '00000000-0000-0000-0000-0000000000a1') is null, 'ip not stored'; end $$;
set role authenticated;

-- hiding activity: shown offline
select pg_temp.as_user(:A);
do $$ begin assert public.profile_update('Xeno_F1', 'abyss', false) = 'ok', 'hide'; end $$;
select pg_temp.as_user(:B);
do $$ begin assert not (select online from public.friends_list() where name = 'Xeno_F1'), 'hidden = offline'; end $$;

-- banners: friends see them, others don't
reset role;
insert into storage.objects (bucket_id, name, owner) values ('banners', '00000000-0000-0000-0000-0000000000a1/banner.webp', '00000000-0000-0000-0000-0000000000a1');
set role authenticated;
select pg_temp.as_user(:B);
do $$ begin assert (select count(*) from storage.objects where bucket_id = 'banners') = 1, 'friend sees banner'; end $$;
select pg_temp.as_user(:C);
do $$ begin assert (select count(*) from storage.objects where bucket_id = 'banners') = 0, 'stranger does not'; end $$;
do $$ begin
  begin
    insert into storage.objects (bucket_id, name) values ('banners', '00000000-0000-0000-0000-0000000000a1/banner.webp');
    assert false, 'wrote into another user''s folder';
  exception when insufficient_privilege then null;
  end;
end $$;

-- blocks: C blocks A; A's request to C looks like "not found"
do $$ declare a uuid := '00000000-0000-0000-0000-0000000000a1'; begin assert public.friend_block(a), 'C blocks A'; end $$;
select pg_temp.as_user(:A);
do $$ begin assert public.friend_request('Cee_3') = 'not_found', 'blocked looks unknown'; end $$;

-- rate limit: the 21st request in a day
reset role;
update public.profiles set req_day = (now() at time zone 'utc')::date, req_count = 20 where user_id = '00000000-0000-0000-0000-0000000000a1';
set role authenticated;
do $$ begin assert public.friend_request('Bee_2') = 'slow_down', '21st'; end $$;

-- removing a friend, then deleting the account removes everything
select pg_temp.as_user(:B);
do $$ declare a uuid := '00000000-0000-0000-0000-0000000000a1'; begin assert public.friend_remove(a), 'remove'; end $$;
select pg_temp.as_user(:A);
do $$ begin assert (select count(*) from public.friends_list() where state = 'friend') = 0, 'no friends left'; end $$;
do $$ begin assert public.account_delete(), 'delete A'; end $$;
reset role;
do $$ begin
  assert (select count(*) from public.profiles where user_id = '00000000-0000-0000-0000-0000000000a1') = 0, 'profile gone';
  assert (select count(*) from public.presence) = 0, 'presence gone';
  assert (select count(*) from public.blocks) = 0, 'block on A gone';
end $$;
\echo SOCIAL TESTS PASSED
