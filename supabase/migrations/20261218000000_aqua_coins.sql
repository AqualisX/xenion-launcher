-- Aqua Coins: a wallet per app install, kept only here so editing files on the phone changes nothing.
--
-- Stores: a hash of a per-install wallet secret (not the player-list secret, not a name), the balance,
-- what was bought and when, and timestamps for earning and rate limits. No name, email, IP or device data.
--
-- The app reaches it only through the RPC functions below with the publishable (anon) key.
-- Every table has RLS on and no policies, so none can be read or written directly.
--
-- Earning: while the game runs the app calls coins_beat() about every 5 minutes. The server counts
-- the minutes by its own clock since the last beat (at most 6 per beat, beats closer than 4 minutes
-- earn nothing) and pays 1 coin a minute up to 120 a day (UTC). A fake client can earn no more than
-- a real player, and coins can't move between wallets.
--
-- Buying: only items in today's lineup (the same 3 for everyone, picked by the server from the date),
-- at the server's price, and only once. Balance and ownership change in one statement.

create extension if not exists pgcrypto with schema extensions;

create table if not exists public.coin_wallets (
    id           uuid primary key default gen_random_uuid(),
    secret_hash  bytea not null unique,
    balance      integer not null default 0 check (balance >= 0),
    earned_day   date,
    earned_today integer not null default 0 check (earned_today between 0 and 120),
    last_beat    timestamptz,
    rl_window    timestamptz not null default now(),
    rl_count     integer not null default 0,
    created_at   timestamptz not null default now()
);

create table if not exists public.coin_items (
    item    text primary key check (item ~ '^[a-z0-9_]{1,32}$'),
    kind    text not null check (kind in ('gloves', 'cape', 'effect', 'emote', 'hat', 'back')),
    title   text not null check (length(title) between 1 and 40),
    price   integer not null check (price between 1 and 100000),
    active  boolean not null default true
);

create table if not exists public.coin_owned (
    wallet_id uuid not null references public.coin_wallets (id) on delete cascade,
    item      text not null references public.coin_items (item),
    bought_at timestamptz not null default now(),
    price     integer not null,
    primary key (wallet_id, item)
);

-- new wallets in the current minute, across everyone (stops a flood of wallets)
create table if not exists public.coin_limits (
    k       text primary key,
    window_ timestamptz not null default now(),
    count_  integer not null default 0
);

alter table public.coin_wallets enable row level security;
alter table public.coin_items enable row level security;
alter table public.coin_owned enable row level security;
alter table public.coin_limits enable row level security;
revoke all on public.coin_wallets, public.coin_items, public.coin_owned, public.coin_limits from anon, authenticated;

-- ---------------------------------------------------------------- helpers (not callable from the app)

-- The wallet for this secret, locked for update, after the per-wallet rate limit (30 calls a minute).
-- Returns null for a bad secret, an unknown wallet or too many calls.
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
    if w.rl_window < now() - interval '1 minute' then
        update public.coin_wallets set rl_window = now(), rl_count = 1 where id = w.id;
    elsif w.rl_count >= 30 then
        return null;
    else
        update public.coin_wallets set rl_count = rl_count + 1 where id = w.id;
    end if;
    return w;
end;
$$;

-- Today's lineup: 3 active items, the same for everyone, new each UTC day.
create or replace function public.coin_lineup_for(p_day date)
returns table (item text, kind text, title text, price integer)
language sql
stable
security definer
set search_path = ''
as $$
    select i.item, i.kind, i.title, i.price
      from public.coin_items i
     where i.active
     order by extensions.digest(i.item || ':' || p_day::text, 'sha256')
     limit 3;
$$;

-- ---------------------------------------------------------------- what the app calls

-- Opens (or makes, with 300 coins to start) this install's wallet.
-- Returns the balance, coins earned today, and the items it owns; nothing when refused.
create or replace function public.coins_open(p_secret text)
returns table (balance integer, earned_today integer, owned text[])
language plpgsql
security definer
set search_path = ''
as $$
#variable_conflict use_column
declare
    w public.coin_wallets;
    l public.coin_limits;
