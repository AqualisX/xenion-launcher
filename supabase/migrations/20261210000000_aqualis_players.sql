-- Aqualis player list: lets players who opted in show the Aqualis mark (and a preset cape) to
-- other Aqualis players. Stores only: player name, Minecraft UUID, a hash of a per-install secret,
-- the chosen preset cape and timestamps. No email, IP or other data.
--
-- The app talks to it only through the RPC functions below with the publishable (anon) key.
-- The table itself has RLS on and no policies, so it cannot be read or written directly.

create extension if not exists pgcrypto with schema extensions;

create table if not exists public.aqualis_players (
    name_lower  text primary key check (name_lower ~ '^[a-z0-9_]{1,16}$'),
    name        text not null check (name ~ '^[A-Za-z0-9_]{1,16}$'),
    uuid        uuid not null,
    secret_hash bytea not null,
    cape        text check (cape is null or cape in ('tide', 'aurora', 'mark', 'frost', 'abyss', 'coral')),
    created_at  timestamptz not null default now(),
    last_seen   timestamptz not null default now()
);

alter table public.aqualis_players enable row level security;
revoke all on public.aqualis_players from anon, authenticated;

-- Register or update yourself. The first install to claim a name owns it; later calls must carry
-- the same secret (64 hex chars, kept only on that phone). Returns false if the name belongs to
-- another install or the input is invalid.
create or replace function public.claim(p_name text, p_uuid uuid, p_secret text, p_cape text)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_lower text := lower(p_name);
    v_hash  bytea;
    v_cape  text := nullif(p_cape, '');
    v_old   bytea;
begin
    if p_name is null or p_name !~ '^[A-Za-z0-9_]{1,16}$' then return false; end if;
    if p_secret is null or p_secret !~ '^[0-9a-f]{64}$' then return false; end if;
    if v_cape is not null and v_cape not in ('tide', 'aurora', 'mark', 'frost', 'abyss', 'coral') then v_cape := null; end if;
    v_hash := extensions.digest(p_secret, 'sha256');

    select secret_hash into v_old from public.aqualis_players where name_lower = v_lower for update;
    if found then
        if v_old <> v_hash then return false; end if;
        update public.aqualis_players
           set name = p_name, uuid = p_uuid, cape = v_cape, last_seen = now()
         where name_lower = v_lower;
    else
        insert into public.aqualis_players (name_lower, name, uuid, secret_hash, cape)
        values (v_lower, p_name, p_uuid, v_hash, v_cape)
        on conflict (name_lower) do nothing;
        if not found then return false; end if;
    end if;
    return true;
end;
$$;

-- Which of these names (players near you, at most 100) use Aqualis, and their preset cape.
-- Only players seen in the last 30 days.
create or replace function public.lookup(p_names text[])
returns table (name text, cape text)
language sql
stable
security definer
set search_path = ''
as $$
    select p.name, p.cape
      from public.aqualis_players p
     where p.name_lower = any (
               select lower(n) from unnest(p_names[1:100]) as n
           )
       and p.last_seen > now() - interval '30 days';
$$;

-- Opt out: removes your row (needs the same secret).
create or replace function public.forget(p_name text, p_secret text)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
begin
    if p_secret is null or p_secret !~ '^[0-9a-f]{64}$' then return false; end if;
    delete from public.aqualis_players
     where name_lower = lower(p_name)
       and secret_hash = extensions.digest(p_secret, 'sha256');
    return found;
end;
$$;

revoke all on function public.claim(text, uuid, text, text) from public;
revoke all on function public.lookup(text[]) from public;
revoke all on function public.forget(text, text) from public;
grant execute on function public.claim(text, uuid, text, text) to anon;
grant execute on function public.lookup(text[]) to anon;
grant execute on function public.forget(text, text) to anon;
revoke execute on function public.claim(text, uuid, text, text) from authenticated;
revoke execute on function public.lookup(text[]) from authenticated;
revoke execute on function public.forget(text, text) from authenticated;
