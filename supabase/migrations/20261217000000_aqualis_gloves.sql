-- Aqualis player list: also share the free vampire gloves (only for players who opted in).
-- Adds one column and two new RPCs. The old claim/lookup stay as they are, so older apps keep working.
-- Stored value: 'vampire' (gloves with their mist and bats) or 'vampire_plain' (gloves only), or null.

alter table public.aqualis_players
    add column if not exists gloves text
    check (gloves is null or gloves in ('vampire', 'vampire_plain'));

-- Same as claim, plus the gloves.
create or replace function public.claim_look(p_name text, p_uuid uuid, p_secret text, p_cape text, p_gloves text)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_lower  text := lower(p_name);
    v_hash   bytea;
    v_cape   text := nullif(p_cape, '');
    v_gloves text := nullif(p_gloves, '');
    v_old    bytea;
begin
    if p_name is null or p_name !~ '^[A-Za-z0-9_]{1,16}$' then return false; end if;
    if p_secret is null or p_secret !~ '^[0-9a-f]{64}$' then return false; end if;
    if v_cape is not null and v_cape not in ('tide', 'aurora', 'mark', 'frost', 'abyss', 'coral') then v_cape := null; end if;
    if v_gloves is not null and v_gloves not in ('vampire', 'vampire_plain') then v_gloves := null; end if;
    v_hash := extensions.digest(p_secret, 'sha256');

    select secret_hash into v_old from public.aqualis_players where name_lower = v_lower for update;
    if found then
        if v_old <> v_hash then return false; end if;
        update public.aqualis_players
           set name = p_name, uuid = p_uuid, cape = v_cape, gloves = v_gloves, last_seen = now()
         where name_lower = v_lower;
    else
        insert into public.aqualis_players (name_lower, name, uuid, secret_hash, cape, gloves)
        values (v_lower, p_name, p_uuid, v_hash, v_cape, v_gloves)
        on conflict (name_lower) do nothing;
        if not found then return false; end if;
    end if;
    return true;
end;
$$;

-- Same as lookup, plus the gloves.
create or replace function public.lookup_look(p_names text[])
returns table (name text, cape text, gloves text)
language sql
stable
security definer
set search_path = ''
as $$
    select p.name, p.cape, p.gloves
      from public.aqualis_players p
     where p.name_lower = any (
               select lower(n) from unnest(p_names[1:100]) as n
           )
       and p.last_seen > now() - interval '30 days';
$$;

revoke all on function public.claim_look(text, uuid, text, text, text) from public;
revoke all on function public.lookup_look(text[]) from public;
grant execute on function public.claim_look(text, uuid, text, text, text) to anon;
grant execute on function public.lookup_look(text[]) to anon;
revoke execute on function public.claim_look(text, uuid, text, text, text) from authenticated;
revoke execute on function public.lookup_look(text[]) from authenticated;
