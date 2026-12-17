# Quick Join Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** From Home, pick a world or a server once ("Where: … ▾" in the Play box) and Play opens the game straight into it.

**Architecture:** The engine gets a second quick-play extra for a world folder, checked against `saves/` in the version's game folder. The app reads `saves/*/level.dat` and `servers.dat` with a small NBT codec, keeps the pick and recent places per game version, passes the pick to `GameBridge.launch`, and draws the picker sheet on Home. Adding a server writes back to `servers.dat` safely.

**Tech Stack:** Kotlin + Jetpack Compose (app), Java (engine fork `third_party/amethyst`, repo XenoORIGIN/aqualis-engine), JUnit4 + Robolectric in `app/src/test`.

**Spec:** `docs/superpowers/specs/2026-12-17-quick-join-design.md`

## Global Constraints

- Quick Play args (Java 1.20+): `--quickPlaySingleplayer <world folder name>`, `--quickPlayMultiplayer <server address>`; each is exactly two argument items appended after the game's own arguments.
- World folder rule: 1–255 chars, no `/`, `\`, control chars (< 0x20 or 0x7F), not `.` or `..`, no leading `-`; and `<gameDir>/saves/<folder>/level.dat` must exist. Spaces and non-ASCII are allowed.
- Server address rule: the existing `QuickJoin.valid` (host `[A-Za-z0-9.-]`, ≤253, no leading `-`, port 1–65535).
- If both a server and a world are given, the server wins. Neither valid → the game opens normally.
- `servers.dat` is **uncompressed** NBT: root compound → `servers` (List of Compound) with `name`, `ip` (String), optional `icon` (String), `acceptTextures` (Byte), `hidden` (Byte, 1 = not listed), `acceptedCodeOfConduct` (Int). Unknown tags round-trip unchanged.
- `level.dat`: NBT, gzip when it starts with `1f 8b`, else raw. `Data.LevelName` (String), `Data.LastPlayed` (Long, ms), `Data.Version.Name` (String).
- Lists come from the selected version's folder `vm.dataDir`. Prefs (in `xenion`): `quick_target.<game version id>` = `world:<folder>` | `server:<address>` | absent (Main menu); `quick_recent.<game version id>` = up to 3 targets, newest first, newline-separated.
- Writing `servers.dat`: refused while `vm.launching`; refused if the current file does not parse; write `servers.dat.bak` (copy of the current file, if any) → write `servers.dat.tmp` → rename over `servers.dat`.
- A server mode with its own address wins over the pick, and the "Where" line is hidden for it.
- Touch rows and the "Where" line ≥ 48dp, with content descriptions.

## Review Focus

- World folder with spaces / Thai letters (`"My World"`, `"โลกของฉัน"`) → valid, passed as one argument item (Task 1 test).
- `servers.dat` missing → empty list, and Add server creates it; `servers.dat` broken → empty list and Add server refuses (Task 2 tests).
- An existing entry's `icon`, `acceptedCodeOfConduct` and an unknown extra root tag survive an Add server (Task 2 test).
- The remembered world was deleted → the pick resolves to Main menu and the button says plain "Play" (Task 3 test).
- A server mode with an address + a picked world → the launch gets the mode's server, not the world (Task 3 test).

---

### Task 1: Engine — quick join into a world

**Files:**
- Modify: `third_party/amethyst/app_pojavlauncher/src/main/java/net/kdt/pojavlaunch/QuickJoin.java`
- Modify: `third_party/amethyst/app_pojavlauncher/src/main/java/net/kdt/pojavlaunch/Tools.java` (static `QUICK_WORLD` beside `QUICK_JOIN`; `getMinecraftClientArgs` appends `QuickJoin.launchArgs(QUICK_JOIN, QUICK_WORLD, gameDir)`)
- Modify: `third_party/amethyst/app_pojavlauncher/src/main/java/net/kdt/pojavlaunch/MainActivity.java` (`INTENT_QUICK_WORLD = "aqualis_quick_world"`, read from the intent next to `INTENT_QUICK_JOIN` on every launch)
- Test: `app/src/test/kotlin/com/xenoorigin/xenion/engine/QuickJoinTest.kt`

**Interfaces:**
- Produces: `QuickJoin.validWorld(String name): boolean`, `QuickJoin.worldArgs(String name, File gameDir): String[]` (`{"--quickPlaySingleplayer", name}` or empty), `QuickJoin.launchArgs(String server, String world, File gameDir): String[]` (server args if valid, else world args, else empty), `MainActivity.INTENT_QUICK_WORLD`.

- [ ] **Step 1: Write the failing tests** in `QuickJoinTest`:
  - `world_names_follow_the_rule`: valid `"New World"`, `"โลกของฉัน"`, `"a"`, `"x".repeat(255)`; invalid `null`, `""`, `"."`, `".."`, `"-x"`, `"a/b"`, `"a\\b"`, `"a\u0000"`, `"a\nb"`, `"x".repeat(256)`.
  - `world_args_need_the_level_dat` (temp dir): `worldArgs("My World", dir)` is empty until `saves/My World/level.dat` exists, then equals `arrayOf("--quickPlaySingleplayer", "My World")`.
  - `server_wins_over_world`: with the world present, `launchArgs("mc.example.org", "My World", dir)` = the multiplayer pair; `launchArgs("bad host", "My World", dir)` = the world pair; `launchArgs(null, null, dir)` is empty.
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests '*QuickJoinTest*' -q`. Expected: FAIL (unresolved `validWorld`).
- [ ] **Step 3: Implement** the three methods; wire `Tools` and `MainActivity` (replace the current `QuickJoin.args(QUICK_JOIN)` call with `launchArgs`). Keep the LGPL header/notices.
- [ ] **Step 4: Run** the same command. Expected: PASS (all QuickJoinTest tests, old ones included).
- [ ] **Step 5: Commit** in the submodule (`Quick join: worlds too (--quickPlaySingleplayer)`), then in the app: the test + the submodule pointer (`Engine: quick join into a world`).

