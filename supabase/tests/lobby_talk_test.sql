-- Run: sh supabase/tests/run.sh lobby_talk_test.sql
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
\i supabase/migrations/20261230000000_fenix_online.sql
\i supabase/migrations/20261231000000_lobby_talk.sql
-- it can run twice
\set ON_ERROR_STOP on
set client_min_messages = warning;
\i supabase/migrations/20261231000000_lobby_talk.sql

-- 1 hosts 2 and 3 (who are not each other's friends); 4 is a friend of 1 outside; 5 is a stranger
create function pg_temp.u(n integer) returns uuid language sql immutable as $$ select ('00000000-0000-0000-0000-00000000000' || n)::uuid $$;
create function pg_temp.be(n integer) returns void language sql as $$ select set_config('request.jwt.claim.sub', pg_temp.u(n)::text, false) $$;
create function pg_temp.texts(j jsonb) returns text language sql as $$ select coalesce(string_agg((m->>'from') || ':' || (m->>'body'), ',' order by (m->>'id')::bigint), '') from jsonb_array_elements(j->'mail') m $$;
insert into auth.users (id) select pg_temp.u(n) from generate_series(1, 5) n;
do $$ declare n integer; begin
  for n in 1..5 loop perform pg_temp.be(n); assert public.profile_update('Player_' || n, 'tide', true) = 'ok'; end loop;
end $$;
insert into public.friends (a, b) select pg_temp.u(1), pg_temp.u(n) from generate_series(2, 4) n;

set role anon;
do $$ begin perform public.lobby_say('hi'); raise exception 'anon may not'; exception when insufficient_privilege then null; end $$;
do $$ begin perform public.lobby_mail(0); raise exception 'anon may not'; exception when insufficient_privilege then null; end $$;
set role authenticated;
do $$ begin perform * from public.lobby_notes; raise exception 'table is closed'; exception when insufficient_privilege then null; end $$;
select set_config('request.jwt.claim.sub', '', false);
do $$ begin assert public.lobby_say('hi') = 'refused' and public.lobby_mail(0) is null, 'signed out'; end $$;
select pg_temp.be(1);
do $$ begin
  assert public.lobby_say('hi') = 'alone', 'nobody to talk to';
  assert public.lobby_signal(pg_temp.u(2), 'x') = 'alone', 'nobody to call';
  assert public.lobby_mail(0)->'mail' = '[]', 'nothing';
  assert public.lobby_invite(pg_temp.u(2)) = 'sent' and public.lobby_invite(pg_temp.u(3)) = 'sent';
end $$;
select pg_temp.be(2); do $$ begin assert public.lobby_answer(pg_temp.u(1), true) = 'joined'; end $$;

-- chat: everyone in the lobby reads it, you too
do $$ begin
  assert public.lobby_say(E'  hello\n\tyou  ') = 'ok';
  assert public.lobby_say('   ') = 'bad' and public.lobby_say(null) = 'bad' and public.lobby_say(repeat('a', 201)) = 'bad', 'empty or too long';
  assert public.lobby_say(repeat('ก', 200)) = 'ok', '200 letters in any language';
end $$;
select pg_temp.be(1);
do $$ declare j jsonb; begin
  j := public.lobby_mail(0);
  assert jsonb_array_length(j->'mail') = 2 and j->'mail'->0->>'body' = 'hello you' and j->'mail'->0->>'kind' = 'chat' and j->'mail'->0->>'from' = pg_temp.u(2)::text, j::text;
  assert public.lobby_mail((j->>'last')::bigint)->'mail' = '[]', 'each once';
end $$;
-- who comes later doesn't read what was said before
reset role; update public.lobby_notes set created_at = now() - interval '5 seconds'; set role authenticated;
select pg_temp.be(3); do $$ begin
  assert public.lobby_answer(pg_temp.u(1), true) = 'joined';
  assert public.lobby_mail(0)->'mail' = '[]', 'not from before';
end $$;
-- a call note reaches one person only
select pg_temp.be(2); do $$ begin
  assert public.lobby_signal(pg_temp.u(3), 'offer') = 'ok', 'in the same lobby, friends or not';
  assert public.lobby_signal(pg_temp.u(4), 'offer') = 'alone' and public.lobby_signal(pg_temp.u(2), 'offer') = 'alone', 'not outside, not yourself';
  assert public.lobby_signal(pg_temp.u(3), repeat('a', 16001)) = 'bad', 'too long';
end $$;
select pg_temp.be(3); do $$ begin assert pg_temp.texts(public.lobby_mail(0)) = pg_temp.u(2) || ':offer', 'for 3'; end $$;
select pg_temp.be(1); do $$ begin assert public.lobby_mail(0)::text not like '%offer%', 'not for 1'; end $$;
select pg_temp.be(4); do $$ begin assert public.lobby_mail(0)->'mail' = '[]' and public.lobby_say('let me in') = 'alone', 'outside'; end $$;
-- blocked: neither reads the other
select pg_temp.be(3); do $$ begin assert public.friend_block(pg_temp.u(2)) is not null; end $$;
select pg_temp.be(2); do $$ begin assert public.lobby_say('still me') = 'ok'; assert public.lobby_signal(pg_temp.u(3), 'x') = 'alone'; end $$;
select pg_temp.be(3); do $$ begin assert public.lobby_mail(0)::text not like '%still me%', 'blocked'; end $$;
-- whoever leaves takes their words along, and the host leaving clears it all
select pg_temp.be(2); do $$ begin assert public.lobby_leave(); end $$;
reset role; do $$ begin assert not exists (select 1 from public.lobby_notes where from_id = pg_temp.u(2) or to_id = pg_temp.u(2)), '2 left'; end $$; set role authenticated;
select pg_temp.be(3); do $$ begin assert public.lobby_say('bye') = 'ok'; end $$;
select pg_temp.be(1); do $$ begin assert public.lobby_leave(); end $$;
reset role; do $$ begin assert (select count(*) from public.lobby_notes) = 0, 'over'; end $$; set role authenticated;
-- not too much: 20 lines of chat a minute, and reading has its own count
do $$ begin assert public.lobby_invite(pg_temp.u(4)) = 'sent'; end $$;
select pg_temp.be(4); do $$ begin assert public.lobby_answer(pg_temp.u(1), true) = 'joined'; end $$;
do $$ declare n integer; begin
  for n in 1..20 loop assert public.lobby_say('n' || n) = 'ok', n::text; end loop;
  assert public.lobby_say('one more') = 'slow_down';
  for n in 1..70 loop assert public.lobby_mail(0) is not null; end loop;
  assert public.lobby_beat(null, null, null) is not null, 'reading does not use up the rest';
end $$;
reset role; update public.lobby_talk set reads = 120; set role authenticated;
do $$ begin assert public.lobby_mail(0) is null, 'a flood of reading'; end $$;
-- old notes go
reset role; update public.lobby_talk set reads = 0; update public.lobby_notes set created_at = now() - interval '31 minutes'; set role authenticated;
do $$ begin assert public.lobby_mail(0)->'mail' = '[]'; assert public.lobby_signal(pg_temp.u(1), 'x') = 'ok'; end $$;
reset role; do $$ begin assert (select count(*) from public.lobby_notes) = 1, 'swept'; end $$; set role authenticated;
-- deleting the account takes everything along
do $$ begin assert public.account_delete(); end $$;
reset role; do $$ begin assert (select count(*) from public.lobby_notes) = 0 and not exists (select 1 from public.lobby_talk where user_id = pg_temp.u(4)); end $$;
\echo LOBBY TALK TESTS PASSED
