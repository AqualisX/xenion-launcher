# Quick Join — design

Approved by the user ("เอาตามนี้") on 2026-12-17.

## Intent

From Aqualis's Home, go straight into a singleplayer world or a server with one tap on Play, without the
game's main menu. On a phone the in-game menus are slow and fiddly to tap through; this skips them.

## Goals

- The Play box on Home gets a small line above the button: **"Where: Main menu ▾"**. Tapping it opens a
  picker sheet with three parts:
  - **Recent**: up to 3 places you joined from Aqualis, newest first.
  - **Worlds**: every world in the game's `saves/` folder — its name, when it was last played, and the
    version it was last played in. Newest first.
  - **Servers**: the game's own server list (name and address), in the game's order, plus an
    **Add server** button (name + address).
  - "Main menu" is always the first choice, to go back to the normal start.
- After picking, the button reads **"Play · <world or server name>"**; one tap starts the game and joins.
- Aqualis remembers the pick. Next time the app opens, one tap on Play goes back to the same place.
- A world last played in a different version than the one about to start: Aqualis warns before starting
  ("Last played in X. Opening it in Y can damage it.") with Play anyway / Cancel.
- A remembered world or server that is gone (deleted, renamed, removed from the list) falls back to
  Main menu without an error.
- Servers added in Aqualis are written into the game's own server list, so the game's Multiplayer
  screen shows the same list.

## Non-goals

- Editing, reordering or removing servers in Aqualis (the game's Multiplayer screen does that).
- Creating, renaming, copying or deleting worlds.
- Realms (`--quickPlayRealms`) — needs a Realms subscription and ID; later if asked.
- Server status pings (player count, MOTD, icon refresh). The saved icon may be shown if present.

## Anti-goals

- Never lose or damage the player's server list: back it up before each write, write to a temp file
  and rename, keep every entry and every field Aqualis doesn't understand.
- Never pass anything to the game that could become an extra argument or point outside `saves/`.
- Never show or use another server's branding beyond what the player saved in their own list.

## Facts this rests on (checked on minecraft.wiki, 2026-12-17)

- Quick Play arguments (Java 1.20, 23w14a+): `--quickPlaySingleplayer <world folder name>`,
  `--quickPlayMultiplayer <server address>`. The singleplayer value is the **folder name**, not the
  display name. The wiki does not say what happens for a missing world/server, nor whether a
  newer-version world shows a confirm screen — hence Aqualis's own checks above.
- `servers.dat`: **uncompressed** NBT in the game folder root. Root compound → `servers` (List of
  Compound). Entry fields: `name` (String), `ip` (String), `icon` (String, Base64 PNG, optional),
  `acceptTextures` (Byte, optional), `hidden` (Byte; 1 = not shown in the list), `acceptedCodeOfConduct`
  (Int, 1.21.9+, optional).
- `saves/<folder>/level.dat`: NBT (gzip in practice; detect by the `1f 8b` header rather than assume).
  `Data.LevelName` (String), `Data.LastPlayed` (Long, Unix ms), `Data.Version.Name` (String),
  `Data.Version.Id` / `Data.DataVersion` (Int).
- Each game version has its own game folder (`GameVersions.dataDir`, the app's `vm.dataDir`; 1.21.11
  keeps `.minecraft`). `saves/` and `servers.dat` live there, so the picker lists the worlds and servers
  of the version that is selected, and the engine receives that folder as `gameDir`.
  (Correction made while planning: an earlier draft said all versions share one folder.)

## Approaches considered

1. **Read the game's lists only** — simplest; adding a server means going into the game first.
2. **Read the game's lists and add servers in Aqualis, written back to `servers.dat`** — one shared list
   everywhere; needs an NBT writer and careful file handling. **Picked** (user approved the design that
   includes Add server).
3. A separate Aqualis-only server list — no risk to the game's file, but two lists that drift apart.
   Dropped: the user wants one place to join from, and the in-game list would not show Aqualis's servers.

## Design

- **Engine (aqualis-engine fork)**: alongside the existing `aqualis_quick_join` extra, a new intent extra
  `aqualis_quick_world` carries a world folder name. `QuickJoin` gains a world rule and builds
  `--quickPlaySingleplayer <folder>` as exactly two argument items. World rule: 1–255 chars, no `/`,
  `\`, control characters, not `.` or `..`, no leading `-`; the engine also checks
  `saves/<folder>/level.dat` exists. If both extras are present, the server wins; if neither is valid,
  the game opens normally. Like the server extra, it is read from the intent on every launch.
- **App**:
  - A small NBT reader (and writer for `servers.dat`) covering the tag types these files use; unknown
    tags round-trip unchanged.
  - A worlds reader for `saves/` (skip folders without a readable `level.dat`; fall back to the folder
    name when `LevelName` is missing).
  - A servers reader/writer for `servers.dat` (skip `hidden = 1`; a missing file = empty list; a broken
    file = empty list in the picker and **no writes** until it reads cleanly).
  - The pick is saved per game version, pref `quick_target.<game version>` = `world:<folder>` or
    `server:<address>`; empty = Main menu (builder's call: lists are per version, so one shared pick
    would fall back every time you switch versions). Recent places are kept the same way, per version,
    newest first, at most 3, recorded when a launch with a target starts.
  - Adding a server: name (1–64 chars, shown as typed) and address (the existing server address rule);
    appended to the end of the list; `servers.dat.bak` written first; not allowed while the game is
    running (the game writes the same file).
  - `GameBridge.launch` passes the world or server extra for the pick.
- **Server modes**: a mode with its own address wins over the pick, and the "Where" line is hidden for
  that mode. With Aqualis (no address) the pick is used.
- **Accessibility**: every row and the "Where" line are at least 48dp tall with clear labels
  ("Where to play: Main menu. Tap to change.").

## Left to the builder

- Exact sheet layout and copy, within the look of the existing Home sheets (News, Client mods).
- Relative-time wording for "last played".
- Whether to show saved server icons.
