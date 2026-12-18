-- Run: psql -v ON_ERROR_STOP=1 -d <empty db> -f supabase/tests/accounts_test.sql (from the repo root)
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

insert into auth.users (id, email) values ('00000000-0000-0000-0000-0000000000a1', 'a@example.com');
\set s1 '\'1111111111111111111111111111111111111111111111111111111111111111\''
\set s2 '\'2222222222222222222222222222222222222222222222222222222222222222\''

-- two device wallets: 300 each, the second owns the gloves and earned 100 today; the first 50
select * from public.coins_open(:s1);
select * from public.coins_open(:s2);
select public.coins_redeem(:s2, 'vampire_gloves');
update public.coin_wallets set earned_day = (now() at time zone 'utc')::date, earned_today = 50 where secret_hash = extensions.digest(:s1, 'sha256');
update public.coin_wallets set earned_day = (now() at time zone 'utc')::date, earned_today = 100 where secret_hash = extensions.digest(:s2, 'sha256');

set role authenticated;
-- without a signed-in user nothing comes back
do $$ begin
  assert (select count(*) from public.me_coins_open()) = 0, 'me_coins_open needs a user';
  assert public.account_link_wallet('1111111111111111111111111111111111111111111111111111111111111111')->>'result' = 'none', 'link needs a user';
end $$;
select set_config('request.jwt.claim.sub', '00000000-0000-0000-0000-0000000000a1', false);
do $$
declare r record;
begin
  assert public.account_link_wallet('1111111111111111111111111111111111111111111111111111111111111111')->>'result' = 'linked', 'first wallet links';
  select * into r from public.me_coins_open();
  assert r.balance = 300, 'linked balance ' || r.balance;
  assert public.account_link_wallet('2222222222222222222222222222222222222222222222222222222222222222')->>'result' = 'merged', 'second wallet merges';
  select * into r from public.me_coins_open();
  assert r.balance = 600, 'merged balance ' || r.balance;
  assert 'vampire_gloves' = any (r.owned), 'merged items';
  assert r.earned_today = 100, 'cap kept: ' || r.earned_today;
  assert public.account_link_wallet('2222222222222222222222222222222222222222222222222222222222222222')->>'result' = 'none', 'gone after merge';
  assert (select result from public.me_coins_buy('aqua_crown')) = 'not_today', 'not in lineup';
  assert (select result from public.me_coins_buy('vampire_wings')) = 'ok', 'buys wings';
  assert (select balance from public.me_coins_open()) = 0, 'paid 600';
  assert (select result from public.me_coins_buy('vampire_wings')) = 'owned', 'owned once';
  assert public.me_coins_redeem('vampire_gloves') = 'owned', 'gloves already owned';
  assert (select count(*) from public.me_coins_beat()) = 1, 'beat works';
end $$;
reset role;
do $$ begin
  assert (select count(*) from public.coin_wallets where secret_hash = extensions.digest('2222222222222222222222222222222222222222222222222222222222222222', 'sha256')) = 0, 'device wallet 2 deleted';
end $$;
set role authenticated;
do $$ begin
  assert public.account_delete(), 'delete';
end $$;
reset role;
do $$ begin
  assert (select count(*) from auth.users) = 0, 'user deleted';
  assert (select count(*) from public.coin_wallets) = 0, 'wallet deleted';
  assert (select count(*) from public.coin_owned) = 0, 'items deleted';
end $$;
\echo ACCOUNTS TESTS PASSED
