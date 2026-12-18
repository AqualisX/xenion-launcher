-- Shop items others can see, plus the Shop's first three items.
--
-- Players who turned on "Show to other Aqualis players" can share the Shop items they wear. The app
-- sends the wallet secret with the claim; the server keeps only items that wallet owns, and links the
-- entry to the wallet, so lookups check ownership again every time (a deleted wallet shows nothing).
-- Older apps keep using claim_look/lookup_look unchanged.

insert into public.coin_items (item, kind, title, price) values
    ('aqua_crown',   'hat',  'Aqua Crown',   600),
    ('angel_halo',   'hat',  'Angel Halo',   300),
    ('dragon_wings', 'back', 'Dragon Wings', 900)
on conflict (item) do nothing;

alter table public.aqualis_players
    add column if not exists wear text
        check (wear is null or wear ~ '^[a-z0-9_]{1,32}(,[a-z0-9_]{1,32}){0,3}$'),
    add column if not exists wear_wallet uuid references public.coin_wallets (id) on delete set null;

-- claim_look, plus the Shop items worn: only those the wallet for p_wallet owns are kept.
create or replace function public.claim_wear(p_name text, p_uuid uuid, p_secret text, p_cape text, p_gloves text, p_wallet text, p_wear text)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    w      public.coin_wallets;
    v_wear text;
begin
    if not public.claim_look(p_name, p_uuid, p_secret, p_cape, p_gloves) then return false; end if;
    if p_wallet is not null and p_wallet ~ '^[0-9a-f]{64}$' and p_wear is not null and length(p_wear) <= 140 then
        w := public.coin_wallet_for(p_wallet);
    end if;
    if w.id is not null then
        select string_agg(o.item, ',' order by o.item) into v_wear
          from public.coin_owned o
         where o.wallet_id = w.id
           and o.item = any ((string_to_array(p_wear, ','))[1:4]);
    end if;
    update public.aqualis_players
       set wear = v_wear, wear_wallet = case when v_wear is null then null else w.id end
     where name_lower = lower(p_name);
    return true;
end;
$$;

-- lookup_look, plus the Shop items worn that the linked wallet still owns.
create or replace function public.lookup_wear(p_names text[])
returns table (name text, cape text, gloves text, wear text)
language sql
stable
security definer
set search_path = ''
as $$
    select p.name, p.cape, p.gloves,
           (select string_agg(o.item, ',' order by o.item)
              from public.coin_owned o
             where o.wallet_id = p.wear_wallet
               and o.item = any (string_to_array(coalesce(p.wear, ''), ',')))
      from public.aqualis_players p
     where p.name_lower = any (
               select lower(n) from unnest(p_names[1:100]) as n
           )
       and p.last_seen > now() - interval '30 days';
$$;

revoke all on function public.claim_wear(text, uuid, text, text, text, text, text) from public;
revoke all on function public.lookup_wear(text[]) from public;
grant execute on function public.claim_wear(text, uuid, text, text, text, text, text) to anon;
grant execute on function public.lookup_wear(text[]) to anon;
revoke execute on function public.claim_wear(text, uuid, text, text, text, text, text) from authenticated;
revoke execute on function public.lookup_wear(text[]) from authenticated;
