-- Your Fenix ID and your Discord account, linked by you: coins once a day and event gifts from the bot.
--
-- Linking: the signed-in app asks for a code (me_discord_code), you type it to the bot, the bot hands it in
-- (discord_link). One Discord account goes with one Fenix ID. Either side can undo it.
-- Kept: the number of the Discord account beside the account it belongs to, and the days in a row. No Discord
-- name, picture or message. Who was already paid is kept as hashes, so unlinking and linking again pays nothing
-- twice; the daily ones are removed after two days, the gift ones after two months, the one for the first link stays.
-- Coins can't move between accounts, so extra accounts have nothing to collect for anyone else.
--
-- The discord_* functions are for the bot alone (service_role). Nobody can read these tables directly.
-- Everything is beside what older apps call; no existing function changes its answer.

create table if not exists public.discord_links (
    user_id    uuid primary key references auth.users (id) on delete cascade,
    discord_id text not null unique check (discord_id ~ '^[0-9]{17,20}$'),
    linked_at  timestamptz not null default now(),
    last_day   date,
    streak     integer not null default 0
);
create table if not exists public.discord_codes (
    user_id   uuid primary key references auth.users (id) on delete cascade,
    code_hash bytea not null unique,
    until_    timestamptz not null
);
-- wrong codes typed by one Discord account
create table if not exists public.discord_tries (
    who     bytea primary key,
    window_ timestamptz not null default now(),
    count_  integer not null default 0
);
create table if not exists public.discord_paid (
    who  bytea not null,
    what text not null check (length(what) <= 60),
    day  date not null default (now() at time zone 'utc')::date,
    primary key (who, what)
);
create table if not exists public.discord_gifts (
    id      uuid primary key default gen_random_uuid(),
    coins   integer not null check (coins between 1 and 500),
    people  integer not null check (people between 1 and 500),
    taken   integer not null default 0,
    until_  timestamptz not null,
    made_at timestamptz not null default now(),
    check (taken <= people)
);
-- the bot's own notes: which channel gets announcements, which release it posted last
create table if not exists public.discord_config (
    k  text primary key check (k ~ '^[a-z0-9_]{1,24}$'),
    v  text not null check (length(v) <= 200),
    at timestamptz not null default now()
);

alter table public.discord_links enable row level security;
alter table public.discord_codes enable row level security;
alter table public.discord_tries enable row level security;
alter table public.discord_paid enable row level security;
alter table public.discord_gifts enable row level security;
alter table public.discord_config enable row level security;
revoke all on public.discord_links, public.discord_codes, public.discord_tries, public.discord_paid, public.discord_gifts,
    public.discord_config from public, anon, authenticated;

-- ---------------------------------------------------------------- what a signed-in app calls

create or replace function public.me_discord()
returns boolean
language sql
stable
security definer
set search_path = ''
as $$ select exists (select 1 from public.discord_links l where l.user_id = auth.uid()); $$;

-- A fresh code, good for 10 minutes; the one before stops working. Null: signed out or too many calls.
create or replace function public.me_discord_code()
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_code text;
begin
    if not public.social_rl() then return null; end if;
    select string_agg(substr('ABCDEFGHJKLMNPQRSTUVWXYZ23456789', 1 + (get_byte(extensions.gen_random_bytes(1), 0) % 32), 1), '')
      into v_code from generate_series(1, 8);
    insert into public.discord_codes as c (user_id, code_hash, until_)
    values (auth.uid(), extensions.digest(v_code, 'sha256'), now() + interval '10 minutes')
    on conflict (user_id) do update set code_hash = excluded.code_hash, until_ = excluded.until_;
    return v_code;
end;
$$;

create or replace function public.me_discord_unlink()
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
begin
    delete from public.discord_links where user_id = auth.uid();
    return found;
end;
$$;

-- ---------------------------------------------------------------- internal

-- Pays once for p_what, counted for the Discord account and for the Fenix ID. False: one of them had it.
create or replace function public.discord_pay(p_discord text, p_user uuid, p_what text, p_coins integer)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
begin
    insert into public.discord_paid (who, what) values
        (extensions.digest('d' || p_discord, 'sha256'), p_what), (extensions.digest('u' || p_user::text, 'sha256'), p_what);
    update public.coin_wallets set balance = balance + p_coins where user_id = p_user;
    if not found then raise exception 'no wallet'; end if;
    return true;
exception when unique_violation or raise_exception then
    return false; -- both rows above are undone too
end;
$$;

-- ---------------------------------------------------------------- what the bot calls

