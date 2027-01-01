-- A wallet whose coins never run out, for the people who make Fenix.
--
-- It is switched on by hand, in the database, for one account; no function the app can call sets it, and
-- who has it is not written down here. Such an account pays nothing and may take anything that is for sale
-- on any day, not only today's three. Everyone else's prices, lineup and limits stay as they were.
-- No existing function changes what it answers, so older apps go on working.

alter table public.coin_wallets add column if not exists unlimited boolean not null default false;

create or replace function public.coin_buy_w(p_id uuid, p_item text)
returns table (result text, balance integer)
language plpgsql
security definer
set search_path = ''
as $$
#variable_conflict use_column
declare
    v_bal   integer;
    v_free  boolean;
    v_price integer;
begin
    select w.balance, w.unlimited into v_bal, v_free from public.coin_wallets w where w.id = p_id for update;
    if not found then return query select 'refused'::text, null::integer; return; end if;
    if exists (select 1 from public.coin_owned o where o.wallet_id = p_id and o.item = p_item) then
        return query select 'owned'::text, v_bal; return;
    end if;
    if v_free then
        if not exists (select 1 from public.coin_items i where i.item = p_item and i.active) then
            return query select 'not_today'::text, v_bal; return;
        end if;
        v_price := 0;
    else
        select l.price into v_price from public.coin_lineup_for((now() at time zone 'utc')::date) l where l.item = p_item;
        if v_price is null then return query select 'not_today'::text, v_bal; return; end if;
        update public.coin_wallets set balance = balance - v_price where id = p_id and balance >= v_price;
        if not found then return query select 'too_poor'::text, v_bal; return; end if;
    end if;
    insert into public.coin_owned (wallet_id, item, price) values (p_id, p_item, v_price);
    return query select 'ok'::text, w2.balance from public.coin_wallets w2 where w2.id = p_id;
end;
$$;

-- Whether the signed-in user's coins never run out.
create or replace function public.me_coins_unlimited()
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select coalesce((select w.unlimited from public.coin_wallets w where w.user_id = auth.uid()), false);
$$;

-- What the signed-in user can buy now: today's three, or everything for an unlimited wallet.
create or replace function public.me_coins_lineup()
returns table (item text, kind text, title text, price integer, next_in integer)
language sql
stable
security definer
set search_path = ''
as $$
    select i.item, i.kind, i.title, i.price, 0
      from public.coin_items i
     where i.active and public.me_coins_unlimited()
    union all
    select l.item, l.kind, l.title, l.price, l.next_in
      from public.coins_lineup() l
     where not public.me_coins_unlimited();
$$;

revoke all on function public.coin_buy_w(uuid, text) from public, anon, authenticated;
revoke all on function public.me_coins_unlimited() from public, anon;
revoke all on function public.me_coins_lineup() from public, anon;
grant execute on function public.me_coins_unlimited() to authenticated;
grant execute on function public.me_coins_lineup() to authenticated;
