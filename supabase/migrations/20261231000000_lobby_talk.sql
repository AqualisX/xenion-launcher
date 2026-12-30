-- Talking in the lobby: chat, and the notes two phones pass each other to start a voice call.
--
-- Only people standing in the same lobby reach each other. A line of chat goes to everyone there; a call
-- note goes to one person. Voices never pass through here: the phones send them to each other directly, so
-- a call note holds the network addresses the phones need for that. Nothing is kept: a note goes when the
-- one who wrote it or gets it leaves, when the lobby closes, and after 30 minutes at the latest.
-- Tables have RLS on and no direct grants; each function checks auth.uid() itself.

create table if not exists public.lobby_notes (
    id         bigint generated always as identity primary key,
    host       uuid not null references public.profiles (user_id) on delete cascade,
    from_id    uuid not null references public.profiles (user_id) on delete cascade,
    to_id      uuid references public.profiles (user_id) on delete cascade, -- null: everyone there
    body       text not null,
    created_at timestamptz not null default now()
);
create index if not exists lobby_notes_host on public.lobby_notes (host, id);
create index if not exists lobby_notes_from on public.lobby_notes (from_id);
create index if not exists lobby_notes_to on public.lobby_notes (to_id);
create index if not exists lobby_notes_age on public.lobby_notes (created_at);

-- How much each person said, sent and read in the last minute.
create table if not exists public.lobby_talk (
    user_id uuid primary key references public.profiles (user_id) on delete cascade,
    window_ timestamptz not null default now(),
    says    integer not null default 0,
    signals integer not null default 0,
    reads   integer not null default 0
);

alter table public.lobby_notes enable row level security;
alter table public.lobby_talk enable row level security;
revoke all on public.lobby_notes, public.lobby_talk from anon, authenticated;

-- One more of [p_what] this minute; false when that is too much.
create or replace function public.lobby_talk_ok(p_what text)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    t public.lobby_talk;
begin
    insert into public.lobby_talk (user_id) values (auth.uid()) on conflict (user_id) do nothing;
    update public.lobby_talk set window_ = now(), says = 0, signals = 0, reads = 0
     where user_id = auth.uid() and window_ < now() - interval '1 minute';
    update public.lobby_talk
       set says = says + (p_what = 'say')::integer, signals = signals + (p_what = 'signal')::integer, reads = reads + (p_what = 'read')::integer
     where user_id = auth.uid() returning * into t;
    return case p_what when 'say' then t.says <= 20 when 'signal' then t.signals <= 60 when 'read' then t.reads <= 120 else false end;
end;
$$;

-- The lobby the caller stands in, or null.
create or replace function public.lobby_mine()
returns uuid
language sql
stable
security definer
set search_path = ''
as $$ select host from public.lobby_members where user_id = auth.uid() and here_until > now(); $$;

create or replace function public.lobby_blocked(p_x uuid, p_y uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$ select exists (select 1 from public.blocks where (by_id = p_x and blocked_id = p_y) or (by_id = p_y and blocked_id = p_x)); $$;

-- A line of chat for everyone in your lobby (you read it back too).
-- 'ok', 'bad' (empty or over 200 letters), 'alone', 'slow_down' or 'refused' (signed out).
create or replace function public.lobby_say(p_text text)
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_host uuid;
    v_text text;
begin
    if auth.uid() is null then return 'refused'; end if;
    v_host := public.lobby_mine();
    if v_host is null or not exists (select 1 from public.lobby_members where host = v_host and user_id <> auth.uid() and here_until > now()) then return 'alone'; end if;
    v_text := btrim(regexp_replace(coalesce(p_text, ''), '[[:space:][:cntrl:]]+', ' ', 'g'));
    if v_text = '' or char_length(v_text) > 200 then return 'bad'; end if;
    if not public.lobby_talk_ok('say') then return 'slow_down'; end if;
    insert into public.lobby_notes (host, from_id, body) values (v_host, auth.uid(), v_text);
    return 'ok';
end;
$$;

-- A call note for one person in your lobby. Same answers as lobby_say; 'alone' when they are not there.
create or replace function public.lobby_signal(p_to uuid, p_body text)
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_host uuid;
begin
    if auth.uid() is null then return 'refused'; end if;
    v_host := public.lobby_mine();
    if v_host is null or p_to is null or p_to = auth.uid() or public.lobby_blocked(auth.uid(), p_to)
       or not exists (select 1 from public.lobby_members where user_id = p_to and host = v_host and here_until > now()) then return 'alone'; end if;
    if coalesce(p_body, '') = '' or octet_length(p_body) > 16000 then return 'bad'; end if;
    if not public.lobby_talk_ok('signal') then return 'slow_down'; end if;
    delete from public.lobby_notes where created_at < now() - interval '30 minutes';
    insert into public.lobby_notes (host, from_id, to_id, body) values (v_host, auth.uid(), p_to, p_body);
    return 'ok';
end;
$$;

-- What was said and sent to you since note [p_after], from when you came in:
-- {"last": …, "mail": [{"id", "from", "kind": "chat" | "call", "body"}, …]}. null: signed out, or too often.
create or replace function public.lobby_mail(p_after bigint)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_after bigint := greatest(coalesce(p_after, 0), 0);
begin
    if auth.uid() is null then return null; end if;
    if public.lobby_mine() is null then return jsonb_build_object('last', v_after, 'mail', '[]'::jsonb); end if;
    if not public.lobby_talk_ok('read') then return null; end if;
    return (select jsonb_build_object('last', coalesce(max(n.id), v_after), 'mail', coalesce(jsonb_agg(jsonb_build_object(
                'id', n.id, 'from', n.from_id, 'kind', case when n.to_id is null then 'chat' else 'call' end, 'body', n.body) order by n.id), '[]'::jsonb))
        from (select x.* from public.lobby_notes x join public.lobby_members m on m.user_id = auth.uid() and m.host = x.host
               where x.id > v_after and x.created_at >= m.joined_at and x.created_at > now() - interval '30 minutes'
                 and (x.to_id is null or x.to_id = auth.uid()) and not public.lobby_blocked(auth.uid(), x.from_id)
               order by x.id limit 100) n);
end;
$$;

-- Someone left: what they wrote and what was for them goes; the host leaving clears the lobby's notes.
create or replace function public.lobby_notes_sweep()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    delete from public.lobby_notes where host = old.host and (old.user_id = old.host or from_id = old.user_id or to_id = old.user_id);
    return old;
end;
$$;
drop trigger if exists lobby_notes_sweep on public.lobby_members;
create trigger lobby_notes_sweep after delete on public.lobby_members for each row execute function public.lobby_notes_sweep();

revoke all on function public.lobby_talk_ok(text) from public, anon, authenticated;
revoke all on function public.lobby_mine() from public, anon, authenticated;
revoke all on function public.lobby_blocked(uuid, uuid) from public, anon, authenticated;
revoke all on function public.lobby_notes_sweep() from public, anon, authenticated;
revoke all on function public.lobby_say(text) from public, anon;
revoke all on function public.lobby_signal(uuid, text) from public, anon;
revoke all on function public.lobby_mail(bigint) from public, anon;
grant execute on function public.lobby_say(text), public.lobby_signal(uuid, text), public.lobby_mail(bigint) to authenticated;