### Task 2: NBT codec, worlds and the server list

**Files:**
- Create: `app/src/main/kotlin/com/xenoorigin/xenion/quick/Nbt.kt`
- Create: `app/src/main/kotlin/com/xenoorigin/xenion/quick/Places.kt` (`Worlds`, `ServerList`)
- Test: `app/src/test/kotlin/com/xenoorigin/xenion/quick/NbtTest.kt`, `app/src/test/kotlin/com/xenoorigin/xenion/quick/PlacesTest.kt`

**Interfaces:**
- Produces:
  - `sealed class Tag` with the 13 standard types (End…LongArray); `Tag.Compound` keeps insertion order (`LinkedHashMap<String, Tag>`).
  - `object Nbt { fun read(bytes: ByteArray): Tag.Compound` (gzip if `1f 8b`, else raw; throws `IOException` on bad data); `fun write(root: Tag.Compound): ByteArray` (raw, unnamed-root form: type 10, name length 0) `}`.
  - `data class WorldEntry(val folder: String, val name: String, val lastPlayed: Long, val version: String?)`; `object Worlds { fun list(gameDir: File): List<WorldEntry> }` — newest `lastPlayed` first; skips folders without a readable `level.dat`; name falls back to the folder.
  - `data class ServerEntry(val name: String, val address: String)`; `sealed class ServerRead { data class Ok(val servers: List<ServerEntry>) ; object Broken }`; `object ServerList { fun read(gameDir: File): ServerRead` (missing file = `Ok(empty)`, hidden = 1 skipped, game order kept); `fun add(gameDir: File, name: String, address: String): AddResult }`; `enum class AddResult { ADDED, BAD_NAME, BAD_ADDRESS, BROKEN_FILE }`.
  - Name rule: trimmed, 1–64 chars. Address rule: `QuickJoin.valid`.

