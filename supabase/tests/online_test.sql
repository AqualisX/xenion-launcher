-- Run: sh supabase/tests/run.sh online_test.sql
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
-- it can run twice
\set ON_ERROR_STOP on
set client_min_messages = warning;
\i supabase/migrations/20261230000000_fenix_online.sql

-- five people: 1 hosts; 2, 3, 4, 5 are friends of 1; 2 and 3 are not friends of each other
create function pg_temp.u(n integer) returns uuid language sql immutable as $$ select ('00000000-0000-0000-0000-00000000000' || n)::uuid $$;
create function pg_temp.be(n integer) returns void language sql as $$ select set_config('request.jwt.claim.sub', pg_temp.u(n)::text, false) $$;
insert into auth.users (id) select pg_temp.u(n) from generate_series(1, 6) n;
do $$ declare n integer; begin
  for n in 1..6 loop perform pg_temp.be(n); assert public.profile_update('Player_' || n, 'tide', true) = 'ok'; end loop;
end $$;
insert into public.friends (a, b) select pg_temp.u(1), pg_temp.u(n) from generate_series(2, 5) n;

set role anon;
do $$ begin
  assert public.fenix_online() = 0, 'nobody yet';
  assert public.fenix_online('nonsense') = 0, 'a bad key is not counted';
  assert public.fenix_online(repeat('a', 32)) = 1, 'one';
  assert public.fenix_online(repeat('a', 32)) = 1, 'the same app is one';
  assert public.fenix_online(repeat('b', 32)) = 2, 'two';
end $$;
do $$ begin perform public.lobby_leave(); raise exception 'anon may not'; exception when insufficient_privilege then null; end $$;
do $$ begin perform * from public.app_open; raise exception 'table is closed'; exception when insufficient_privilege then null; end $$;
reset role;
update public.app_open set open_until = now() - interval '1 second' where k = extensions.digest(repeat('a', 32), 'sha256');
do $$ begin assert public.fenix_online() = 1, 'closed apps drop out'; end $$;
update public.coin_limits set window_ = now(), count_ = 600 where k = 'app_open';
do $$ begin assert public.fenix_online(repeat('c', 32)) = 1, 'a flood is not counted'; end $$;

set role authenticated;
-- signed out
select set_config('request.jwt.claim.sub', '', false);
do $$ begin
  assert public.settings_get() is null and public.settings_put('{}') = 0, 'settings need a user';
  assert public.profile_card() is null and public.badges_sync('{}') is null, 'profile needs a user';
  assert public.lobby_invite(pg_temp.u(2)) = 'refused' and public.lobby_beat(null, null, null) is null, 'lobby needs a user';
end $$;

-- settings
select pg_temp.be(1);
do $$ begin
  assert public.settings_get() is null, 'none yet';
  assert public.settings_put('[1]') = 0, 'only an object';
  assert public.settings_put(jsonb_build_object('x', repeat('y', 300000))) = 0, 'not too big';
  assert public.settings_put('{"launcher.json":"{}"}') = 1, 'first';
  assert public.settings_put('{"launcher.json":"{\"a\":1}"}') = 2, 'second';
  assert public.settings_get()->'data'->>'launcher.json' = '{"a":1}', 'the newest comes back';
end $$;
select pg_temp.be(2);
do $$ begin assert public.settings_get() is null, 'not someone else''s'; end $$;

-- badges: the app's own kind on its word, the server's kind only when true
do $$ declare b jsonb; begin
  b := public.badges_sync(array['first_flight', 'wardrobe', 'nonsense']);
  assert b @> '[{"id":"first_flight"}]' and b @> '[{"id":"named"}]' and b @> '[{"id":"first_friend"}]', 'got';
  assert not b @> '[{"id":"wardrobe"}]' and not b @> '[{"id":"nonsense"}]', 'cannot be claimed';
