-- Stop selling the Aqua Crown, Angel Halo and Dragon Wings (the app no longer shows them).
-- Inactive items leave the coin lineup, so coins_buy answers 'not_today' for them, even from older apps.
-- The rows stay (coin_owned references them); nobody owned any when this ran.

update public.coin_items set active = false
 where item in ('aqua_crown', 'angel_halo', 'dragon_wings');
