-- Run: sh supabase/tests/run.sh discord_test.sql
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
\i supabase/migrations/20270101000000_coins_unlimited.sql
\i supabase/migrations/20270102000000_discord.sql

create table public.t (k text primary key, v text);
grant all on public.t to authenticated, service_role;
insert into auth.users (id, email) select ('00000000-0000-0000-0000-0000000000' || x)::uuid, x || '@example.com' from unnest(array['a1', 'b2', 'c3']) x;
create function public.as_(p text) returns void language sql as $$ select set_config('request.jwt.claim.sub', '00000000-0000-0000-0000-0000000000' || p, false); $$;

set role authenticated;
select public.as_('a1');
do $$ begin
  perform public.me_coins_open(); assert not public.me_discord(), 'not linked yet';
  insert into public.t values ('old', public.me_discord_code()), ('a', public.me_discord_code());
  assert (select v from public.t where k = 'a') ~ '^[A-HJ-NP-Z2-9]{8}$', 'a code';
  begin perform public.discord_link('111111111111111111', 'x'); assert false, 'the app is not the bot'; exception when insufficient_privilege then null; end;
  begin perform public.discord_gift_new(500, 500, 1); assert false, 'no gifts from the app'; exception when insufficient_privilege then null; end;
  begin perform 1 from public.discord_links; assert false, 'no reading'; exception when insufficient_privilege then null; end;
end $$;
select public.as_('b2');
do $$ begin perform public.me_coins_open(); insert into public.t values ('b', public.me_discord_code()); end $$;
select public.as_('c3');
do $$ begin insert into public.t values ('c', public.me_discord_code()); end $$;
reset role;
set role anon;
do $$ begin perform public.me_discord_code(); assert false, 'signed in only'; exception when insufficient_privilege then null; end $$;
do $$ begin perform public.discord_daily('111111111111111111'); assert false, 'bot only'; exception when insufficient_privilege then null; end $$;
reset role;

set role service_role;
do $$
declare
  c text := (select v from public.t where k = 'a'); b text := (select v from public.t where k = 'b');
  fresh text := ((extract(epoch from now() - interval '1 day') * 1000 - 1420070400000)::bigint::numeric * 4194304)::text;
  r jsonb; g jsonb; i integer;
begin
  assert public.discord_link('111111111111111111', (select v from public.t where k = 'old')) ->> 'result' = 'bad_code', 'only the newest code';
  assert public.discord_link('111111111111111111', '') ->> 'result' = 'bad_code', 'empty';
  assert public.discord_link(fresh, c) ->> 'result' = 'new_discord', 'a Discord account from yesterday waits';
  assert public.discord_link('333333333333333333', (select v from public.t where k = 'c')) ->> 'result' = 'no_wallet', 'no wallet yet';
  assert public.discord_daily('111111111111111111') ->> 'result' = 'not_linked', 'not linked';
  assert public.discord_me('111111111111111111') is null, 'nothing to show';
  r := public.discord_link('111111111111111111', lower(substr(c, 1, 4) || '-' || substr(c, 5)));
  assert r ->> 'result' = 'ok' and (r ->> 'bonus')::int = 100, 'links, small letters and a dash are fine: ' || r;
  assert public.discord_link('111111111111111111', b) ->> 'result' = 'already', 'one Fenix ID for a Discord account';
  assert public.discord_link('222222222222222222', c) ->> 'result' = 'bad_code', 'a code works once';
  assert (public.discord_me('111111111111111111') ->> 'balance')::int = 400, '300 + 100';
  r := public.discord_daily('111111111111111111');
  assert r ->> 'result' = 'ok' and (r ->> 'coins')::int = 25 and (r ->> 'balance')::int = 425, 'first day: ' || r;
  assert public.discord_daily('111111111111111111') ->> 'result' = 'today', 'once a day';
  -- unlinking and linking elsewhere pays nothing again
  assert public.discord_unlink('111111111111111111') and not public.discord_unlink('111111111111111111'), 'undone once';
  r := public.discord_link('111111111111111111', b);
  assert r ->> 'result' = 'ok' and (r ->> 'bonus')::int = 0, 'no second bonus for the Discord account: ' || r;
  assert public.discord_daily('111111111111111111') ->> 'result' = 'today', 'nor a second daily';
  -- gifts
  assert public.discord_gift_new(501, 1, 1) is null and public.discord_gift_new(5, 0, 1) is null and public.discord_gift_new(5, 1, 999) is null, 'limits';
  g := public.discord_gift_new(50, 1, 1);
  assert public.discord_gift_take('222222222222222222', (g ->> 'id')::uuid) ->> 'result' = 'not_linked', 'link first';
  r := public.discord_gift_take('111111111111111111', (g ->> 'id')::uuid);
  assert r ->> 'result' = 'ok' and (r ->> 'coins')::int = 50 and (r ->> 'left')::int = 0, 'gift: ' || r;
  assert public.discord_gift_take('111111111111111111', (g ->> 'id')::uuid) ->> 'result' = 'had', 'once each';
  assert public.discord_gift_take('111111111111111111', gen_random_uuid()) ->> 'result' = 'over', 'no such gift';
  for i in 1..9 loop assert public.discord_gift_new(1, 1, 1) is not null, 'gift ' || i; end loop;
  assert public.discord_gift_new(1, 1, 1) is null, 'ten a day';
  for i in 1..10 loop assert public.discord_link('444444444444444444', 'ZZZZZZZZ') ->> 'result' = 'bad_code', 'try ' || i; end loop;
  assert public.discord_link('444444444444444444', 'ZZZZZZZZ') ->> 'result' = 'slow_down', 'guessing stops';
  assert public.discord_config_set('announced', 'build-1') and not public.discord_config_set('announced', 'build-1'), 'once';
  assert public.discord_config_get() ->> 'announced' = 'build-1', 'kept';
  assert public.discord_turn('setup_at') and not public.discord_turn('setup_at'), 'one turn a minute';
