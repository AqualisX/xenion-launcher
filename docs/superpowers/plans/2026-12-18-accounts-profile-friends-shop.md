# Accounts, Profile, Friends and new Shop Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add optional Aqualis accounts (Google and email) that carry the coins, items, a profile with a custom banner, and friends with an online dashboard. Rebuild the Shop around one big 3D preview.

**Architecture:**
- Server: Supabase Auth plus new `security definer` RPCs that check `auth.uid()`. They share the existing wallet rules through internal functions that take a wallet id.
- App: a new `cloud` package talks to `/auth/v1` and to the RPCs with the user's token.
- UI: Compose pages for Sign-in, Profile, Friends and the Shop.
- Game: the mod gets one new command-link message for friend toasts.

**Tech Stack:** Kotlin, Compose, HttpURLConnection, `androidx.credentials` with `com.google.android.libraries.identity.googleid`, Android Keystore AES-GCM, Supabase (Postgres 16 SQL, Storage), Fabric mod in Java.

**Spec:** `docs/superpowers/specs/2026-12-18-accounts-profile-friends-shop-design.md`

## Global Constraints

- Production SQL on `hweucdzrpkgndroslwrb` runs only after the owner says yes to that migration. Test every migration on local Postgres 16 with a stub `auth` schema first.
- No client secret or service-role key in the app or the repo. The Google **Web client ID** goes in `BuildConfig.GOOGLE_WEB_CLIENT_ID` (env `XENION_GOOGLE_CLIENT_ID`, default `""`). When it is empty, the Google button is hidden.
- The sandbox build (`BuildConfig.SANDBOX`) has no accounts. `Cloud.enabled` is false there, and the sign-in UI shows "Not in the test app".
- The refresh token is stored only AES-GCM encrypted with a Keystore key, in `filesDir/account.session`. It is never logged (EngineLog redaction already scrubs `eyJ…` tokens: check this).
- Friends never see an email or a raw IP. Server text shown is "Singleplayer", a host name, or "A private server".
- UI copy is English. The look is the existing dark glass with the accent colour, and no orange or gold.
- The commit trailer is as in the session rules. Commit to `main`. No amend, no force push.
- The version for this release is 2.27.0 (versionCode 120), with a News item 120.

## Review Focus

1. **Signing in while a device wallet exists, and the account already has a wallet.** The balances add up, the items merge, the device wallet is gone, and the daily cap still holds. Test this in the SQL script of Task 1.
2. **An expired access token mid-session.** One refresh, then retry. If the refresh fails, sign out quietly, and the coins chip falls back to signed-out. Test: `SessionTest.expiredTokenRefreshesOnce`.
3. **A server address that is an IP, LAN or localhost.** It must show as "A private server". Test: `ActivityTextTest`.
4. **A friend request to yourself, to someone who blocked you, or the 21st in a day.** Each is refused, and none reveals a block. Test this in the SQL script of Task 2.
5. **Offline Shop.** It shows cached owned items, Buy is disabled, and there is no crash. Test: `ShopPageTest.offlineDisablesBuy`.

---

### Task 1: Server — accounts and wallet linking (migration `20261223000000_accounts.sql`)

**Files:**
- Create: `supabase/migrations/20261223000000_accounts.sql`
- Create: `supabase/tests/accounts_test.sql` (local-only script, run with psql)

**Interfaces:**
- Produces RPCs (all `security definer`, `set search_path=''`, granted to `authenticated` only):
  - `account_link_wallet(p_secret text) returns jsonb` gives `{"result":"linked"|"merged"|"none"}`
  - `me_coins_open() returns table(balance int, earned_today int, owned text[])`
  - `me_coins_beat() returns table(balance int, earned_today int)`
  - `me_coins_buy(p_item text) returns table(result text, balance int)`
  - `me_coins_redeem(p_item text) returns text`
  - `me_claim_wear(p_name text, p_uuid uuid, p_secret text, p_cape text, p_gloves text, p_wear text) returns boolean` checks ownership against the caller's account wallet
  - `account_delete() returns boolean`