- [ ] **Step 1: Write the failing tests.**
  - `NbtTest.reads_a_hand_made_servers_dat`: bytes written by hand in the test (not with `Nbt.write`) for root `{servers:[{name:"Home",ip:"10.0.0.5:25565",hidden:0b}]}` → `Nbt.read` gives that structure.
  - `NbtTest.round_trips_every_tag_type`: a compound holding one of each type (incl. nested list of compounds, int/long/byte arrays) survives `write`→`read` equal.
  - `NbtTest.reads_gzip`: gzip of the same bytes reads the same.
  - `PlacesTest.lists_worlds_newest_first`: two worlds with gzip `level.dat` (`LevelName`, `LastPlayed`, `Version.Name`), one folder without `level.dat` → two entries, newest first, fields filled; a world without `LevelName` shows its folder name.
  - `PlacesTest.missing_server_list_is_empty_and_add_creates_it`: no file → `Ok(empty)`; `add("Home","10.0.0.5")` → `ADDED`, then `read` = `[ServerEntry("Home","10.0.0.5")]`.
  - `PlacesTest.hidden_servers_are_skipped` and order is kept.
  - `PlacesTest.add_keeps_everything_else`: existing entry with `icon`, `acceptTextures`, `acceptedCodeOfConduct`, plus an unknown root tag `extra` → after `add`, the parsed file still has them unchanged, the new entry is last, and `servers.dat.bak` equals the old bytes.
  - `PlacesTest.broken_file_is_never_written`: garbage `servers.dat` → `read` = `Broken`, `add` = `BROKEN_FILE`, file bytes unchanged.
  - `PlacesTest.add_checks_name_and_address`: `""`/65 chars → `BAD_NAME`; `"a b"` → `BAD_ADDRESS`.
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests '*NbtTest*' --tests '*PlacesTest*' -q`. Expected: FAIL (unresolved references).
- [ ] **Step 3: Implement** `Nbt.kt` and `Places.kt` (big-endian `DataInputStream`/`DataOutputStream`, modified UTF-8 via `readUTF`/`writeUTF`; write through `.tmp` + rename as in Global Constraints).
- [ ] **Step 4: Run** the same command. Expected: PASS.
- [ ] **Step 5: Commit** `Quick join: read worlds and the server list, add servers safely`.

### Task 3: The pick, recent places and the launch

**Files:**
- Create: `app/src/main/kotlin/com/xenoorigin/xenion/quick/QuickTarget.kt`
- Modify: `app/src/main/kotlin/com/xenoorigin/xenion/ui/LauncherViewModel.kt`
- Modify: `app/src/main/kotlin/com/xenoorigin/xenion/engine/GameBridge.kt` (`launch(..., joinAddress: String? = null, joinWorld: String? = null, ...)`; puts `INTENT_QUICK_WORLD` when `QuickJoin.validWorld`)
- Modify: `app/src/main/kotlin/com/xenoorigin/xenion/ui/ServerModes.kt` (`playLabel(mode, target: QuickTarget = QuickTarget.MainMenu, targetName: String? = null)`)
- Test: `app/src/test/kotlin/com/xenoorigin/xenion/quick/QuickTargetTest.kt`, extend `app/src/test/kotlin/com/xenoorigin/xenion/ui/ServerModesTest.kt`

**Interfaces:**
- Consumes: Task 1 `QuickJoin.validWorld`, `MainActivity.INTENT_QUICK_WORLD`; Task 2 `Worlds.list`, `ServerList.read`, `WorldEntry`, `ServerEntry`.
- Produces:
  - `sealed class QuickTarget { object MainMenu; data class World(val folder: String); data class Server(val address: String) }` with `fun encode(): String?` (`world:<f>` / `server:<a>` / null) and `companion fun decode(s: String?): QuickTarget` (unknown → MainMenu).
  - `object QuickTargets { fun resolve(t: QuickTarget, worlds: List<WorldEntry>, servers: List<ServerEntry>): Resolved }` where `data class Resolved(val target: QuickTarget, val name: String?, val worldVersion: String?)` — a gone world/server becomes `Resolved(MainMenu, null, null)`; `fun pushRecent(recent: List<QuickTarget>, t: QuickTarget): List<QuickTarget>` (MainMenu ignored, de-duplicated, newest first, max 3); `fun extras(mode: ServerMode, picked: QuickTarget): Pair<String?, String?>` = (server address, world folder): the mode's valid address first, else the pick.
  - In the view model: `var quickTarget: QuickTarget` (read-only outside), `val quickRecent: List<QuickTarget>`, `fun selectQuickTarget(t: QuickTarget)` (saves `quick_target.<version id>`), re-read on version change; the launch uses `QuickTargets.extras(serverMode, resolved pick)`; recent is pushed when a launch with a target starts.
  - `ServerModes.playLabel` → `"Play on <mode>"` when the mode has an address; else `"Play · <targetName>"` when a target name is given; else `"Play"`.

- [ ] **Step 1: Write the failing tests.**
  - `QuickTargetTest.encodes_and_decodes`: round trip for World("My World"), Server("a.b:25565"), MainMenu (null); `decode("junk")` = MainMenu.
  - `QuickTargetTest.gone_places_fall_back_to_main_menu`: World("Old") with no such world → `Resolved(MainMenu, null, null)`; present world → its display name and version.
  - `QuickTargetTest.recent_is_newest_first_without_repeats`: push A, B, A, C, D → `[D, C, A]`; pushing MainMenu changes nothing.
  - `ServerModesTest.play_label_names_the_place`: Aqualis + "My World" → `"Play · My World"`; Aqualis + null → `"Play"`; a test mode with an address + "My World" → `"Play on <mode>"`.
  - `QuickTargetTest.mode_server_wins`: `extras(ServerModes.AQUALIS, World("W"))` = (null, "W"); `extras(ServerModes.AQUALIS, Server("a.b"))` = ("a.b", null); a `ServerMode` built in the test with address `"mc.example.org"` + `World("W")` → ("mc.example.org", null); `extras(AQUALIS, MainMenu)` = (null, null).
  - `QuickTargetTest.pick_is_kept_per_version` (Robolectric, view model): `selectQuickTarget(World("W"))` on 1.21.11 is saved under `quick_target.1.21.11` and a new view model reads it back.
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests '*QuickTargetTest*' --tests '*ServerModesTest*' -q`. Expected: FAIL.
- [ ] **Step 3: Implement**; the `GameBridge.launch` call site in the view model passes both extras from `launchExtras()`.
- [ ] **Step 4: Run** the same command, then the whole suite `./gradlew :app:testDebugUnitTest -q`. Expected: PASS.
- [ ] **Step 5: Commit** `Quick join: remember the place per version and pass it to the game`.

