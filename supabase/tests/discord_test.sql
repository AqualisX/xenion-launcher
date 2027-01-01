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
\i supabase/migrations/20270103000000_discord_news_only.sql

do $$ begin
  assert (select count(*) from pg_proc where proname like 'me\_discord%' or proname like 'discord\_%') = 3, 'only the notes and the once-a-minute';
  assert (select count(*) from pg_tables where tablename like 'discord\_%') = 1, 'only the notes';
end $$;

set role authenticated;
do $$ begin
  begin perform public.discord_config_get(); assert false, 'not for the app'; exception when insufficient_privilege then null; end;
  begin perform public.discord_config_set('news', '1'); assert false, 'not for the app'; exception when insufficient_privilege then null; end;
  begin perform public.discord_turn('news_turn'); assert false, 'not for the app'; exception when insufficient_privilege then null; end;
end $$;
reset role;

set role service_role;
do $$ begin
  assert public.discord_config_set('announced', 'build-1') and not public.discord_config_set('announced', 'build-1'), 'said once';
  assert public.discord_config_get() ->> 'announced' = 'build-1';
  assert public.discord_turn('news_turn') and not public.discord_turn('news_turn'), 'once a minute';
end $$;
\echo discord: ok