- Schema: `coin_wallets.user_id uuid unique references auth.users on delete set null`, and `secret_hash` becomes nullable (an account wallet has none).

- [ ] **Step 1: Write `accounts_test.sql`.** It makes a stub `auth.users`, defines `auth.uid()` from a `set_config('request.jwt.claim.sub', …)` setting, and loads the earlier coin migrations in order. Then it asserts with `do $$ … assert … $$`:
  - A device wallet with 300 linked to a fresh account gives "linked", and `me_coins_open()` returns 300.
  - A second device wallet (300, owns `vampire_gloves`) linked to the same account gives "merged" with a balance of 600. The owned items include `vampire_gloves`, and the second device wallet's row is gone.
  - Merge with earned_today 100 and 50 keeps `earned_today = 100`.
  - `me_coins_open()` with no `sub` set raises or returns no row.
  - `me_coins_buy` of an item not in today's lineup gives `not_today`.
  - `account_delete()` removes the wallet, its owned rows and the `auth.users` row.
- [ ] **Step 2: Run it against local PG 16. It should FAIL, because the functions don't exist yet.**
  Run: `psql -v ON_ERROR_STOP=1 -f supabase/tests/accounts_test.sql`
- [ ] **Step 3: Write the migration.**
  - Refactor the bodies of `coins_open`, `coins_beat`, `coins_buy` and `coins_redeem` into internal `coin_*_w(p_wallet uuid)` functions. These are not granted.
  - The old secret functions call `coin_wallet_for` and then the `_w` function. The new `me_*` functions select the wallet by `user_id = auth.uid() for update`, apply the same 30-a-minute rate limit, and call the `_w` function.
  - `me_coins_open` makes the account wallet with 300 coins if it has none, and is limited by the existing `coin_limits` flood guard.
- [ ] **Step 4: Run the test script. PASS.**
- [ ] **Step 5: Commit** (`supabase/migrations/…_accounts.sql`, `supabase/tests/accounts_test.sql`).

### Task 2: Server — profiles, friends, presence, banners (migration `20261223000100_social.sql`)

**Files:**
- Create: `supabase/migrations/20261223000100_social.sql`
- Create: `supabase/tests/social_test.sql`

**Interfaces (all `authenticated` only):**
- `profile_me() returns jsonb` gives `{name, friend_code, banner, show_activity}` and makes the profile on first call, with `name=null`.
- `profile_update(p_name text, p_banner text, p_show_activity boolean) returns text`. The result is `ok`, `name_taken`, `bad_name` or `slow_down` (more than 10 an hour).
- `friend_request(p_who text) returns text`, where `p_who` is an 8-char code or a name. The result is `sent`, `friends` (auto-accepted when they had already asked you), `already`, `not_found` or `slow_down`. Asking yourself, or someone who blocked you, gives `not_found`.
- `friend_respond(p_from uuid, p_accept boolean) returns boolean`
- `friend_remove(p_id uuid) returns boolean`
- `friend_block(p_id uuid) returns boolean`
- `friends_list() returns table(id uuid, name text, banner text, state text, online boolean, version text, server text)`. Here `state` is `friend`, `incoming` or `outgoing`.
- `presence_beat(p_version text, p_server text) returns boolean` sets `online_until = now() + 3 min`. Calls closer than 30 s are ignored. `p_version` must match `^[0-9a-z.\-]{1,16}$`. `p_server` must match `^(Singleplayer|A private server|[a-z0-9.\-]{1,64})$`, otherwise it is stored as `null`.
- `presence_leave() returns boolean`
- Storage: a bucket `banners` (private, 300 KB, `image/webp` and `image/jpeg`).
  - Policies: insert and update where `(storage.foldername(name))[1] = auth.uid()::text`.
  - Select for the owner or `public.is_friend(auth.uid(), owner)`.
