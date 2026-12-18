-- The vampire wings: 600 Aqua Coins in the Shop, a 'back' item others can see.
-- Active and not free, so they are in the coin lineup (coins_buy sells them) and coins_redeem refuses them.
-- claim_wear / lookup_wear already share Shop items only while the linked wallet owns them.

insert into public.coin_items (item, kind, title, price, active, free)
values ('vampire_wings', 'back', 'Vampire Wings', 600, true, false)
on conflict (item) do update
    set kind = excluded.kind, title = excluded.title, price = excluded.price,
        active = excluded.active, free = excluded.free;
