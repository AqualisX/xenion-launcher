-- The bot keeps only information and announcements: linking Fenix IDs and coins are gone from it.
-- Applied when every table dropped here was empty. discord_config and discord_turn stay.

drop function if exists public.me_discord(), public.me_discord_code(), public.me_discord_unlink(),
    public.discord_link(text, text), public.discord_me(text), public.discord_daily(text),
    public.discord_gift_new(integer, integer, integer), public.discord_gift_take(text, uuid), public.discord_unlink(text),
    public.discord_pay(text, uuid, text, integer);
drop table if exists public.discord_links, public.discord_codes, public.discord_tries, public.discord_paid, public.discord_gifts;
delete from public.discord_config where k in ('role_updates', 'test');