- `account_delete()` (from Task 1) is extended to remove the profile, friends, requests, blocks and presence. Banner objects are deleted by the app before the call, through the Storage API.

- [ ] **Step 1: Write `social_test.sql`** with three stub users A, B and C. It asserts:
  - A requests B by code, giving `sent`.
  - B's `friends_list` has A as `incoming`.
  - B accepts, and both see `friend`.
  - A beats `("1.21.11","play.example.net")`. B sees A online with that server.
  - `presence_beat` with `"192.168.1.5"` stores `null`. This is enforced on the server too, as a second guard.
  - A turns `show_activity` off. B sees A offline.
  - C blocks A. A's request to C gives `not_found`.
  - The 21st request in a day gives `slow_down`.
  - A requesting A gives `not_found`.
  - The name `"ab"` gives `bad_name`.
  - A second user taking `"Xeno_F1"` in a different case gives `name_taken`.
- [ ] **Step 2: Run it. It should FAIL.**
- [ ] **Step 3: Write the migration** (tables from the spec, RLS on, no direct grants, and the functions above).
- [ ] **Step 4: Run it. PASS. Also re-run `accounts_test.sql`. PASS.**
- [ ] **Step 5: Commit.**
- [ ] **Step 6: Ask the owner** to approve applying both migrations to production, in one message that lists what they add. Apply them only after a yes. Then confirm with `list_tables` and an anonymous call to `me_coins_open` that is refused.

### Task 3: App — the `cloud` client (session, auth, RPC)

**Files:**
- Create: `app/src/main/kotlin/com/xenoorigin/xenion/cloud/Session.kt`
- Create: `app/src/main/kotlin/com/xenoorigin/xenion/cloud/SessionStore.kt` (Keystore AES-GCM)
- Create: `app/src/main/kotlin/com/xenoorigin/xenion/cloud/Cloud.kt`
- Create: `app/src/main/kotlin/com/xenoorigin/xenion/cloud/GoogleSignIn.kt`
- Modify: `app/build.gradle.kts`. Add `androidx.credentials:credentials:1.5.0`, `androidx.credentials:credentials-play-services-auth:1.5.0`, `com.google.android.libraries.identity.googleid:googleid:1.1.1` (check the latest stable versions on Google Maven before adding), and `buildConfigField GOOGLE_WEB_CLIENT_ID`.
- Test: `app/src/test/kotlin/com/xenoorigin/xenion/cloud/SessionTest.kt`

**Interfaces:**
- `data class Session(val access: String, val refresh: String, val expiresAt: Long, val userId: String, val email: String?)`
- `object Session.Parse { fun token(json: String, nowMs: Long): Session? }` parses Supabase's `{"access_token","refresh_token","expires_in","user":{"id","email"}}`.
- `object Cloud`:
  - `val enabled: Boolean`, which is `!BuildConfig.SANDBOX && AqualisList.configured`
  - `fun current(filesDir): Session?`
  - `fun signInEmail(filesDir, email, password): Result`
  - `fun signUpEmail(filesDir, email, password): Result`, where `Result` is OK, CHECK_EMAIL, WRONG, TAKEN, WEAK, OFFLINE or SLOW
  - `fun resetPassword(email): Boolean?`
  - `fun signInGoogle(filesDir, idToken, rawNonce): Result`
  - `fun signOut(filesDir)`
  - `fun rpc(filesDir, fn, body): String?`, which adds `Authorization: Bearer`, refreshes once on 401 or when within 60 s of expiry, and signs out if the refresh fails
- `SessionStore.save(filesDir, refresh: String)`, `load(filesDir): String?`, `clear(filesDir)`, using Keystore alias `aqualis_session`.
- `suspend fun GoogleSignIn.idToken(activity, webClientId): Pair<String,String>?` returns the id token and the raw nonce. The SHA-256 nonce goes to Google, and the raw nonce goes to Supabase.

