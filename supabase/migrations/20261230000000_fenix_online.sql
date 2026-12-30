-- Fenix 3.0 online: the Fenix account keeps your settings, a profile you can dress up, badges for
-- things you did, a lobby friends can stand in with you, how many people have Fenix open, and eight
-- new Shop items.
--
-- Everything here is added beside what older apps call; no existing function changes its answer.
-- Nobody can read these tables directly. Friends see your profile card and, in a lobby, how your
-- player looks. The online count keeps a random number for a few minutes: no name, no account.

alter table public.profiles
    add column if not exists avatar  text not null default 'skin' check (avatar ~ '^(skin|custom|fenix|ember|night|forest|frost|blossom)$'),
    add column if not exists frame   text not null default 'none' check (frame ~ '^(none|line|ember|petals|frost|gold)$'),
    add column if not exists accent  text not null default 'red' check (accent ~ '^(red|orange|gold|green|teal|blue|pink|grey)$'),
    add column if not exists about   text not null default '' check (length(about) <= 120),
    add column if not exists shown   text[] not null default '{}' check (cardinality(shown) <= 3),
    add column if not exists mc_name text check (mc_name ~ '^[A-Za-z0-9_]{1,16}$'),
    add column if not exists skin    text check (skin ~ '^[0-9a-f]{16,64}$'),
    add column if not exists slim    boolean not null default false;

create table if not exists public.app_settings (
    user_id    uuid primary key references auth.users (id) on delete cascade,
    data       jsonb not null,
    rev        integer not null default 1,
    updated_at timestamptz not null default now()
);

-- What can be earned. check_ = true: the server looks for itself; false: the app says so (a badge is
-- only for show, so it never pays coins or gives items).
create table if not exists public.badges (
    id     text primary key check (id ~ '^[a-z0-9_]{1,24}$'),
    check_ boolean not null default false
);
create table if not exists public.badges_got (
    user_id uuid not null references public.profiles (user_id) on delete cascade,
    id      text not null references public.badges (id) on delete cascade,
    got_at  timestamptz not null default now(),
    primary key (user_id, id)
);

-- One row for everyone standing in someone's lobby; the host has one too while others are there.
create table if not exists public.lobby_members (
    user_id   uuid primary key references public.profiles (user_id) on delete cascade,
    host      uuid not null references public.profiles (user_id) on delete cascade,
    joined_at timestamptz not null default now(),
    here_until timestamptz not null
);
create index if not exists lobby_members_host on public.lobby_members (host);
-- How your player looks, for the people in your lobby.
create table if not exists public.lobby_looks (
    user_id uuid primary key references public.profiles (user_id) on delete cascade,
    cape    text,
    gloves  text,
    wear    text[] not null default '{}'
);
create table if not exists public.lobby_invites (
    from_id    uuid not null references public.profiles (user_id) on delete cascade,
    to_id      uuid not null references public.profiles (user_id) on delete cascade,
    created_at timestamptz not null default now(),
    primary key (from_id, to_id)
);

create table if not exists public.app_open (
    k          bytea primary key,
    open_until timestamptz not null
);
create index if not exists app_open_until on public.app_open (open_until);

create table if not exists public.social_calls (
    user_id uuid primary key references auth.users (id) on delete cascade,
    window_ timestamptz not null default now(),
    count_  integer not null default 0
);

alter table public.app_settings enable row level security;
alter table public.badges enable row level security;
alter table public.badges_got enable row level security;
alter table public.lobby_members enable row level security;
alter table public.lobby_looks enable row level security;
alter table public.lobby_invites enable row level security;
alter table public.app_open enable row level security;
alter table public.social_calls enable row level security;
revoke all on public.app_settings, public.badges, public.badges_got, public.lobby_members, public.lobby_looks,
    public.lobby_invites, public.app_open, public.social_calls from anon, authenticated;

insert into public.badges (id, check_) values
    ('first_flight', false), ('new_world', false), ('server_hopper', false), ('collector', false),
    ('mod_smith', false), ('decorator', false), ('new_skin', false), ('explorer', false),
    ('steady_hand', false), ('regular', false),
    ('named', true), ('first_friend', true), ('party', true), ('full_lobby', true),
    ('dressed_up', true), ('wardrobe', true)