### Task 4: Home — the Where line and the picker sheet, ship

**Files:**
- Modify: `app/src/main/kotlin/com/xenoorigin/xenion/ui/Home.kt` (`PlayBlock` gets the Where line; new `QuickJoinSheet`; a version warning dialog before a world launch whose `Version.Name` ≠ the selected game version; the 3D player steps out while the sheet or dialog is open, like the other sheets)
- Modify: `app/src/test/kotlin/com/xenoorigin/xenion/shots/ScreenShots.kt` (`quick_join_sheet`, `home_quick_world` at 1600×720 and `_wide` at 2400×1080)
- Modify: `app/build.gradle.kts` (versionCode 96, versionName "2.18.0"), `ui/News.kt` (item 96 "2.18.0" "Jump straight into a world or server")
- Test: `app/src/test/kotlin/com/xenoorigin/xenion/ui/QuickJoinHomeTest.kt`

**Interfaces:**
- Consumes: Task 2 `Worlds.list`, `ServerList.read/add`, `AddResult`; Task 3 `vm.quickTarget`, `vm.quickRecent`, `vm.selectQuickTarget`, `QuickTargets.resolve`, `ServerModes.playLabel`.

- [ ] **Step 1: Write the failing test** (Robolectric, `XenionApp(vm)` as in `HomeModeSwitchTest`; worlds made in `vm.dataDir/saves` with a gzip `level.dat`):
  - The Where line has contentDescription `"Where to play: Main menu. Tap to change."`; tapping it shows the sheet with rows `"Main menu"`, the world's display name and `"Add server"`.
  - Tapping the world row closes the sheet, `vm.quickTarget == World(<folder>)`, and the button text contains `"My World"`.
  - Add server with name `"Home"` and address `"10.0.0.5"` → a `"Home"` row appears and `ServerList.read(vm.dataDir)` contains it; address `"a b"` shows the message `"That address doesn't look right."` and writes nothing.
  - While the sheet is open there is no `"Player model"` node.
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests '*QuickJoinHomeTest*' -q`. Expected: FAIL.
- [ ] **Step 3: Implement.** Sheet in the style of `NewsSheet`/`ClientModsSheet`: sections Recent (only if any), Worlds ("Last played <relative time> · <version>"), Servers (name, address), then an Add server form (name, address, Add); empty sections say so in one line ("No worlds yet. Make one in the game first."). Rows ≥ 48dp. Selected row marked with the accent and `", selected"` in its description. The Where line is hidden when the mode has an address.
- [ ] **Step 4: Run** the whole suite and the shots (`AQUALIS_SHOTS=<dir> ./gradlew :app:testDebugUnitTest --tests '*ScreenShots.quickJoin*' -q`); look at every picture at both sizes: nothing cut off or overlapping.
- [ ] **Step 5: Build** the release APK (`./gradlew :app:assembleRelease` with the keystore env vars from the scratchpad), verify its signature and version 96 / 2.18.0, commit, push the engine submodule to aqualis-engine, then `main`.