end $$;
reset role;

-- the other Fenix ID of a Discord account that links again, gifts that are full, days in a row
set role authenticated;
select public.as_('a1');
do $$ begin assert not public.me_discord(), 'a is free again'; insert into public.t values ('a2', public.me_discord_code()); end $$;
reset role;
set role service_role;
do $$ declare r jsonb; begin
  r := public.discord_link('222222222222222222', (select v from public.t where k = 'a2'));
  assert r ->> 'result' = 'ok' and (r ->> 'bonus')::int = 0, 'no second bonus for the Fenix ID: ' || r;
  assert public.discord_daily('222222222222222222') ->> 'result' = 'today', 'nor a second daily for it';
end $$;
reset role;
do $$ declare r jsonb; d text := '222222222222222222'; n integer; v integer; begin
  for n in 2..8 loop
    delete from public.discord_paid where what like 'daily:%';
    update public.discord_links set last_day = (now() at time zone 'utc')::date - 1, streak = n - 1 where discord_id = d;
    r := public.discord_daily(d); v := least(50, 20 + 5 * n);
    assert (r ->> 'coins')::int = v and (r ->> 'streak')::int = n, 'day ' || n || ': ' || r;
  end loop;
  delete from public.discord_paid where what like 'daily:%';
  update public.discord_links set last_day = (now() at time zone 'utc')::date - 3 where discord_id = d;
  assert (public.discord_me(d) ->> 'streak')::int = 0, 'a missed day shows';
  assert (public.discord_daily(d) ->> 'streak')::int = 1, 'and starts again';
  insert into public.discord_gifts (id, coins, people, taken, until_) values ('00000000-0000-0000-0000-00000000000f', 5, 2, 2, now() + interval '1 hour'),
    ('00000000-0000-0000-0000-00000000000e', 5, 2, 0, now() - interval '1 hour');
  assert public.discord_gift_take(d, '00000000-0000-0000-0000-00000000000f') ->> 'result' = 'gone', 'all taken';
  assert public.discord_gift_take(d, '00000000-0000-0000-0000-00000000000e') ->> 'result' = 'over', 'too late';
  -- deleting the account removes the link
  delete from auth.users where id = '00000000-0000-0000-0000-0000000000a1';
  assert public.discord_me(d) is null and (select count(*) from public.discord_links) = 1, 'gone with the account';
end $$;
\echo discord: ok