begin
    if p_secret is null or p_secret !~ '^[0-9a-f]{64}$' then return; end if;
    w := public.coin_wallet_for(p_secret);
    if w.id is null then
        if exists (select 1 from public.coin_wallets where secret_hash = extensions.digest(p_secret, 'sha256')) then
            return; -- rate limited
        end if;
        -- at most 120 new wallets a minute across everyone
        insert into public.coin_limits (k) values ('new_wallets') on conflict (k) do nothing;
        select * into l from public.coin_limits where k = 'new_wallets' for update;
        if l.window_ < now() - interval '1 minute' then
            update public.coin_limits set window_ = now(), count_ = 1 where k = 'new_wallets';
        elsif l.count_ >= 120 then
            return;
        else
            update public.coin_limits set count_ = count_ + 1 where k = 'new_wallets';
        end if;
        insert into public.coin_wallets (secret_hash, balance, rl_count)
        values (extensions.digest(p_secret, 'sha256'), 300, 1)
        on conflict (secret_hash) do nothing;
        select * into w from public.coin_wallets where secret_hash = extensions.digest(p_secret, 'sha256');
    end if;
    return query
        select w2.balance,
               case when w2.earned_day = (now() at time zone 'utc')::date then w2.earned_today else 0 end,
               coalesce((select array_agg(o.item order by o.bought_at) from public.coin_owned o where o.wallet_id = w2.id), '{}')
          from public.coin_wallets w2 where w2.id = w.id;
end;
$$;

-- Called about every 5 minutes while the game runs. Pays for the minutes since the last beat,
-- counted by the server's clock. Returns the new balance and coins earned today.
create or replace function public.coins_beat(p_secret text)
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
    w := public.coin_wallet_for(p_secret);
    if w.id is null then return; end if;
    v_done := case when w.earned_day = v_today then w.earned_today else 0 end;
    if w.last_beat is null or w.last_beat < now() - interval '10 minutes' then
        -- first beat of a play session: start counting from now
        update public.coin_wallets set last_beat = now(), earned_day = v_today, earned_today = v_done where id = w.id;
    elsif w.last_beat > now() - interval '4 minutes' then
        null; -- too soon: nothing earned, the clock keeps running from the last beat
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

-- Today's lineup and how many seconds until the next one.
create or replace function public.coins_lineup()
returns table (item text, kind text, title text, price integer, next_in integer)
language sql
stable
security definer
set search_path = ''
as $$
    select l.item, l.kind, l.title, l.price,
           extract(epoch from (((now() at time zone 'utc')::date + 1)::timestamp - (now() at time zone 'utc')))::integer
      from public.coin_lineup_for((now() at time zone 'utc')::date) l;
$$;

-- Buys an item from today's lineup. Returns 'ok', 'owned', 'not_today', 'too_poor' or 'refused',
-- with the balance after.
create or replace function public.coins_buy(p_secret text, p_item text)
returns table (result text, balance integer)
language plpgsql
security definer
set search_path = ''
as $$
#variable_conflict use_column
declare
    w       public.coin_wallets;
    v_price integer;
begin
    w := public.coin_wallet_for(p_secret);
    if w.id is null then return query select 'refused'::text, null::integer; return; end if;
    if exists (select 1 from public.coin_owned o where o.wallet_id = w.id and o.item = p_item) then
        return query select 'owned'::text, w.balance; return;
    end if;
    select l.price into v_price from public.coin_lineup_for((now() at time zone 'utc')::date) l where l.item = p_item;
    if v_price is null then return query select 'not_today'::text, w.balance; return; end if;
    update public.coin_wallets set balance = balance - v_price where id = w.id and balance >= v_price;
    if not found then return query select 'too_poor'::text, w.balance; return; end if;
    insert into public.coin_owned (wallet_id, item, price) values (w.id, p_item, v_price);
    return query select 'ok'::text, w2.balance from public.coin_wallets w2 where w2.id = w.id;
end;
$$;

-- "Delete my data": removes this install's wallet and everything it bought.
create or replace function public.coins_forget(p_secret text)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
begin
    if p_secret is null or p_secret !~ '^[0-9a-f]{64}$' then return false; end if;
    delete from public.coin_wallets where secret_hash = extensions.digest(p_secret, 'sha256');
    return found;
end;
$$;

revoke all on function public.coin_wallet_for(text) from public, anon, authenticated;
revoke all on function public.coin_lineup_for(date) from public, anon, authenticated;
revoke all on function public.coins_open(text) from public;
revoke all on function public.coins_beat(text) from public;
revoke all on function public.coins_lineup() from public;
revoke all on function public.coins_buy(text, text) from public;
revoke all on function public.coins_forget(text) from public;
grant execute on function public.coins_open(text) to anon;
grant execute on function public.coins_beat(text) to anon;
grant execute on function public.coins_lineup() to anon;
grant execute on function public.coins_buy(text, text) to anon;
grant execute on function public.coins_forget(text) to anon;
revoke execute on function public.coins_open(text) from authenticated;
revoke execute on function public.coins_beat(text) from authenticated;
revoke execute on function public.coins_lineup() from authenticated;
revoke execute on function public.coins_buy(text, text) from authenticated;
revoke execute on function public.coins_forget(text) from authenticated;