on conflict (id) do update set check_ = excluded.check_;

-- ---------------------------------------------------------------- internal

-- 60 calls a minute for each account over everything below. True when this call may go on.
create or replace function public.social_rl()
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    n integer;
begin
    if auth.uid() is null then return false; end if;
    insert into public.social_calls as c (user_id, window_, count_) values (auth.uid(), now(), 1)
    on conflict (user_id) do update
        set window_ = case when c.window_ < now() - interval '1 minute' then now() else c.window_ end,
            count_  = case when c.window_ < now() - interval '1 minute' then 1 else c.count_ + 1 end
    returning count_ into n;
    return n <= 60;
end;
$$;

-- What friends see of a profile. Never an email, a wallet or a friend code.
create or replace function public.profile_card_of(p_id uuid)
returns jsonb
language sql
stable
security definer
set search_path = ''
as $$
    select jsonb_build_object(
        'id', p.user_id, 'name', coalesce(p.name, 'New player'), 'banner', p.banner, 'avatar', p.avatar, 'frame', p.frame,
        'accent', p.accent, 'about', p.about, 'mc_name', p.mc_name, 'skin', p.skin, 'slim', p.slim, 'since', p.created_at::date,
        'shown', to_jsonb(p.shown),
        'badges', (select count(*) from public.badges_got g where g.user_id = p.user_id))
      from public.profiles p where p.user_id = p_id;
$$;

