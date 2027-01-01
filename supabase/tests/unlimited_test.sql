-- Run: sh supabase/tests/run.sh unlimited_test.sql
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
insert into public.coin_items (item, kind, title, price) values ('cape_a', 'cape', 'A', 250), ('cape_b', 'cape', 'B', 250), ('cape_c', 'cape', 'C', 250), ('cape_d', 'cape', 'D', 250);
\i supabase/migrations/20270101000000_coins_unlimited.sql

insert into auth.users (id, email) values ('00000000-0000-0000-0000-0000000000a1', 'a@example.com'), ('00000000-0000-0000-0000-0000000000b2', 'b@example.com');
set role authenticated;
select set_config('request.jwt.claim.sub', '00000000-0000-0000-0000-0000000000a1', false);
select * from public.me_coins_open();
select set_config('request.jwt.claim.sub', '00000000-0000-0000-0000-0000000000b2', false);
select * from public.me_coins_open();
reset role;
update public.coin_wallets set unlimited = true where user_id = '00000000-0000-0000-0000-0000000000a1';

set role authenticated;
select set_config('request.jwt.claim.sub', '00000000-0000-0000-0000-0000000000a1', false);
do $$ declare i text; begin
  assert public.me_coins_unlimited(), 'a is unlimited';
  assert (select count(*) from public.me_coins_lineup()) = 5, 'sees all that is sold';
  for i in select item from public.me_coins_lineup() loop
    assert (select result from public.me_coins_buy(i)) = 'ok', 'takes ' || i;
  end loop;
  assert (select balance from public.me_coins_open()) = 300, 'paid nothing';
  assert (select result from public.me_coins_buy('cape_a')) = 'owned', 'once';
  assert (select result from public.me_coins_buy('aqua_crown')) = 'not_today', 'not what is no longer sold';
end $$;
select set_config('request.jwt.claim.sub', '00000000-0000-0000-0000-0000000000b2', false);
do $$ declare i record; begin
  assert not public.me_coins_unlimited(), 'b is not';
  assert (select count(*) from public.me_coins_lineup()) = 3, 'b sees three';
  select * into i from public.me_coins_lineup() where price <= 300 limit 1;
  assert (select balance from public.me_coins_buy(i.item)) = 300 - i.price, 'b pays';
  begin update public.coin_wallets set unlimited = true; assert false, 'b may not switch it on';
  exception when insufficient_privilege then null; end;
end $$;
select set_config('request.jwt.claim.sub', '', false);
do $$ begin assert not public.me_coins_unlimited(), 'nobody is not'; end $$;
reset role;
set role anon;
do $$ begin perform public.me_coins_unlimited(); assert false, 'not for anon'; exception when insufficient_privilege then null; end $$;
reset role;
\echo unlimited: ok