- [ ] **Step 1: Failing tests:**
  - `parsesTokenResponse`: sample JSON gives the fields, with `expiresAt = now + expires_in*1000`.
  - `expiredTokenRefreshesOnce`: a fake transport returns 401 then 200. `rpc` makes exactly 2 data calls and 1 refresh call.
  - `failedRefreshSignsOut`: the refresh returns 400, the session becomes null, and `SessionStore` is cleared. Use a temp dir and a fake store.
  - `sandboxHasNoCloud`: `Cloud.enabled` is false when sandbox.
  - `errorCodesMapToResult`: `invalid_credentials` gives WRONG, `user_already_exists` gives TAKEN, `weak_password` gives WEAK, and 429 gives SLOW.
  The transport is injectable: `var transport: (method, url, headers, body) -> Pair<Int,String>?`.
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests '*SessionTest*'`. It should FAIL.
- [ ] **Step 3: Implement** the four files. `SessionStore` on JVM tests is swapped through an interface: `Cloud.store: Store`.
- [ ] **Step 4: Run it. PASS.**
- [ ] **Step 5: Commit.**

### Task 4: App — wallet on the account, linking, reminder, delete

**Files:**
- Modify: `engine/AquaCoins.kt`
- Modify: `ui/Pages.kt` (delete my data)
- Modify: `engine/AqualisList.kt` (claim_wear through `me_claim_wear` when signed in)
- Create: `cloud/Reminder.kt`
- Test: `AquaCoinsAccountTest.kt`, `ReminderTest.kt`

**Interfaces:**
- `AquaCoins.open/beat/buy/redeem` use `Cloud.rpc("me_…")` when `Cloud.current != null`. Otherwise they use the secret path as today. They parse with the existing parsers. For `me_coins_open`, `owned` is a text array in the same shape.
- `AquaCoins.linkAfterSignIn(filesDir): String?` calls `account_link_wallet(existingSecret)` when a device key exists. On `linked` or `merged` it deletes the key file and returns the result. Otherwise it returns null.
- `Reminder.due(lastShownMs: Long?, nowMs: Long, signedIn: Boolean): Boolean` is true when signed out and either never shown or at least 3 days ago. `Reminder.shown(filesDir, now)` stores the time.
- Delete my data: when signed in, delete the banner object (Storage `DELETE /storage/v1/object/banners/{uid}/banner.webp`), then `account_delete`, then `Cloud.signOut`. Then the existing device paths.

- [ ] **Step 1: Failing tests:**
  - `signedInBuyUsesMeRpc` (a fake Cloud transport records the URL `…/rpc/me_coins_buy`)
  - `linkDeletesDeviceKeyOnMerge`
  - `linkKeepsKeyWhenOffline`
  - `ReminderTest`: never shown gives true, 2 days ago gives false, 3 days ago gives true, and signed in gives false.
- [ ] **Step 2: Run them. FAIL.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run them. PASS.**
- [ ] **Step 5: Commit.**

### Task 5: App — Sign-in sheet and Profile page

**Files:**
- Create: `ui/SignIn.kt`
- Create: `ui/Profile.kt`
- Create: `ui/Banners.kt` (8 original preset banners drawn with Compose brushes and shapes)
- Create: `cloud/Profiles.kt`
- Modify: `ui/Screens.kt` (avatar opens Profile, reminder banner on Home and Shop)
- Modify: `ui/LauncherViewModel.kt` (`account`, `profile` state, `refreshCloud()`)
- Test: `ProfilesTest.kt` (parse `profile_me`, update results, banner downscale size), `SignInSheetTest.kt` (Robolectric Compose)

**Interfaces:**
- `data class MyProfile(val name: String?, val friendCode: String, val banner: String, val showActivity: Boolean)`
- `Profiles.me(filesDir): MyProfile?`
- `Profiles.update(filesDir, name, banner, show): String`
- `Profiles.uploadBanner(filesDir, bmp: Bitmap): Boolean`
- `Profiles.bannerBytes(bmp): ByteArray`: crop to 3:1 at the centre, scale to 1200×400, WebP lossy at a quality stepped down from 85 until the size is at most 300 KB.
- `Profiles.downloadBanner(filesDir, userId): Bitmap?`, cached in `cacheDir/banners/`.
- `@Composable fun SignInSheet(vm, onDone)`: Google button (only if the client ID is set), email fields, Create account, Forgot password, and plain error lines from `Cloud.Result`.
- `@Composable fun ProfilePage(vm)`: banner (16:5 box), 3D `SkinView` overlapping its bottom (inside its own box), name, friend code chip (copy), owned cosmetics row, Edit sheet, Sign out.

- [ ] **Step 1: Failing tests:**
  - `bannerBytesFitLimit`: a 4000×3000 noise bitmap gives at most 300 KB and decodes to 1200×400.
  - `parsesProfile`
  - `signInSheetHidesGoogleWithoutClientId`
  - `wrongPasswordShowsMessage` (fake transport)
- [ ] **Step 2: Run them. FAIL.**
- [ ] **Step 3: Implement.** After a successful sign-in, call `AquaCoins.linkAfterSignIn`, then `vm.refreshCloud()`. If the profile name is null, prefill it with the active Minecraft name.
- [ ] **Step 4: Run them. PASS.**
- [ ] **Step 5: Commit.**

### Task 6: App and mod — Friends tab, presence, in-game toast

**Files:**
- Create: `cloud/Friends.kt`
- Create: `cloud/ActivityText.kt`
- Create: `ui/Friends.kt`
- Modify: `ui/LauncherViewModel.kt` (add `Tab.FRIENDS` after `COSMETICS`)
- Modify: the tab bar in `ui/Screens.kt` (people glyph in `Glyph`)
- Modify: `engine/GamePanel.kt` (presence beat each 60 s while on screen, leave on exit, friend-online diff sends `friend <name>`)
- Create: `client-mod/src/main/java/com/xenoorigin/xenion/client/FriendToast.java`
- Modify: `client-mod/src/main/java/com/xenoorigin/xenion/client/CommandLink.java`
- Test: `FriendsTest.kt`, `ActivityTextTest.kt`, `FriendsPageTest.kt`, plus mod `FriendToastTest` (JUnit in client-mod, if test setup exists; otherwise a pure static method checked by an app test copy)

**Interfaces:**
- `data class Friend(val id: String, val name: String, val banner: String, val state: String, val online: Boolean, val version: String?, val server: String?)`
- `Friends.list(filesDir): List<Friend>?`, `request(filesDir, who): String`, `respond(filesDir, id, accept)`, `remove(filesDir, id)`, `block(filesDir, id)`, `beat(filesDir, version, server)`, `leave(filesDir)`
- `ActivityText.server(address: String?): String`:
  - null, `-` or empty gives "Singleplayer"
  - an IPv4 or IPv6 literal, `localhost`, or a `.local` or `.lan` suffix gives "A private server"
  - anything else is the lower-cased host without the port
- `ActivityText.line(f: Friend): String` gives "Playing 1.21.11 on play.example.net", "Playing 1.21.11 · Singleplayer", "Online" or "Offline".
- `Friends.newlyOnline(before: Set<String>, now: List<Friend>): List<String>` returns names.
- Mod: `FriendToast.show(String name)` draws a custom small panel (top right, 3 s, app accent, head icon) through the existing HUD render hook. `FriendToast.allow(name, nowMs)` allows at most one per name per 10 min.

- [ ] **Step 1: Failing tests:**
  - `ActivityTextTest`: `192.168.1.5:25565`, `10.0.0.2`, `[::1]`, `localhost` and `myhome.local` give private. `Play.Example.net:25565` gives `play.example.net`. Null gives Singleplayer.
  - `FriendsTest`: parse a list with incoming, outgoing and friend rows, and `newlyOnline`.
  - `FriendsPageTest`: signed out shows the Sign in card. With fake data it shows Online, Offline and Requests sections, and the Accept button calls respond.
  - Toast rate limit.
- [ ] **Step 2: Run them. FAIL.**
- [ ] **Step 3: Implement.** The dashboard polls every 30 s while the tab is visible, through `LaunchedEffect`. GamePanel polls `friends_list` every 60 s during play, only when signed in.
- [ ] **Step 4: Run them. PASS. Build the mod:** `./gradlew -p client-mod build`, then bump mod_version to 0.17.0.
- [ ] **Step 5: Commit.**

### Task 7: App — new Shop page

**Files:**
- Modify (rewrite): `ui/Shop.kt`
- Modify: `ui/Cosmetics.kt`, if shared pickers move
- Test: `ShopPageTest.kt`

**Interfaces:**
- `@Composable fun ShopPage(vm)`: a `Row`.
  - Left (`weight(0.4f)`): a `SkinView` showing `preview: ShopItem?` on top of what you wear (wings, gloves or cape), with a toggle for "Mist and bats" when the item has an aura.
  - Right (`weight(0.6f)`, scroll): balance header, "Today" (lineup cards with a countdown), "Free" (gloves and capes), "Owned" (Wear toggles), and the sign-in reminder card when due.
- `data class ShopItem(val id: String, val kind: String, val title: String, val price: Int?, val owned: Boolean, val worn: Boolean)`
- `fun shopItems(lineup, owned, worn): List<ShopItem>` is pure, so it can be tested.
- Card tap sets `preview`. The Buy button is enabled only when online and the balance is at least the price.

- [ ] **Step 1: Failing tests:**
  - `shopItemsMarksOwnedAndWorn`
  - `tappingCardPreviewsIt` (Compose: tapping the card sets the preview label "Trying on: Vampire wings")
  - `offlineDisablesBuy`
  - `tooPoorDisablesBuy`
- [ ] **Step 2: Run them. FAIL.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run them. PASS.**
- [ ] **Step 5: Commit.**

### Task 8: Ship 2.27.0

**Files:**
- Modify: `app/build.gradle.kts` (120 / 2.27.0)
- Modify: `ui/News.kt` (item 120)
- Modify: `ui/Pages.kt` privacy text (accounts, friends, presence)
- Create: `docs/google-sign-in-setup-th.md`. This is the Thai guide: make the Web and Android OAuth clients with the release package `com.xenoorigin.xenion` and the cert SHA-1 from `apksigner`, paste the Web client ID into Supabase Auth → Google (Client IDs), leave "Skip nonce check" off, and set the GitHub secret `XENION_GOOGLE_CLIENT_ID`. The client secret goes only into the Supabase dashboard.

- [ ] **Step 1:** Run the full suite (`:app:testDebugUnitTest`), expecting all tests to pass. Count them with the XML parser.
- [ ] **Step 2:** `:app:assembleRelease :app:assembleSandbox`, then aapt2 badging, cert SHA-256 and the 16 KB check. The bundled mod is 0.17.0.
- [ ] **Step 3:** Commit, push, copy to `out/`, and send both APKs plus the setup guide.

---

## Self-review notes

- Spec coverage:
  - accounts: Tasks 1, 3 and 4
  - Google and email: Task 3 (and Task 5 UI)
  - not forced, reminder every 3 days: Tasks 4 and 5
  - linking the device wallet: Tasks 1 and 4
  - profile and banner: Tasks 2 and 5
  - friends and dashboard: Tasks 2 and 6
  - toast in game: Task 6
  - Shop: Task 7
  - delete: Tasks 1, 2 and 4
  - sandbox excluded: Task 3
- Every name used in later tasks is defined in an earlier task's Interfaces block.