end $$;
-- profile
do $$ declare c jsonb; begin
  assert public.profile_style('fenix', 'ember', 'gold', E' hello\nthere ', array['named', 'wardrobe', 'named']) = 'ok', 'style';
  c := public.profile_card();
  assert c->>'about' = 'hello there', 'about is one line: ' || (c->>'about');
  assert c->'shown' = '["named"]', 'only badges you have, once: ' || (c->>'shown');
  assert public.profile_style('nope', 'ember', 'gold', '', '{}') = 'bad', 'bad picture';
  assert public.profile_style(null, 'ember', 'gold', '', '{}') = 'bad', 'no picture';
  assert public.profile_style('fenix', 'ember', 'gold', repeat('x', 121), '{}') = 'bad', 'too long';
  assert public.profile_game('Steve', repeat('ab', 32), true), 'game';
  assert public.profile_card()->>'mc_name' = 'Steve' and (public.profile_card()->>'slim')::boolean, 'game kept';
  assert public.profile_game('no spaces', 'zz', null), 'odd values become nothing';
  assert public.profile_card()->>'mc_name' is null and public.profile_card()->>'skin' is null, 'dropped';
  assert public.profile_card(pg_temp.u(1))->>'name' = 'Player_1', 'a friend';
  assert public.profile_card(pg_temp.u(3)) is null, 'not a stranger';
  assert not public.profile_card() ? 'friend_code', 'no friend code on the card';
end $$;
-- a request shows less than a friend does
select pg_temp.be(6);
do $$ begin assert public.friend_request('Player_2') = 'sent'; end $$;
select pg_temp.be(2);
do $$ declare f jsonb; begin
  select x into f from jsonb_array_elements(public.friends_cards()) x where x->>'state' = 'incoming';
  assert f->'card'->>'name' = 'Player_6' and not f->'card' ? 'about', 'a request has no about';
  select x into f from jsonb_array_elements(public.friends_cards()) x where x->>'state' = 'friend';
  assert f->'card' ? 'about' and f->'lobby' = 'null', 'a friend has';
end $$;

-- lobby
select pg_temp.be(1);
do $$ begin
  assert public.lobby_beat(null, null, null)->'members' = '[]', 'alone: no lobby';
  assert public.lobby_invite(pg_temp.u(6)) = 'not_friend', 'friends only';
  assert public.lobby_invite(pg_temp.u(2)) = 'sent' and public.lobby_invite(pg_temp.u(2)) = 'already', 'once';
  assert public.lobby_invite(pg_temp.u(3)) = 'sent' and public.lobby_invite(pg_temp.u(4)) = 'sent' and public.lobby_invite(pg_temp.u(5)) = 'sent', 'the rest';
  assert (select x->>'lobby' from jsonb_array_elements(public.friends_cards()) x where x->>'id' = pg_temp.u(2)::text) = 'asked', 'asked';
end $$;
reset role;
insert into public.coin_wallets (user_id, balance) values (pg_temp.u(2), 0);
insert into public.coin_owned (wallet_id, item, price) select id, 'cape_ember', 0 from public.coin_wallets where user_id = pg_temp.u(2);
set role authenticated;
select pg_temp.be(2);
do $$ declare b jsonb; me jsonb; begin
  b := public.lobby_beat('mark', 'vampire', array['cape_ember', 'vampire_wings']);
  assert b->'invites'->0->>'name' = 'Player_1' and b->'members' = '[]', 'invited';
  assert public.lobby_answer(pg_temp.u(3), true) = 'gone', 'not from others';
  assert public.lobby_answer(pg_temp.u(1), true) = 'joined', 'joined';
  assert public.lobby_answer(pg_temp.u(1), true) = 'gone', 'an invite is used once';
  b := public.lobby_beat('mark', 'vampire', array['cape_ember', 'vampire_wings']);
  assert jsonb_array_length(b->'members') = 2 and b->>'host' = pg_temp.u(1)::text, 'two here';
  me := b->'members'->1;
  assert me->'wear' = '["cape_ember"]' and me->>'cape' = 'mark' and me->'gloves' = 'null', 'only what you own: ' || me::text;
  assert public.lobby_invite(pg_temp.u(1)) = 'not_host', 'guests do not invite';
  assert public.badges_sync('{}') @> '[{"id":"party"}]' and public.badges_sync('{}') @> '[{"id":"dressed_up"}]', 'party badge';
