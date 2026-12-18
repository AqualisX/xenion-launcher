# Aqualis accounts, profile, friends and the new Shop: design

Date: 2026-12-18. Approved by the owner in chat (all four parts, one release).

## Why

The coins, the items you bought and your settings are tied to one install through a random key on
the phone. Lose the phone or reinstall, and they are gone. Players also want a profile they can make
their own and a way to see which friends are on and what they are playing. The Shop shows its items
as small cards and the 3D preview was hard to read.

## Goals

1. **Accounts (optional).** Sign in with Google or with email and password. Signing in keeps your
   coins, items and profile on the Aqualis server, so they follow you to a new phone.
2. **Profile.** Your name, your 3D player, the cosmetics you own, and a banner you choose (a preset
   or your own picture).
3. **Friends.** Add a friend by friend code or player name. Accept, decline, remove and block.
   A dashboard shows which friends are online, the game version they play and the server they are on.
   In game, a small toast says when a friend comes online.
4. **New Shop.** A big 3D player on the left wears whatever item you are looking at. Item cards on
   the right show today's lineup, the free items and what you own.

## Non-goals

- No chat, no parties, and no joining a friend's server from the dashboard (that was option ค,
  which was not picked).
- No full friends list inside the game. The game only shows "friend came online" toasts. A pause
  screen list is a possible later round.
- No accounts in the "Aqualis Test" app. It stays fully local and never touches the server wallet
  or real accounts.
- No Microsoft or Discord sign-in in this round.

## Anti-goals (would be a failure even if it works)

- Signing in becomes required to play.
- Coins or items can be gained by editing files, replaying requests or moving coins between people.
- A friend, or anyone else, can see your email, your exact IP or a private server address.
- A secret (Google client secret, service-role key) ends up in the app or the repo.
- The 3D preview covers other UI again (see 2.26.2).

## Constraints (carried from the project rules)

- The Supabase project is `hweucdzrpkgndroslwrb`. Every production SQL change needs the owner's
  explicit OK before it runs.
- The app uses only the publishable (anon) key plus the signed-in user's access token. Tables have
  RLS on, and the app reaches them through `security definer` RPCs.
- Never put a client secret in the app. Never send tokens in chat. Store tokens only in app-private
  storage, encrypted with an Android Keystore key.
- HTTPS only. Personal data is limited to what each feature needs, and "Delete my Aqualis data"
  deletes all of it, the account included.
- UI copy in English. Same design language as the current app: dark, glass, accent colour, no
  orange or gold, and nothing copied from Dawn Client.

## Approaches considered

| Approach | Trade-off |
|---|---|
| **A. Supabase Auth plus new `me_*` RPCs (picked)** | Uses the backend we already run. Google sign-in goes through Android Credential Manager, then Supabase `id_token` sign-in, so there is no browser hop and no secret in the app. The wallet logic is shared through internal functions. |
| B. Keep device keys and add a "transfer code" between phones | No sign-in needed, but no profile or friends identity, and a leaked code moves everything. |
| C. Firebase Auth alongside Supabase | Two backends, two sets of rules, and third-party SDK weight for no gain. |

The Shop has two options:

- **One big shared 3D view (picked).** One GL view, so it is cheap. Tapping a card puts that item on
  the player.
- **A 3D view in every card.** Several GL contexts at once is heavy on phones, and that is the kind
  of thing that went wrong before.

## How it works

### Accounts

- Sign-in sheet (opened from the coin chip, the Profile page, the reminder banner or Settings):
  "Continue with Google" and "Use email". The email form has Sign in, Create account (with a
  confirmation email from Supabase) and Forgot password.
- Google: Credential Manager `GetSignInWithGoogleOption` with a hashed nonce gives an ID token, which
  is sent to `POST /auth/v1/token?grant_type=id_token` (`provider: google`). The Google **Web client
  ID** is public and goes in `BuildConfig`. The owner creates the OAuth clients (Web, plus an Android
  client with the release package and certificate SHA-1) and enables Google in Supabase Auth.
- Session: the access token is kept in memory. The refresh token is stored AES-GCM encrypted with a
  Keystore key (`account.session`), refreshed before it expires, and cleared on sign-out. Calls with
  an expired token refresh once, then fall back to signed-out.
- Not forced: if you are signed out, a small banner on Home and in the Shop says "Sign in to keep your
  coins and items on any phone". It shows at most once every 3 days and has "Not now". It never
  covers Play.
- First sign-in on a phone that has a device wallet: `account_link_wallet(p_secret)` moves it into
  the account. If the account has no wallet, the device wallet becomes the account's. If it already
  has one, the server adds the balance, merges the owned items, keeps the larger "earned today" so
  the daily cap still holds, and deletes the device wallet. The app then deletes its device key.
  From then on, wallet calls use the `me_*` versions.
