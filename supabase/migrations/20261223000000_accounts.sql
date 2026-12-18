-- Aqualis accounts: a wallet can belong to a signed-in Supabase user instead of one app install.
--
-- Signing in is optional. A signed-in app calls the me_* functions below with the user's access token
-- (role "authenticated"); the server finds the wallet by auth.uid(), so the coins and items follow the
-- player to any phone. On the first sign-in on a phone, account_link_wallet() moves that phone's wallet
-- into the account (or merges it into the account's wallet), and the phone forgets its wallet key.
--
-- The rules (rate limit, earning, lineup, prices, free items) live once, in internal *_w functions that
-- take a wallet; the old per-install functions and the new account functions both call them.
-- Stores no email or name here: only the user's id on the wallet.

alter table public.coin_wallets
    add column if not exists user_id uuid unique references auth.users (id) on delete cascade;
alter table public.coin_wallets alter column secret_hash drop not null;
alter table public.coin_wallets drop constraint if exists coin_wallets_owner;
alter table public.coin_wallets
    add constraint coin_wallets_owner check (secret_hash is not null or user_id is not null);

-- ---------------------------------------------------------------- internal (not callable from the app)

-- Per-wallet rate limit: 30 calls a minute. True when this call may go on.
create or replace function public.coin_rl(p_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    w public.coin_wallets;
begin
    select * into w from public.coin_wallets where id = p_id;
    if not found then return false; end if;
    if w.rl_window < now() - interval '1 minute' then
        update public.coin_wallets set rl_window = now(), rl_count = 1 where id = p_id;
    elsif w.rl_count >= 30 then
        return false;
    else
        update public.coin_wallets set rl_count = rl_count + 1 where id = p_id;
    end if;
    return true;
end;
$$;

-- At most 120 new wallets a minute across everyone. True when one more may be made.
create or replace function public.coin_new_wallet_ok()
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    l public.coin_limits;
begin
    insert into public.coin_limits (k) values ('new_wallets') on conflict (k) do nothing;
    select * into l from public.coin_limits where k = 'new_wallets' for update;
    if l.window_ < now() - interval '1 minute' then
        update public.coin_limits set window_ = now(), count_ = 1 where k = 'new_wallets';
    elsif l.count_ >= 120 then
        return false;
    else
        update public.coin_limits set count_ = count_ + 1 where k = 'new_wallets';
    end if;
    return true;
end;
$$;

-- The device wallet for this secret, locked, after the rate limit; null otherwise. (Same as before.)
create or replace function public.coin_wallet_for(p_secret text)
returns public.coin_wallets
language plpgsql
security definer
set search_path = ''
as $$
declare
    w public.coin_wallets;
begin
    if p_secret is null or p_secret !~ '^[0-9a-f]{64}$' then return null; end if;
    select * into w from public.coin_wallets where secret_hash = extensions.digest(p_secret, 'sha256') for update;
    if not found then return null; end if;
    if not public.coin_rl(w.id) then return null; end if;
    return w;
end;
$$;

-- The signed-in user's wallet, locked, after the rate limit; null when signed out, none yet, or too many calls.
create or replace function public.coin_account_wallet()
returns public.coin_wallets
language plpgsql
security definer
set search_path = ''
as $$
declare
    w public.coin_wallets;
begin
    if auth.uid() is null then return null; end if;
    select * into w from public.coin_wallets where user_id = auth.uid() for update;
    if not found then return null; end if;
    if not public.coin_rl(w.id) then return null; end if;
    return w;
end;
$$;

create or replace function public.coin_view_w(p_id uuid)
returns table (balance integer, earned_today integer, owned text[])
language sql
stable
security definer
set search_path = ''
as $$
    select w.balance,
           case when w.earned_day = (now() at time zone 'utc')::date then w.earned_today else 0 end,
           coalesce((select array_agg(o.item order by o.bought_at) from public.coin_owned o where o.wallet_id = w.id), '{}')
      from public.coin_wallets w where w.id = p_id;
$$;

create or replace function public.coin_beat_w(p_id uuid)
returns table (balance integer, earned_today integer)
language plpgsql
security definer
set search_path = ''
as $$
#variable_conflict use_column
declare
    w      public.coin_wallets;
    v_today date := (now() at time zone 'utc')::date;
    v_mins  integer;
    v_done  integer;
    v_pay   integer := 0;
begin
    select * into w from public.coin_wallets where id = p_id for update;
    if not found then return; end if;
    v_done := case when w.earned_day = v_today then w.earned_today else 0 end;
    if w.last_beat is null or w.last_beat < now() - interval '10 minutes' then
        update public.coin_wallets set last_beat = now(), earned_day = v_today, earned_today = v_done where id = w.id;
    elsif w.last_beat > now() - interval '4 minutes' then
        null;
    else
        v_mins := least(6, floor(extract(epoch from (now() - w.last_beat)) / 60)::integer);
        v_pay := greatest(0, least(v_mins, 120 - v_done));
        update public.coin_wallets
           set balance = balance + v_pay, last_beat = now(), earned_day = v_today, earned_today = v_done + v_pay
         where id = w.id;
    end if;
    return query select w2.balance, w2.earned_today from public.coin_wallets w2 where w2.id = w.id;
end;
$$;

create or replace function public.coin_buy_w(p_id uuid, p_item text)
returns table (result text, balance integer)
language plpgsql
security definer
set search_path = ''
as $$
#variable_conflict use_column
declare
    v_bal   integer;
    v_price integer;
begin
    select w.balance into v_bal from public.coin_wallets w where w.id = p_id for update;
    if not found then return query select 'refused'::text, null::integer; return; end if;
    if exists (select 1 from public.coin_owned o where o.wallet_id = p_id and o.item = p_item) then
        return query select 'owned'::text, v_bal; return;
    end if;
    select l.price into v_price from public.coin_lineup_for((now() at time zone 'utc')::date) l where l.item = p_item;
    if v_price is null then return query select 'not_today'::text, v_bal; return; end if;
    update public.coin_wallets set balance = balance - v_price where id = p_id and balance >= v_price;
    if not found then return query select 'too_poor'::text, v_bal; return; end if;
    insert into public.coin_owned (wallet_id, item, price) values (p_id, p_item, v_price);
    return query select 'ok'::text, w2.balance from public.coin_wallets w2 where w2.id = p_id;
end;
$$;

create or replace function public.coin_redeem_w(p_id uuid, p_item text)
returns text
language plpgsql
security definer
set search_path = ''
as $$
begin
    if p_item is null or p_item !~ '^[a-z0-9_]{1,32}$' then return 'refused'; end if;
    if not exists (select 1 from public.coin_items i where i.item = p_item and i.free) then return 'refused'; end if;
    insert into public.coin_owned (wallet_id, item, price) values (p_id, p_item, 0)
    on conflict (wallet_id, item) do nothing;
    if not found then return 'owned'; end if;
    return 'ok';
end;
$$;

-- Ties a player-list entry to a wallet and keeps only the worn Shop items that wallet owns.
create or replace function public.claim_wear_w(p_name text, p_wallet uuid, p_wear text)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_wear text;
begin
    if p_wallet is not null and p_wear is not null and length(p_wear) <= 140 then
        select string_agg(o.item, ',' order by o.item) into v_wear
          from public.coin_owned o
         where o.wallet_id = p_wallet
           and o.item = any ((string_to_array(p_wear, ','))[1:4]);
    end if;
    update public.aqualis_players
       set wear = v_wear, wear_wallet = p_wallet
     where name_lower = lower(p_name);
end;
$$;

-- ---------------------------------------------------------------- per-install functions, now on the shared rules

create or replace function public.coins_open(p_secret text)
returns table (balance integer, earned_today integer, owned text[])
language plpgsql
security definer
set search_path = ''
as $$
#variable_conflict use_column
declare
    w public.coin_wallets;
begin
    if p_secret is null or p_secret !~ '^[0-9a-f]{64}$' then return; end if;
    w := public.coin_wallet_for(p_secret);
    if w.id is null then
        if exists (select 1 from public.coin_wallets where secret_hash = extensions.digest(p_secret, 'sha256')) then
            return; -- rate limited
        end if;
        if not public.coin_new_wallet_ok() then return; end if;
        insert into public.coin_wallets (secret_hash, balance, rl_count)
        values (extensions.digest(p_secret, 'sha256'), 300, 1)
        on conflict (secret_hash) do nothing;
        select * into w from public.coin_wallets where secret_hash = extensions.digest(p_secret, 'sha256');
    end if;
    return query select * from public.coin_view_w(w.id);
end;
$$;

create or replace function public.coins_beat(p_secret text)
returns table (balance integer, earned_today integer)
language plpgsql
security definer
set search_path = ''
as $$
declare
    w public.coin_wallets;
begin
    w := public.coin_wallet_for(p_secret);
    if w.id is null then return; end if;
    return query select * from public.coin_beat_w(w.id);
end;
$$;

create or replace function public.coins_buy(p_secret text, p_item text)
returns table (result text, balance integer)
language plpgsql
security definer
set search_path = ''
as $$
declare
    w public.coin_wallets;
begin
    w := public.coin_wallet_for(p_secret);
    if w.id is null then return query select 'refused'::text, null::integer; return; end if;
    return query select * from public.coin_buy_w(w.id, p_item);
end;
$$;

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
    return public.coin_redeem_w(w.id, p_item);
end;
$$;

create or replace function public.claim_wear(p_name text, p_uuid uuid, p_secret text, p_cape text, p_gloves text, p_wallet text, p_wear text)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    w public.coin_wallets;
begin
    if not public.claim_look(p_name, p_uuid, p_secret, p_cape, p_gloves) then return false; end if;
    if p_wallet is not null and p_wallet ~ '^[0-9a-f]{64}$' then
        w := public.coin_wallet_for(p_wallet);
    end if;
    perform public.claim_wear_w(p_name, w.id, p_wear);
    return true;
end;
$$;

-- ---------------------------------------------------------------- what a signed-in app calls

-- Opens (or makes, with 300 coins to start) the signed-in user's wallet.
create or replace function public.me_coins_open()
returns table (balance integer, earned_today integer, owned text[])
language plpgsql
security definer
set search_path = ''
as $$
declare
    w public.coin_wallets;
begin
    if auth.uid() is null then return; end if;
    w := public.coin_account_wallet();
    if w.id is null then
        if exists (select 1 from public.coin_wallets where user_id = auth.uid()) then return; end if; -- rate limited
        if not public.coin_new_wallet_ok() then return; end if;
        insert into public.coin_wallets (user_id, balance, rl_count) values (auth.uid(), 300, 1)
        on conflict (user_id) do nothing;
        select * into w from public.coin_wallets where user_id = auth.uid();
    end if;
    return query select * from public.coin_view_w(w.id);
end;
$$;

create or replace function public.me_coins_beat()
returns table (balance integer, earned_today integer)
language plpgsql
security definer
set search_path = ''
as $$
declare
    w public.coin_wallets;
begin
    w := public.coin_account_wallet();
    if w.id is null then return; end if;
    return query select * from public.coin_beat_w(w.id);
end;
$$;

create or replace function public.me_coins_buy(p_item text)
returns table (result text, balance integer)
language plpgsql
security definer
set search_path = ''
as $$
declare
    w public.coin_wallets;
begin
    w := public.coin_account_wallet();
    if w.id is null then return query select 'refused'::text, null::integer; return; end if;
    return query select * from public.coin_buy_w(w.id, p_item);
end;
$$;

create or replace function public.me_coins_redeem(p_item text)
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
    w public.coin_wallets;
begin
    if p_item is null or p_item !~ '^[a-z0-9_]{1,32}$' then return 'refused'; end if;
    w := public.coin_account_wallet();
    if w.id is null then return 'refused'; end if;
    return public.coin_redeem_w(w.id, p_item);
end;
$$;

-- claim_wear with the signed-in user's wallet (the player-list secret still proves the name).
create or replace function public.me_claim_wear(p_name text, p_uuid uuid, p_secret text, p_cape text, p_gloves text, p_wear text)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    w public.coin_wallets;
begin
    if auth.uid() is null then return false; end if;
    if not public.claim_look(p_name, p_uuid, p_secret, p_cape, p_gloves) then return false; end if;
    w := public.coin_account_wallet();
    perform public.claim_wear_w(p_name, w.id, p_wear);
    return true;
end;
$$;

-- Moves this phone's wallet into the signed-in account: 'linked' (the account had none), 'merged'
-- (added to the account's wallet: balance added, items joined, the larger "earned today" kept so the
-- daily cap still holds; the phone's wallet is deleted) or 'none' (signed out, no such wallet, or it
-- already belongs to an account).
create or replace function public.account_link_wallet(p_secret text)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    d       public.coin_wallets;
    a       public.coin_wallets;
    v_today date := (now() at time zone 'utc')::date;
    v_d     integer;
    v_a     integer;
begin
    if auth.uid() is null then return '{"result":"none"}'; end if;
    d := public.coin_wallet_for(p_secret);
    if d.id is null or d.user_id is not null then return '{"result":"none"}'; end if;
    select * into a from public.coin_wallets where user_id = auth.uid() for update;
    if not found then
        update public.coin_wallets set user_id = auth.uid(), secret_hash = null where id = d.id;
        return '{"result":"linked"}';
    end if;
    v_d := case when d.earned_day = v_today then d.earned_today else 0 end;
    v_a := case when a.earned_day = v_today then a.earned_today else 0 end;
    insert into public.coin_owned (wallet_id, item, bought_at, price)
    select a.id, o.item, o.bought_at, o.price from public.coin_owned o where o.wallet_id = d.id
    on conflict (wallet_id, item) do nothing;
    update public.coin_wallets
       set balance = a.balance + d.balance,
           earned_day = v_today,
           earned_today = greatest(v_a, v_d),
           last_beat = greatest(a.last_beat, d.last_beat)
     where id = a.id;
    update public.aqualis_players set wear_wallet = a.id where wear_wallet = d.id;
    delete from public.coin_wallets where id = d.id;
    return '{"result":"merged"}';
end;
$$;

-- "Delete my Aqualis data" for a signed-in user: the account's wallet and items, then the account.
-- (Later migrations add the profile, friends and presence to what this removes.)
create or replace function public.account_delete()
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_uid uuid := auth.uid();
begin
    if v_uid is null then return false; end if;
    delete from public.coin_wallets where user_id = v_uid;
    delete from auth.users where id = v_uid;
    return found;
end;
$$;

-- ---------------------------------------------------------------- who may call what

revoke all on function public.coin_rl(uuid) from public, anon, authenticated;
revoke all on function public.coin_new_wallet_ok() from public, anon, authenticated;
revoke all on function public.coin_wallet_for(text) from public, anon, authenticated;
revoke all on function public.coin_account_wallet() from public, anon, authenticated;
revoke all on function public.coin_view_w(uuid) from public, anon, authenticated;
revoke all on function public.coin_beat_w(uuid) from public, anon, authenticated;
revoke all on function public.coin_buy_w(uuid, text) from public, anon, authenticated;
revoke all on function public.coin_redeem_w(uuid, text) from public, anon, authenticated;
revoke all on function public.claim_wear_w(text, uuid, text) from public, anon, authenticated;

revoke all on function public.me_coins_open() from public, anon;
revoke all on function public.me_coins_beat() from public, anon;
revoke all on function public.me_coins_buy(text) from public, anon;
revoke all on function public.me_coins_redeem(text) from public, anon;
revoke all on function public.me_claim_wear(text, uuid, text, text, text, text) from public, anon;
revoke all on function public.account_link_wallet(text) from public, anon;
revoke all on function public.account_delete() from public, anon;
grant execute on function public.me_coins_open() to authenticated;
grant execute on function public.me_coins_beat() to authenticated;
grant execute on function public.me_coins_buy(text) to authenticated;
grant execute on function public.me_coins_redeem(text) to authenticated;
grant execute on function public.me_claim_wear(text, uuid, text, text, text, text) to authenticated;
grant execute on function public.account_link_wallet(text) to authenticated;
grant execute on function public.account_delete() to authenticated;

-- coins_lineup() stays callable when signed in too (the Shop shows it either way)
grant execute on function public.coins_lineup() to authenticated;
