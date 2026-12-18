-- Aqualis profiles, friends and "who's online" (signed-in players only).
--
-- Stores per account: a player name you pick (unique, ignoring case), a friend code the server makes,
-- the banner you chose (a preset id or "custom" = your own picture in the private "banners" bucket),
-- and whether friends may see what you play. Friend requests, friendships and blocks link two accounts.
-- Presence keeps, while you play, the game version and a server label: "Singleplayer", a host name,
-- or nothing for anything that looks like an IP or a local address (the app sends "A private server").
-- Never stores or returns an email. Every table has RLS on and no direct grants: the app uses the
-- functions below with the user's access token; each checks auth.uid() itself.
-- Deleting the account (account_delete) removes all of it through the foreign keys.

create table if not exists public.profiles (
    user_id       uuid primary key references auth.users (id) on delete cascade,
    name          text check (name ~ '^[A-Za-z0-9_]{3,16}$'),
    name_lower    text unique,
    friend_code   text not null unique check (friend_code ~ '^[A-HJ-NP-Z2-9]{8}$'),
    banner        text not null default 'tide',
    show_activity boolean not null default true,
    edit_window   timestamptz not null default now(),
    edit_count    integer not null default 0,
    req_day       date,
    req_count     integer not null default 0,
    created_at    timestamptz not null default now()
);

create table if not exists public.friend_requests (
    from_id    uuid not null references public.profiles (user_id) on delete cascade,
    to_id      uuid not null references public.profiles (user_id) on delete cascade,
    created_at timestamptz not null default now(),
    primary key (from_id, to_id),
    check (from_id <> to_id)
);

create table if not exists public.friends (
    a     uuid not null references public.profiles (user_id) on delete cascade,
    b     uuid not null references public.profiles (user_id) on delete cascade,
    since timestamptz not null default now(),
    primary key (a, b),
    check (a < b)
);

create table if not exists public.blocks (
    by_id      uuid not null references public.profiles (user_id) on delete cascade,
    blocked_id uuid not null references public.profiles (user_id) on delete cascade,
    primary key (by_id, blocked_id)
);

create table if not exists public.presence (
    user_id      uuid primary key references public.profiles (user_id) on delete cascade,
    online_until timestamptz not null,
    version      text,
    server       text,
    updated_at   timestamptz not null default now()
);

alter table public.profiles enable row level security;
alter table public.friend_requests enable row level security;
alter table public.friends enable row level security;
alter table public.blocks enable row level security;
alter table public.presence enable row level security;
revoke all on public.profiles, public.friend_requests, public.friends, public.blocks, public.presence from anon, authenticated;

-- ---------------------------------------------------------------- internal