-- Gives the badges the server can see for itself.
create or replace function public.badges_check(p_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_friends integer;
    v_items   integer;
    v_named   boolean;
    v_lobby   integer;
begin
    select count(*) into v_friends from public.friends f where p_id in (f.a, f.b);
    select count(*) into v_items from public.coin_owned o join public.coin_wallets w on w.id = o.wallet_id where w.user_id = p_id;
    select p.name is not null into v_named from public.profiles p where p.user_id = p_id;
    select count(*) into v_lobby from public.lobby_members m
     where m.here_until > now() and m.host = (select x.host from public.lobby_members x where x.user_id = p_id and x.here_until > now());
    insert into public.badges_got (user_id, id)
    select p_id, v.id from (values
        ('named', coalesce(v_named, false)), ('first_friend', v_friends >= 1), ('party', v_lobby >= 2),
        ('full_lobby', v_lobby >= 4), ('dressed_up', v_items >= 1), ('wardrobe', v_items >= 5)) as v (id, ok)
     where v.ok
    on conflict do nothing;
end;
$$;

-- ---------------------------------------------------------------- settings kept with the account

-- {"rev": …, "data": {…}} or null when there are none (or you're signed out).
create or replace function public.settings_get()
returns jsonb
language sql
stable
security definer
set search_path = ''
as $$
    select jsonb_build_object('rev', s.rev, 'data', s.data) from public.app_settings s where s.user_id = auth.uid();
$$;

-- Keeps the settings; returns the new number, or 0 when refused (signed out, not an object, over
-- 256 KB, too many calls). p_data is a set of named texts: {"launcher.json": "…", …}.
create or replace function public.settings_put(p_data jsonb)
returns integer
language plpgsql
security definer
set search_path = ''
as $$
declare
    n integer;
begin
    if not public.social_rl() then return 0; end if;
    if p_data is null or jsonb_typeof(p_data) <> 'object' or octet_length(p_data::text) > 262144 then return 0; end if;
    insert into public.app_settings as s (user_id, data) values (auth.uid(), p_data)
    on conflict (user_id) do update set data = excluded.data, rev = s.rev + 1, updated_at = now()
    returning rev into n;
    return n;
end;
$$;

-- ---------------------------------------------------------------- profile

-- Picture, frame, colour, a line about you, and up to 3 badges you earned.
-- 'ok', 'bad' (something not allowed), 'slow_down' or 'refused' (signed out).
create or replace function public.profile_style(p_avatar text, p_frame text, p_accent text, p_about text, p_shown text[])
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
    p       public.profiles;
    v_about text;
    v_shown text[];
begin
    p := public.social_my_profile();
    if p.user_id is null then return 'refused'; end if;
    if not public.social_rl() then return 'slow_down'; end if;
    v_about := btrim(regexp_replace(coalesce(p_about, ''), '[[:cntrl:]]+', ' ', 'g'));
    if length(v_about) > 120 or cardinality(coalesce(p_shown, '{}')) > 3 then return 'bad'; end if;
    select coalesce(array_agg(x.id order by x.at), '{}') into v_shown
      from (select u.id, min(u.at) as at from unnest(coalesce(p_shown, '{}')) with ordinality as u (id, at)
             where exists (select 1 from public.badges_got g where g.user_id = p.user_id and g.id = u.id)
             group by u.id) x;
    begin
        update public.profiles set avatar = p_avatar, frame = p_frame, accent = p_accent, about = v_about, shown = v_shown
         where user_id = p.user_id;
    exception when check_violation or not_null_violation then
        return 'bad';
    end;
    return 'ok';
end;
$$;

-- The game account in use (its name and public skin), so friends see the same player in the app and in the game.
create or replace function public.profile_game(p_name text, p_skin text, p_slim boolean)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    p public.profiles;
begin
    p := public.social_my_profile();
    if p.user_id is null or not public.social_rl() then return false; end if;
    update public.profiles
       set mc_name = case when p_name ~ '^[A-Za-z0-9_]{1,16}$' then p_name end,
           skin = case when p_skin ~ '^[0-9a-f]{16,64}$' then p_skin end, slim = coalesce(p_slim, false)
     where user_id = p.user_id;
    return true;
end;
$$;

-- Your own card (no id) or a friend's; null for anyone else.
create or replace function public.profile_card(p_id uuid default null)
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
    if p_id is null or p_id = p.user_id then return public.profile_card_of(p.user_id); end if;
    if not public.social_pair_friends(p.user_id, p_id) then return null; end if;
    return public.profile_card_of(p_id);
end;
$$;

-- friends_list with each one's card: [{"id", "state", "online", "version", "server", "lobby", "card"}, …].
-- lobby: 'mine' (stands in your lobby), 'asked' (you invited them) or null. Someone who is not a friend
-- yet shows only a name, a picture and a banner.
create or replace function public.friends_cards()
returns jsonb
language sql
stable
security definer
set search_path = ''
as $$
    select coalesce(jsonb_agg(jsonb_build_object(
        'id', l.id, 'state', l.state, 'online', l.online, 'version', l.version, 'server', l.server,
        'lobby', case
            when exists (select 1 from public.lobby_members m join public.lobby_members me on me.host = m.host
                          where m.user_id = l.id and me.user_id = auth.uid() and m.here_until > now() and me.here_until > now()) then 'mine'
            when exists (select 1 from public.lobby_invites i where i.from_id = auth.uid() and i.to_id = l.id
                          and i.created_at > now() - interval '10 minutes') then 'asked' end,
        'card', case when l.state = 'friend' then public.profile_card_of(l.id)
                     else (select jsonb_build_object('id', c->'id', 'name', c->'name', 'banner', c->'banner', 'avatar', c->'avatar',
                                  'frame', c->'frame', 'accent', c->'accent', 'skin', c->'skin', 'slim', c->'slim')
                             from public.profile_card_of(l.id) c) end
        ) order by l.online desc, lower(l.name)), '[]'::jsonb)
      from public.friends_list() l;
$$;

-- ---------------------------------------------------------------- badges

-- Adds badges the app saw you earn (only the app-seen kind), checks the server's own, and returns all
-- you have: [{"id": …, "at": "2026-12-30"}, …].
create or replace function public.badges_sync(p_ids text[])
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
    if public.social_rl() then
        insert into public.badges_got (user_id, id)
        select p.user_id, b.id from public.badges b where not b.check_ and b.id = any ((coalesce(p_ids, '{}'))[1:64])
        on conflict do nothing;
        perform public.badges_check(p.user_id);
    end if;
    return coalesce((select jsonb_agg(jsonb_build_object('id', g.id, 'at', g.got_at::date) order by g.got_at, g.id)
                       from public.badges_got g where g.user_id = p.user_id), '[]'::jsonb);
end;
$$;

-- ---------------------------------------------------------------- the lobby (you and up to 3 friends)

-- Invites a friend into your lobby; the invite lasts 10 minutes. 'sent', 'already', 'here',
-- 'not_friend', 'not_host' (you stand in someone else's lobby), 'full', 'slow_down' or 'refused'.
create or replace function public.lobby_invite(p_to uuid)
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
    if not public.social_rl() then return 'slow_down'; end if;
    if p_to is null or not public.social_pair_friends(p.user_id, p_to) then return 'not_friend'; end if;
    if exists (select 1 from public.lobby_members where user_id = p.user_id and host <> p.user_id and here_until > now()) then return 'not_host'; end if;
    if exists (select 1 from public.lobby_members where user_id = p_to and host = p.user_id and here_until > now()) then return 'here'; end if;
    if (select count(*) from public.lobby_members where host = p.user_id and user_id <> p.user_id and here_until > now()) >= 3 then return 'full'; end if;
    if exists (select 1 from public.lobby_invites where from_id = p.user_id and to_id = p_to and created_at > now() - interval '10 minutes') then
        return 'already';
    end if;
    insert into public.lobby_invites (from_id, to_id) values (p.user_id, p_to)
    on conflict (from_id, to_id) do update set created_at = now();
    insert into public.lobby_members (user_id, host, here_until) values (p.user_id, p.user_id, now() + interval '3 minutes')
    on conflict (user_id) do update
        set host = p.user_id, here_until = excluded.here_until,
            joined_at = case when public.lobby_members.host = p.user_id then public.lobby_members.joined_at else now() end;
    return 'sent';
end;
$$;

-- Answers an invite. 'joined', 'declined', 'gone' (no such invite any more), 'full' or 'refused'.
create or replace function public.lobby_answer(p_from uuid, p_accept boolean)
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
    p public.profiles;
    h public.lobby_members;
begin
    p := public.social_my_profile();
    if p.user_id is null then return 'refused'; end if;
    delete from public.lobby_invites where from_id = p_from and to_id = p.user_id and created_at > now() - interval '10 minutes';
    if not found then return 'gone'; end if;
    if not coalesce(p_accept, false) then return 'declined'; end if;
    -- one at a time into a lobby, so it never holds more than four
    select * into h from public.lobby_members where user_id = p_from for update;
    if h.user_id is null or h.host <> p_from or h.here_until <= now() or not public.social_pair_friends(p.user_id, p_from) then return 'gone'; end if;
    if (select count(*) from public.lobby_members where host = p_from and user_id <> p_from and here_until > now()) >= 3 then return 'full'; end if;
    delete from public.lobby_members where host = p.user_id and user_id <> p.user_id; -- your own lobby closes
    insert into public.lobby_members (user_id, host, here_until) values (p.user_id, p_from, now() + interval '3 minutes')
    on conflict (user_id) do update set host = excluded.host, joined_at = now(), here_until = excluded.here_until;
    return 'joined';
end;
$$;

-- Leaves the lobby you're in; the host leaving closes it for everyone.
create or replace function public.lobby_leave()
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
begin
    if auth.uid() is null then return false; end if;
    delete from public.lobby_invites where from_id = auth.uid();
    delete from public.lobby_members where user_id = auth.uid() or host = auth.uid();
    return found;
end;
$$;

-- The host asks someone to leave.
create or replace function public.lobby_remove(p_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
begin
    if auth.uid() is null or p_id = auth.uid() then return false; end if;
    delete from public.lobby_members where user_id = p_id and host = auth.uid();
    return found;
end;
$$;

-- Called every few seconds while the app is open (and each minute in the game): says you're still here
-- and how you look, and returns {"host": …, "members": [card + cape, gloves, wear], "invites": [card]}.
-- Shop items show only when your account's wallet owns them.
create or replace function public.lobby_beat(p_cape text, p_gloves text, p_wear text[])
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    p      public.profiles;
    v_wear text[];
    v_host uuid;
begin
    p := public.social_my_profile();
    if p.user_id is null or not public.social_rl() then return null; end if;
    select coalesce(array_agg(o.item order by o.item), '{}') into v_wear
      from public.coin_owned o join public.coin_wallets w on w.id = o.wallet_id
     where w.user_id = p.user_id and o.item = any ((coalesce(p_wear, '{}'))[1:8]);
    insert into public.lobby_looks (user_id, cape, gloves, wear)
    values (p.user_id, case when p_cape = 'mark' then p_cape end,
            case when p_gloves in ('vampire', 'vampire_plain') and exists (
                select 1 from public.coin_owned o join public.coin_wallets w on w.id = o.wallet_id
                 where w.user_id = p.user_id and o.item = 'vampire_gloves') then p_gloves end, v_wear)
    on conflict (user_id) do update set cape = excluded.cape, gloves = excluded.gloves, wear = excluded.wear;
    -- anyone whose app closed has left; a lobby whose host left is over
    delete from public.lobby_members m where m.here_until <= now()
       and (m.user_id = p.user_id or m.host = p.user_id or m.host = (select x.host from public.lobby_members x where x.user_id = p.user_id));
    delete from public.lobby_members m where m.user_id = p.user_id and m.host <> p.user_id
       and not exists (select 1 from public.lobby_members h where h.user_id = m.host and h.host = m.host and h.here_until > now());
    update public.lobby_members set here_until = now() + interval '3 minutes' where user_id = p.user_id returning host into v_host;
    return jsonb_build_object(
        'host', v_host,
        'members', coalesce((select jsonb_agg(public.profile_card_of(m.user_id) || jsonb_build_object(
                'cape', l.cape, 'gloves', l.gloves, 'wear', to_jsonb(coalesce(l.wear, '{}'::text[]))) order by m.joined_at, m.user_id)
            from public.lobby_members m left join public.lobby_looks l on l.user_id = m.user_id
           where m.host = v_host and m.here_until > now()), '[]'::jsonb),
        'invites', coalesce((select jsonb_agg(public.profile_card_of(i.from_id) order by i.created_at)
            from public.lobby_invites i join public.lobby_members h on h.user_id = i.from_id and h.host = i.from_id and h.here_until > now()
           where i.to_id = p.user_id and i.created_at > now() - interval '10 minutes'), '[]'::jsonb));
end;
$$;

-- No longer friends (removed or blocked): no longer in each other's lobby, and no invite left.
create or replace function public.lobby_unfriend()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    delete from public.lobby_members where (user_id = old.a and host = old.b) or (user_id = old.b and host = old.a);
    delete from public.lobby_invites where (from_id = old.a and to_id = old.b) or (from_id = old.b and to_id = old.a);
    return old;
end;
$$;
drop trigger if exists lobby_unfriend on public.friends;
create trigger lobby_unfriend after delete on public.friends for each row execute function public.lobby_unfriend();

-- ---------------------------------------------------------------- how many have Fenix open

-- p_key: a random number the app makes each time it opens (only its hash is kept, for 5 minutes), or
-- null to just ask. At most 600 new ones a minute are counted.
create or replace function public.fenix_online(p_key text default null)
returns integer
language plpgsql
security definer
set search_path = ''
as $$
declare
    l   public.coin_limits;
    v_k bytea;
begin
    if p_key ~ '^[0-9a-f]{32}$' then
        v_k := extensions.digest(p_key, 'sha256');
        update public.app_open set open_until = now() + interval '5 minutes' where k = v_k;
        if not found then
            insert into public.coin_limits (k) values ('app_open') on conflict (k) do nothing;
            select * into l from public.coin_limits where k = 'app_open' for update;
            if l.window_ < now() - interval '1 minute' then
                update public.coin_limits set window_ = now(), count_ = 0 where k = 'app_open';
                delete from public.app_open where open_until <= now();
                l.count_ := 0;
            end if;
            if l.count_ < 600 then
                update public.coin_limits set count_ = count_ + 1 where k = 'app_open';
                insert into public.app_open (k, open_until) values (v_k, now() + interval '5 minutes') on conflict (k) do nothing;
            end if;
        end if;
    end if;
    return (select count(*) from public.app_open where open_until > now())::integer;
end;
$$;

-- ---------------------------------------------------------------- your own profile picture

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('avatars', 'avatars', false, 131072, array['image/webp'])
on conflict (id) do update set public = false, file_size_limit = 131072, allowed_mime_types = array['image/webp'];

drop policy if exists "avatars: own folder insert" on storage.objects;
drop policy if exists "avatars: own folder update" on storage.objects;
drop policy if exists "avatars: own folder delete" on storage.objects;
drop policy if exists "avatars: own and friends read" on storage.objects;
create policy "avatars: own folder insert" on storage.objects for insert to authenticated
    with check (bucket_id = 'avatars' and (storage.foldername(name))[1] = auth.uid()::text);
create policy "avatars: own folder update" on storage.objects for update to authenticated
    using (bucket_id = 'avatars' and (storage.foldername(name))[1] = auth.uid()::text)
    with check (bucket_id = 'avatars' and (storage.foldername(name))[1] = auth.uid()::text);
create policy "avatars: own folder delete" on storage.objects for delete to authenticated
    using (bucket_id = 'avatars' and (storage.foldername(name))[1] = auth.uid()::text);
create policy "avatars: own and friends read" on storage.objects for select to authenticated
    using (bucket_id = 'avatars' and public.banner_visible((storage.foldername(name))[1]));

-- ---------------------------------------------------------------- eight new Shop items

alter table public.coin_items drop constraint if exists coin_items_kind_check;
alter table public.coin_items add constraint coin_items_kind_check check (kind in ('gloves', 'cape', 'effect', 'emote', 'hat', 'back', 'aura'));
insert into public.coin_items (item, kind, title, price, active, free) values
    ('cape_ember',     'cape', 'Ember Cape',     250, true, false),
    ('cape_night',     'cape', 'Night Cape',     250, true, false),
    ('cape_forest',    'cape', 'Forest Cape',    250, true, false),
    ('cape_blossom',   'cape', 'Blossom Cape',   250, true, false),
    ('aura_embers',    'aura', 'Phoenix Embers', 450, true, false),
    ('aura_petals',    'aura', 'Falling Petals', 400, true, false),
    ('aura_fireflies', 'aura', 'Fireflies',      400, true, false),
    ('aura_frost',     'aura', 'Frost Ring',     450, true, false)
on conflict (item) do update
    set kind = excluded.kind, title = excluded.title, price = excluded.price, active = excluded.active, free = excluded.free;

-- ---------------------------------------------------------------- who may call what

revoke all on function public.social_rl() from public, anon, authenticated;
revoke all on function public.profile_card_of(uuid) from public, anon, authenticated;
revoke all on function public.badges_check(uuid) from public, anon, authenticated;
revoke all on function public.lobby_unfriend() from public, anon, authenticated;

revoke all on function public.settings_get() from public, anon;
revoke all on function public.settings_put(jsonb) from public, anon;
revoke all on function public.profile_style(text, text, text, text, text[]) from public, anon;
revoke all on function public.profile_game(text, text, boolean) from public, anon;
revoke all on function public.profile_card(uuid) from public, anon;
revoke all on function public.friends_cards() from public, anon;
revoke all on function public.badges_sync(text[]) from public, anon;
revoke all on function public.lobby_invite(uuid) from public, anon;
revoke all on function public.lobby_answer(uuid, boolean) from public, anon;
revoke all on function public.lobby_leave() from public, anon;
revoke all on function public.lobby_remove(uuid) from public, anon;
revoke all on function public.lobby_beat(text, text, text[]) from public, anon;
grant execute on function public.settings_get(), public.settings_put(jsonb),
    public.profile_style(text, text, text, text, text[]), public.profile_game(text, text, boolean), public.profile_card(uuid),
    public.friends_cards(), public.badges_sync(text[]), public.lobby_invite(uuid), public.lobby_answer(uuid, boolean),
    public.lobby_leave(), public.lobby_remove(uuid), public.lobby_beat(text, text, text[]) to authenticated;

revoke all on function public.fenix_online(text) from public;
grant execute on function public.fenix_online(text) to anon, authenticated;