-- 'ok', 'bad_code', 'slow_down' (10 wrong ones in an hour), 'new_discord' (made in the last 7 days),
-- 'already' (this Discord account has a Fenix ID), 'taken' (that Fenix ID has another Discord account)
-- or 'no_wallet' (open the app's Shop once). bonus: coins given for the first link.
create or replace function public.discord_link(p_discord text, p_code text)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_who  bytea;
    v_n    integer;
    v_user uuid;
    v_code text := upper(regexp_replace(coalesce(p_code, ''), '[^A-Za-z0-9]', '', 'g'));
begin
    if p_discord is null or p_discord !~ '^[0-9]{17,20}$' then return '{"result":"bad_code"}'; end if;
    if to_timestamp(((p_discord::numeric / 4194304)::bigint + 1420070400000) / 1000.0) > now() - interval '7 days' then
        return '{"result":"new_discord"}';
    end if;
    if exists (select 1 from public.discord_links where discord_id = p_discord) then return '{"result":"already"}'; end if;
    v_who := extensions.digest('d' || p_discord, 'sha256');
    insert into public.discord_tries as t (who, count_) values (v_who, 1)
    on conflict (who) do update
        set window_ = case when t.window_ < now() - interval '1 hour' then now() else t.window_ end,
            count_  = case when t.window_ < now() - interval '1 hour' then 1 else t.count_ + 1 end
    returning count_ into v_n;
    if v_n > 10 then return '{"result":"slow_down"}'; end if;
    select c.user_id into v_user from public.discord_codes c
     where c.code_hash = extensions.digest(v_code, 'sha256') and c.until_ > now() for update;
    if not found then return '{"result":"bad_code"}'; end if;
    if exists (select 1 from public.discord_links where user_id = v_user) then return '{"result":"taken"}'; end if;
    if not exists (select 1 from public.coin_wallets where user_id = v_user) then return '{"result":"no_wallet"}'; end if;
    insert into public.discord_links (user_id, discord_id) values (v_user, p_discord) on conflict do nothing;
    if not found then return '{"result":"already"}'; end if;
    delete from public.discord_codes where user_id = v_user;
    delete from public.discord_tries where who = v_who or window_ < now() - interval '1 day';
    return jsonb_build_object('result', 'ok', 'bonus', case when public.discord_pay(p_discord, v_user, 'link', 100) then 100 else 0 end,
        'name', (select p.name from public.profiles p where p.user_id = v_user));
end;
$$;

-- What the bot shows you about yourself; null when not linked.
create or replace function public.discord_me(p_discord text)
returns jsonb
language sql
stable
security definer
set search_path = ''
as $$
    select jsonb_build_object(
        'name', p.name, 'since', p.created_at::date, 'balance', w.balance, 'unlimited', coalesce(w.unlimited, false),
        'items', coalesce((select jsonb_agg(i.title order by o.bought_at) from public.coin_owned o join public.coin_items i on i.item = o.item
                            where o.wallet_id = w.id), '[]'),
        'badges', (select count(*) from public.badges_got g where g.user_id = l.user_id),
        'streak', case when l.last_day >= (now() at time zone 'utc')::date - 1 then l.streak else 0 end,
        'today', l.last_day is not distinct from (now() at time zone 'utc')::date)
      from public.discord_links l
      left join public.coin_wallets w on w.user_id = l.user_id
      left join public.profiles p on p.user_id = l.user_id
     where l.discord_id = p_discord;
$$;

-- Coins once a UTC day: 25, and 5 more for each day in a row, up to 50.
-- 'ok', 'today' (already had it) or 'not_linked'; next: seconds until the next one.
create or replace function public.discord_daily(p_discord text)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    l       public.discord_links;
    v_today date := (now() at time zone 'utc')::date;
    v_next  integer := extract(epoch from ((v_today + 1)::timestamp - (now() at time zone 'utc')))::integer;
    v_row   integer;
    v_coins integer;
begin
    select * into l from public.discord_links where discord_id = p_discord for update;
    if not found then return '{"result":"not_linked"}'; end if;
    v_row := case when l.last_day = v_today - 1 then l.streak + 1 else 1 end;
    v_coins := least(50, 20 + 5 * v_row);
    if l.last_day is not distinct from v_today or not public.discord_pay(p_discord, l.user_id, 'daily:' || v_today, v_coins) then
        return jsonb_build_object('result', 'today', 'next', v_next);
    end if;
    update public.discord_links set last_day = v_today, streak = v_row where user_id = l.user_id;
    delete from public.discord_paid where (what like 'daily:%' and day < v_today - 2) or (what like 'gift:%' and day < v_today - 60);
    return jsonb_build_object('result', 'ok', 'coins', v_coins, 'streak', v_row, 'next', v_next,
        'balance', (select w.balance from public.coin_wallets w where w.user_id = l.user_id));
end;
$$;

-- A gift of coins for the first p_people to press the button. Null when a number is out of range or there
-- were 10 gifts in the last day. Only the bot's admin command leads here.
create or replace function public.discord_gift_new(p_coins integer, p_people integer, p_hours integer)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    g public.discord_gifts;
begin
    if p_coins is null or p_people is null or p_hours is null or p_coins not between 1 and 500
        or p_people not between 1 and 500 or p_hours not between 1 and 168 then return null; end if;
    perform pg_advisory_xact_lock(hashtext('discord_gift_new'));
    if (select count(*) from public.discord_gifts where made_at > now() - interval '1 day') >= 10 then return null; end if;
    insert into public.discord_gifts (coins, people, until_) values (p_coins, p_people, now() + make_interval(hours => p_hours))
    returning * into g;
    return jsonb_build_object('id', g.id, 'until', extract(epoch from g.until_)::bigint);
end;
$$;

-- 'ok', 'had', 'gone' (everyone's share is taken), 'over' or 'not_linked'.
create or replace function public.discord_gift_take(p_discord text, p_id uuid)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    g      public.discord_gifts;
    v_user uuid;
begin
    select user_id into v_user from public.discord_links where discord_id = p_discord;
    if not found then return '{"result":"not_linked"}'; end if;
    select * into g from public.discord_gifts where id = p_id for update;
    if not found or g.until_ <= now() then return '{"result":"over"}'; end if;
    if exists (select 1 from public.discord_paid where what = 'gift:' || g.id
        and who in (extensions.digest('d' || p_discord, 'sha256'), extensions.digest('u' || v_user::text, 'sha256'))) then
        return '{"result":"had"}';
    end if;
    if g.taken >= g.people then return '{"result":"gone"}'; end if;
    if not public.discord_pay(p_discord, v_user, 'gift:' || g.id, g.coins) then return '{"result":"had"}'; end if;
    update public.discord_gifts set taken = taken + 1 where id = g.id;
    return jsonb_build_object('result', 'ok', 'coins', g.coins, 'left', g.people - g.taken - 1,
        'balance', (select w.balance from public.coin_wallets w where w.user_id = v_user));
end;
$$;

create or replace function public.discord_unlink(p_discord text)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
begin
    delete from public.discord_links where discord_id = p_discord;
    return found;
end;
$$;

create or replace function public.discord_config_get()
returns jsonb
language sql
stable
security definer
set search_path = ''
as $$ select coalesce(jsonb_object_agg(c.k, c.v), '{}') from public.discord_config c; $$;

-- Keeps a note. True when it was not already that: two calls at once can't both announce one release.
create or replace function public.discord_config_set(p_k text, p_v text)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
begin
    insert into public.discord_config as c (k, v) values (p_k, p_v)
    on conflict (k) do update set v = excluded.v, at = now() where c.v <> excluded.v;
    return found;
end;
$$;

-- True at most once a minute for each p_k: the bot setting itself up, looking for a new release.
create or replace function public.discord_turn(p_k text)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
begin
    insert into public.discord_config as c (k, v) values (p_k, '')
    on conflict (k) do update set at = now() where c.at < now() - interval '1 minute';
    return found;
end;
$$;

-- ---------------------------------------------------------------- who may call what

revoke all on function public.me_discord(), public.me_discord_code(), public.me_discord_unlink() from public, anon;
grant execute on function public.me_discord(), public.me_discord_code(), public.me_discord_unlink() to authenticated;

revoke all on function public.discord_pay(text, uuid, text, integer) from public, anon, authenticated;
revoke all on function public.discord_link(text, text), public.discord_me(text), public.discord_daily(text),
    public.discord_gift_new(integer, integer, integer), public.discord_gift_take(text, uuid), public.discord_unlink(text),
    public.discord_config_get(), public.discord_config_set(text, text), public.discord_turn(text) from public, anon, authenticated;
grant execute on function public.discord_link(text, text), public.discord_me(text), public.discord_daily(text),
    public.discord_gift_new(integer, integer, integer), public.discord_gift_take(text, uuid), public.discord_unlink(text),
    public.discord_config_get(), public.discord_config_set(text, text), public.discord_turn(text) to service_role;