end $$;
select pg_temp.be(3); do $$ begin assert public.lobby_answer(pg_temp.u(1), true) = 'joined'; end $$;
select pg_temp.be(4); do $$ begin assert public.lobby_answer(pg_temp.u(1), true) = 'joined'; end $$;
select pg_temp.be(5);
do $$ begin
  assert public.lobby_answer(pg_temp.u(1), true) = 'full', 'four at most';
end $$;
select pg_temp.be(1);
do $$ begin
  assert public.lobby_invite(pg_temp.u(5)) = 'full', 'full for the host too';
  assert public.badges_sync('{}') @> '[{"id":"full_lobby"}]', 'full lobby badge';
  assert public.lobby_remove(pg_temp.u(4)) and not public.lobby_remove(pg_temp.u(4)), 'asked to leave';
  assert public.friend_remove(pg_temp.u(3)), 'no longer friends';
  assert jsonb_array_length(public.lobby_beat(null, null, null)->'members') = 2, 'and not in the lobby';
end $$;
-- an app that closed drops out; when the host's closes, the lobby is over
reset role; update public.lobby_members set here_until = now() - interval '1 second' where user_id = pg_temp.u(1); set role authenticated;
select pg_temp.be(2);
do $$ declare b jsonb; begin
  b := public.lobby_beat(null, null, null);
  assert b->'members' = '[]' and b->>'host' is null, 'over: ' || b::text;
end $$;
-- the host leaves
select pg_temp.be(1); do $$ begin assert public.lobby_invite(pg_temp.u(2)) in ('sent', 'already'); end $$;
select pg_temp.be(2); do $$ begin assert public.lobby_answer(pg_temp.u(1), true) = 'joined'; end $$;
select pg_temp.be(1); do $$ begin assert public.lobby_leave(); end $$;
select pg_temp.be(2); do $$ begin assert public.lobby_beat(null, null, null)->'members' = '[]', 'closed'; end $$;
-- old invites run out
select pg_temp.be(1); do $$ begin assert public.lobby_invite(pg_temp.u(5)) = 'sent'; end $$;
reset role; update public.lobby_invites set created_at = now() - interval '11 minutes'; set role authenticated;
select pg_temp.be(5); do $$ begin
  assert public.lobby_beat(null, null, null)->'invites' = '[]', 'run out';
  assert public.lobby_answer(pg_temp.u(1), true) = 'gone', 'too late';
end $$;
-- calls are limited
reset role; update public.social_calls set window_ = now(), count_ = 60; set role authenticated;
do $$ begin assert public.lobby_beat(null, null, null) is null and public.settings_put('{}') = 0, 'limited'; end $$;

-- the Shop sells the new things; three a day
reset role;
do $$ begin
  assert (select count(*) from public.coin_items where active and kind in ('cape', 'aura')) = 8, 'eight new';
  assert (select count(distinct l.item) from generate_series(0, 60) d, public.coin_lineup_for(date '2027-01-01' + d) l) = 9, 'all come round';
end $$;
-- pictures: your own folder only
set role authenticated;
select pg_temp.be(2);
insert into storage.objects (bucket_id, name) values ('avatars', pg_temp.u(2) || '/avatar.webp');
do $$ begin insert into storage.objects (bucket_id, name) values ('avatars', pg_temp.u(1) || '/avatar.webp'); raise exception 'not theirs'; exception when insufficient_privilege then null; end $$;
select pg_temp.be(1); do $$ begin assert (select count(*) from storage.objects) = 1, 'a friend sees it'; end $$;
select pg_temp.be(3); do $$ begin assert (select count(*) from storage.objects) = 0, 'a stranger does not'; end $$;

-- deleting the account takes everything along
select pg_temp.be(1); do $$ begin assert public.account_delete(); end $$;
reset role;
do $$ begin
  assert (select count(*) from public.app_settings) = 0 and (select count(*) from public.badges_got where user_id = pg_temp.u(1)) = 0
     and (select count(*) from public.lobby_members where host = pg_temp.u(1)) = 0 and (select count(*) from public.social_calls where user_id = pg_temp.u(1)) = 0, 'gone';
end $$;
\echo ONLINE TESTS PASSED
