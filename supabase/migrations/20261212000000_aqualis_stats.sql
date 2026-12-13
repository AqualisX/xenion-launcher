-- Counts for the Discord bot's /online: how many opted-in players were seen lately.
-- Numbers only, no names. Only the service role (the bot's edge function) may call it.
create or replace function public.aqualis_stats()
returns table (day bigint, week bigint)
language sql
stable
security definer
set search_path = ''
as $$
    select count(*) filter (where last_seen > now() - interval '24 hours'),
           count(*) filter (where last_seen > now() - interval '7 days')
      from public.aqualis_players;
$$;

revoke all on function public.aqualis_stats() from public;
revoke execute on function public.aqualis_stats() from anon, authenticated;
grant execute on function public.aqualis_stats() to service_role;
