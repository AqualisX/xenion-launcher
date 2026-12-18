-- Free items you redeem in the Shop (first: the vampire gloves), and gloves shown to others only if owned.
--
-- A free item is redeemed once per wallet with coins_redeem(); it costs nothing and is never in the
-- coin lineup (active = false). After that the wallet owns it like a bought item, so the app (and the
-- game it starts) can check ownership on the server: editing files on the phone gives nothing.
--
-- Other players: claim_wear now links the player-list entry to the wallet whenever a valid wallet secret
-- comes with it, and lookups share the gloves only when that wallet owns them. Entries claimed by older
-- apps (no wallet) no longer show gloves to others.

alter table public.coin_items add column if not exists free boolean not null default false;

insert into public.coin_items (item, kind, title, price, active, free)
values ('vampire_gloves', 'gloves', 'Vampire Gloves', 1, false, true)
on conflict (item) do update set active = false, free = true;

-- Redeems a free item. Returns 'ok', 'owned' or 'refused' (bad or rate-limited wallet, not a free item).
create or replace function public.coins_redeem(p_secret text, p_item text)
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
    w public.coin_wallets;
begin
    if p_item is null or p_item !~ '^[a-z0-9_]{1,32}$' then return 'refused'; end if;
    w := public.coin_wallet_for(p_secret);
    if w.id is null then return 'refused'; end if;
    if not exists (select 1 from public.coin_items i where i.item = p_item and i.free) then return 'refused'; end if;
    insert into public.coin_owned (wallet_id, item, price) values (w.id, p_item, 0)
    on conflict (wallet_id, item) do nothing;
    if not found then return 'owned'; end if;
    return 'ok';
end;
$$;

-- Does this player-list entry's linked wallet own the vampire gloves?
create or replace function public.aqualis_gloves_owned(p_wallet uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select p_wallet is not null and exists (
        select 1 from public.coin_owned o where o.wallet_id = p_wallet and o.item = 'vampire_gloves'
    );
$$;

-- claim_look, plus the wallet link (always, when the wallet secret is good) and the Shop items worn
-- that the wallet owns.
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
    if p_wallet is not null and p_wallet ~ '^[0-9a-f]{64}$' then
        w := public.coin_wallet_for(p_wallet);
    end if;
    if w.id is not null and p_wear is not null and length(p_wear) <= 140 then
        select string_agg(o.item, ',' order by o.item) into v_wear
          from public.coin_owned o
         where o.wallet_id = w.id
           and o.item = any ((string_to_array(p_wear, ','))[1:4]);
    end if;
    update public.aqualis_players
       set wear = v_wear, wear_wallet = w.id
     where name_lower = lower(p_name);
    return true;
end;
$$;

create or replace function public.lookup_look(p_names text[])
returns table (name text, cape text, gloves text)
language sql
stable
security definer
set search_path = ''
as $$
    select p.name, p.cape,
           case when public.aqualis_gloves_owned(p.wear_wallet) then p.gloves end
      from public.aqualis_players p
     where p.name_lower = any (
               select lower(n) from unnest(p_names[1:100]) as n
           )
       and p.last_seen > now() - interval '30 days';
$$;

create or replace function public.lookup_wear(p_names text[])
returns table (name text, cape text, gloves text, wear text)
language sql
stable
security definer
set search_path = ''
as $$
    select p.name, p.cape,
           case when public.aqualis_gloves_owned(p.wear_wallet) then p.gloves end,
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

revoke all on function public.aqualis_gloves_owned(uuid) from public, anon, authenticated;
revoke all on function public.coins_redeem(text, text) from public;
grant execute on function public.coins_redeem(text, text) to anon;
revoke execute on function public.coins_redeem(text, text) from authenticated;
