# Aqualis player list (Supabase)

Lets players who turn it on show the Aqualis mark in front of their name tag, and their
preset cape, to other Aqualis players. Pictures you upload as a cape never leave the phone.

## What is stored

Only for players who opted in: player name, Minecraft UUID, a SHA-256 hash of a random secret
kept on that phone, the preset cape id and when they were last seen. Nothing else.

## Set up

1. Create a Supabase project (for example "aqualis").
2. Run `migrations/20261210000000_aqualis_players.sql` in the SQL editor (or `supabase db push`).
3. Build the app with the project URL and the publishable (anon) key:
   `XENION_AQUALIS_URL=https://<ref>.supabase.co XENION_AQUALIS_KEY=<publishable key>`.
   The publishable key is meant to be public; the table is only reachable through the
   `claim`, `lookup` and `forget` functions.

## Limits

- Names are first come, first served per install. The server cannot check that a player
  really owns a Minecraft account, so the mark means "uses Aqualis", not "verified".
- `lookup` answers at most 100 names per call and only players seen in the last 30 days.