- Signed-in wallet calls are `me_coins_open()`, `me_coins_beat()`, `me_coins_buy(item)`,
  `me_coins_redeem(item)` and `me_claim_wear(...)`. They share the existing logic through internal
  functions that take a wallet id, so the rules (rate limit, daily cap, lineup, prices) stay in one
  place.

### Profile

- `profiles`:
  - `user_id` (primary key, references `auth.users`, on delete cascade)
  - `name` (player name, 3–16, `[A-Za-z0-9_]`, unique ignoring case)
  - `friend_code` (8 chars, made by the server)
  - `banner` (a preset id or `custom`)
  - `show_activity` (default true)
  - timestamps
- Banner presets are app-drawn gradients and art (about 8). A custom picture is picked from the
  gallery, cropped to 3:1, downscaled to 1200×400 WebP under 300 KB on the phone, and uploaded to a
  private Storage bucket `banners/{uid}/banner.webp`. Storage rules: the owner writes, and the owner
  plus friends read.
- The Profile page opens from the avatar at the top right. It has the banner at the top, the 3D player
  over its lower edge, the name, the friend code (tap to copy), owned cosmetics, and Edit (name,
  banner, show activity). Sign out is here too.

### Friends and the dashboard

- Tables:
  - `friend_requests(from_id, to_id, created_at)`
  - `friends(a, b, since)` with `a < b`
  - `blocks(by_id, blocked_id)`
  - `presence(user_id, online_until, version, server, updated_at)`
- RPCs:
  - `friend_request(p_code_or_name)`, which is rate limited (20 a day) and returns a plain result
    such as sent, already friends, not found or blocked. It never says whether someone blocked you.
  - `friend_respond(p_from, p_accept)`, `friend_remove(p_id)`, `friend_block(p_id)`
  - `friends_list()`, which returns names, banners, online state, version and server, plus incoming
    and outgoing requests
- Presence: while the game is on screen, the app calls `presence_beat(version, server)` every 60 s.
  It is skipped when `show_activity` is off, and then you appear offline. `online_until = now() +
  3 min`, so a crash just times out. On leaving the game, `presence_leave()`.
- Server shown to friends:
  - "Singleplayer" for a local world.
  - The host name for a named server.
  - "A private server" for an IP address, a LAN address or a local address, so raw IPs are never
    shared.
- Dashboard: a new tab (people icon) with three sections. Online friends (banner strip, head, name,
  "Playing 1.21.11 on play.example.net"), then Offline friends, then Requests (accept or decline). A
  top bar has Add friend (code or name) and your own code. It refreshes every 30 s while open and
  when you pull down. Signed-out view: one card explaining what you need and a Sign in button.
- In game: when a friend goes from offline to online during play, the app sends
  `<token> friend <name>` over the existing command link, and the mod shows a small custom toast
  (no vanilla toast art). There is at most one toast per friend per 10 minutes.

### New Shop

- Layout:
  - **Left (about 40%):** a big 3D player in its own box (TextureView), with the item you are
    looking at put on. Drag to turn it. A "Mist and bats" toggle shows for items with an aura.
  - **Right:** a coin balance header, then:
    - "Today" (3 lineup cards with a countdown to the next lineup)
    - "Free" (gloves, capes)
    - "Owned" (the things you own, each with a Wear toggle)
- A card shows the name, kind, price or "Owned", and Buy or Wear. Tapping a card previews it on the
  left without buying.
- With no network: cached lineup and owned items with a quiet "Offline" note, and Buy is disabled.

### Deleting data

"Delete my Aqualis data" (Settings), when signed in, also calls `account_delete()`. That deletes the
wallet, owned items, profile, banner files, friends, requests, blocks and presence, then the auth
user. Then the app signs out. The device-only path stays as it is today.

## Security notes

- Every RPC checks `auth.uid()` itself. No table gets direct grants.
- Rate limits: friend requests 20 a day, `presence_beat` at most 1 per 30 s, and profile edits
  10 an hour.
- Names are validated on the server. Banner uploads are limited to `image/webp` and `image/jpeg`
  (300 KB), with the path forced to the caller's uid.
- Emails are never returned by any RPC.
- The app's privacy text gains a section on accounts, friends and presence.

## Testing

- SQL: run each migration on a local Postgres 16 with a stub `auth` schema before asking to apply
  it. Scripted checks cover linking (both merge cases), the cap kept after a merge, `me_*` refusing
  without a token, friends RLS, presence hiding, the private-IP rule and `account_delete`.
- App: unit tests for the pure parts:
  - JSON parsing
  - the server-name rule
  - reminder timing
  - session expiry logic
  - the banner downscale size
  - the toast rate limit
- Compose tests for the Friends, Profile and Shop pages with fake data.
- Mod: the friend toast command is parsed and rate limited.

## Left to the builder

- Exact banner preset art (original, in the app's palette).
- The icon for the Friends tab (people glyph in the existing icon set).
- Wording of empty states.