create or replace function public.social_pair_friends(p_x uuid, p_y uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select exists (select 1 from public.friends f where f.a = least(p_x, p_y) and f.b = greatest(p_x, p_y));
$$;

-- The caller's profile, made on first use (no name yet, a fresh friend code).
create or replace function public.social_my_profile()
returns public.profiles
language plpgsql
security definer
set search_path = ''
as $$
declare
    p      public.profiles;
    v_code text;
    i      integer;
begin
    if auth.uid() is null then return null; end if;
    select * into p from public.profiles where user_id = auth.uid();
    if found then return p; end if;
    for i in 1..10 loop
        select string_agg(substr('ABCDEFGHJKLMNPQRSTUVWXYZ23456789', 1 + (get_byte(extensions.gen_random_bytes(1), 0) % 32), 1), '')
          into v_code from generate_series(1, 8);
        begin
            insert into public.profiles (user_id, friend_code) values (auth.uid(), v_code)
            on conflict (user_id) do nothing;
            exit;
        exception when unique_violation then
            null; -- the code was taken: try another
        end;
    end loop;
    select * into p from public.profiles where user_id = auth.uid();
    return p;
end;
$$;

-- ---------------------------------------------------------------- profile

-- {"name": …, "friend_code": …, "banner": …, "show_activity": …}; null when signed out.
create or replace function public.profile_me()
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    p public.profiles;
begin
    p := public.social_my_profile();
    if p.user_id is null then return null; end if;
    return jsonb_build_object('name', p.name, 'friend_code', p.friend_code, 'banner', p.banner, 'show_activity', p.show_activity);
end;
$$;

-- Sets name, banner and "show what I play". 'ok', 'bad_name', 'bad_banner', 'name_taken',
-- 'slow_down' (more than 10 changes an hour) or 'refused' (signed out).
create or replace function public.profile_update(p_name text, p_banner text, p_show_activity boolean)
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
    p public.profiles;
begin
    p := public.social_my_profile();
    if p.user_id is null then return 'refused'; end if;
    if p_name is null or p_name !~ '^[A-Za-z0-9_]{3,16}$' then return 'bad_name'; end if;
    if p_banner is null or p_banner !~ '^(tide|aurora|abyss|frost|reef|storm|nebula|midnight|custom)$' then return 'bad_banner'; end if;
    if p.edit_window < now() - interval '1 hour' then
        update public.profiles set edit_window = now(), edit_count = 0 where user_id = p.user_id;
        p.edit_count := 0;
    end if;
    if p.edit_count >= 10 then return 'slow_down'; end if;
    begin
        update public.profiles
           set name = p_name, name_lower = lower(p_name), banner = p_banner,
               show_activity = coalesce(p_show_activity, true), edit_count = edit_count + 1
         where user_id = p.user_id;
    exception when unique_violation then
        return 'name_taken';
    end;
    if not coalesce(p_show_activity, true) then
        delete from public.presence where user_id = p.user_id;
    end if;
    return 'ok';
end;
$$;

-- ---------------------------------------------------------------- friends

-- Asks someone (by friend code, or by player name) to be friends. 'sent', 'friends' (they had asked
-- you, so now you are), 'already', 'not_found' (also for yourself and for someone who blocked you),
-- 'slow_down' (more than 20 a day) or 'refused' (signed out).
create or replace function public.friend_request(p_who text)
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
    me      public.profiles;
    v_to    uuid;
    v_today date := (now() at time zone 'utc')::date;
begin
    me := public.social_my_profile();
    if me.user_id is null then return 'refused'; end if;
    if p_who is null or length(p_who) > 16 then return 'not_found'; end if;
    if me.req_day = v_today and me.req_count >= 20 then return 'slow_down'; end if;
    update public.profiles
       set req_day = v_today, req_count = case when req_day = v_today then req_count + 1 else 1 end
     where user_id = me.user_id;
    select user_id into v_to from public.profiles where friend_code = upper(p_who);
    if v_to is null then select user_id into v_to from public.profiles where name_lower = lower(p_who); end if;
    if v_to is null or v_to = me.user_id then return 'not_found'; end if;
    if exists (select 1 from public.blocks where by_id = v_to and blocked_id = me.user_id) then return 'not_found'; end if;
    delete from public.blocks where by_id = me.user_id and blocked_id = v_to; -- asking again lifts your own block
    if public.social_pair_friends(me.user_id, v_to) then return 'already'; end if;
    if exists (select 1 from public.friend_requests where from_id = v_to and to_id = me.user_id) then
        delete from public.friend_requests where from_id = v_to and to_id = me.user_id;
        insert into public.friends (a, b) values (least(me.user_id, v_to), greatest(me.user_id, v_to)) on conflict do nothing;
        return 'friends';
    end if;
    insert into public.friend_requests (from_id, to_id) values (me.user_id, v_to) on conflict do nothing;
    if not found then return 'already'; end if;
    return 'sent';
end;
$$;

-- Accepts or declines a request someone sent you. True when there was one.
create or replace function public.friend_respond(p_from uuid, p_accept boolean)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
begin
    if auth.uid() is null then return false; end if;
    delete from public.friend_requests where from_id = p_from and to_id = auth.uid();
    if not found then return false; end if;
    if coalesce(p_accept, false) then
        insert into public.friends (a, b) values (least(p_from, auth.uid()), greatest(p_from, auth.uid())) on conflict do nothing;
    end if;
    return true;
end;
$$;

-- Ends a friendship, or takes back / clears a request either way. True when something was removed.
create or replace function public.friend_remove(p_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    n integer := 0;
    k integer;
begin
    if auth.uid() is null or p_id is null then return false; end if;
    delete from public.friends where a = least(p_id, auth.uid()) and b = greatest(p_id, auth.uid());
    get diagnostics k = row_count; n := n + k;
    delete from public.friend_requests where (from_id = p_id and to_id = auth.uid()) or (from_id = auth.uid() and to_id = p_id);
    get diagnostics k = row_count; n := n + k;
    return n > 0;
end;
$$;

-- Blocks someone: ends any friendship or request, and their requests to you then look like "not found".
create or replace function public.friend_block(p_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    me public.profiles;
begin
    me := public.social_my_profile();
    if me.user_id is null or p_id is null or p_id = me.user_id then return false; end if;
    if not exists (select 1 from public.profiles where user_id = p_id) then return false; end if;
    perform public.friend_remove(p_id);
    insert into public.blocks (by_id, blocked_id) values (me.user_id, p_id) on conflict do nothing;
    return true;
end;
$$;

-- Your friends (online first) and requests both ways. Version and server only for friends who are
-- online and share what they play.
create or replace function public.friends_list()
returns table (id uuid, name text, banner text, state text, online boolean, version text, server text)
language sql
stable
security definer
set search_path = ''
as $$
    with me as (select auth.uid() as uid),
    rows_ as (
        select case when f.a = me.uid then f.b else f.a end as other, 'friend'::text as state
          from public.friends f, me where me.uid in (f.a, f.b)
        union all
        select r.from_id, 'incoming' from public.friend_requests r, me where r.to_id = me.uid
        union all
        select r.to_id, 'outgoing' from public.friend_requests r, me where r.from_id = me.uid
    )
    select p.user_id, coalesce(p.name, 'New player'), p.banner, x.state,
           (x.state = 'friend' and p.show_activity and coalesce(pr.online_until > now(), false)) as online,
           case when x.state = 'friend' and p.show_activity and pr.online_until > now() then pr.version end,
           case when x.state = 'friend' and p.show_activity and pr.online_until > now() then pr.server end
      from rows_ x
      join public.profiles p on p.user_id = x.other
      left join public.presence pr on pr.user_id = x.other
     order by online desc, lower(coalesce(p.name, ''));
$$;

-- ---------------------------------------------------------------- presence

-- Called about every 60 s while the game is on screen. Online for 3 minutes from the last call.
-- Calls closer than 30 s change nothing. Not stored when you hide what you play.
create or replace function public.presence_beat(p_version text, p_server text)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    me public.profiles;
    v_version text;
    v_server  text;
begin
    me := public.social_my_profile();
    if me.user_id is null then return false; end if;
    if not me.show_activity then return false; end if;
    if exists (select 1 from public.presence where user_id = me.user_id and updated_at > now() - interval '30 seconds') then
        return true;
    end if;
    v_version := case when p_version ~ '^[0-9a-z.\-]{1,16}$' then p_version end;
    v_server := case
        when p_server in ('Singleplayer', 'A private server') then p_server
        when p_server ~ '^[0-9.]+$' or p_server ~ ':' then null                  -- an IP: never kept
        when p_server ~ '^[a-z0-9]([a-z0-9\-]*[a-z0-9])?(\.[a-z0-9]([a-z0-9\-]*[a-z0-9])?)+$'
             and p_server !~ '\.(local|lan|home|internal)$' and length(p_server) <= 64 then p_server
    end;
    insert into public.presence (user_id, online_until, version, server, updated_at)
    values (me.user_id, now() + interval '3 minutes', v_version, v_server, now())
    on conflict (user_id) do update
        set online_until = excluded.online_until, version = excluded.version, server = excluded.server, updated_at = now();
    return true;
end;
$$;

create or replace function public.presence_leave()
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
begin
    if auth.uid() is null then return false; end if;
    delete from public.presence where user_id = auth.uid();
    return found;
end;
$$;

-- ---------------------------------------------------------------- banners (your own picture)

-- May the caller see pictures in this banners folder (a user id)? Their own, or a friend's.
create or replace function public.banner_visible(p_folder text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select auth.uid() is not null and (
        p_folder = auth.uid()::text
        or exists (
            select 1 from public.friends f
             where (f.a = auth.uid() and f.b::text = p_folder) or (f.b = auth.uid() and f.a::text = p_folder)
        )
    );
$$;

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('banners', 'banners', false, 307200, array['image/webp', 'image/jpeg'])
on conflict (id) do update
    set public = false, file_size_limit = 307200, allowed_mime_types = array['image/webp', 'image/jpeg'];

drop policy if exists "banners: own folder insert" on storage.objects;
drop policy if exists "banners: own folder update" on storage.objects;
drop policy if exists "banners: own folder delete" on storage.objects;
drop policy if exists "banners: own and friends read" on storage.objects;
create policy "banners: own folder insert" on storage.objects for insert to authenticated
    with check (bucket_id = 'banners' and (storage.foldername(name))[1] = auth.uid()::text);
create policy "banners: own folder update" on storage.objects for update to authenticated
    using (bucket_id = 'banners' and (storage.foldername(name))[1] = auth.uid()::text)
    with check (bucket_id = 'banners' and (storage.foldername(name))[1] = auth.uid()::text);
create policy "banners: own folder delete" on storage.objects for delete to authenticated
    using (bucket_id = 'banners' and (storage.foldername(name))[1] = auth.uid()::text);
create policy "banners: own and friends read" on storage.objects for select to authenticated
    using (bucket_id = 'banners' and public.banner_visible((storage.foldername(name))[1]));

-- ---------------------------------------------------------------- who may call what

revoke all on function public.social_pair_friends(uuid, uuid) from public, anon, authenticated;
revoke all on function public.social_my_profile() from public, anon, authenticated;
revoke all on function public.banner_visible(text) from public, anon;
grant execute on function public.banner_visible(text) to authenticated;

revoke all on function public.profile_me() from public, anon;
revoke all on function public.profile_update(text, text, boolean) from public, anon;
revoke all on function public.friend_request(text) from public, anon;
revoke all on function public.friend_respond(uuid, boolean) from public, anon;
revoke all on function public.friend_remove(uuid) from public, anon;
revoke all on function public.friend_block(uuid) from public, anon;
revoke all on function public.friends_list() from public, anon;
revoke all on function public.presence_beat(text, text) from public, anon;
revoke all on function public.presence_leave() from public, anon;
grant execute on function public.profile_me() to authenticated;
grant execute on function public.profile_update(text, text, boolean) to authenticated;
grant execute on function public.friend_request(text) to authenticated;
grant execute on function public.friend_respond(uuid, boolean) to authenticated;
grant execute on function public.friend_remove(uuid) to authenticated;
grant execute on function public.friend_block(uuid) to authenticated;
grant execute on function public.friends_list() to authenticated;
grant execute on function public.presence_beat(text, text) to authenticated;
grant execute on function public.presence_leave() to authenticated;
