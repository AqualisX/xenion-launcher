# Server Modes Part 1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A mode switch on Home (Aqualis, plus a test-only Demo) that re-colours the launcher, changes the hero, and lets Play open the game straight into a mode's server.

**Architecture:** A pure `QuickJoin` rule in the engine module decides whether an address is safe and builds `--quickPlayMultiplayer`; the engine appends it from an intent extra. The app holds a `ServerModes` catalogue, the view model remembers the picked mode and overrides the accent, and Home draws the switch.

**Tech Stack:** Kotlin + Jetpack Compose (app), Java (engine fork `third_party/amethyst`, repo XenoORIGIN/aqualis-engine), JUnit4 + Robolectric tests in `app/src/test`.

**Spec:** `docs/superpowers/specs/2026-12-17-server-modes-design.md`

## Global Constraints

- Address rule: `host[:port]`, host only `[A-Za-z0-9.-]`, 1–253 chars, no leading `-`, port 1–65535. Anything else = no address.
- Game argument: exactly two items, `--quickPlayMultiplayer` then the address.
- Built-in modes only: `aqualis` (always) and `demo` (only while Test versions is on, RED accent, no address). No other server's name or art.
- Pref key for the picked mode: `server_mode` in the `xenion` prefs. Unknown or hidden id falls back to `aqualis`.
- Engine changes go to XenoORIGIN/aqualis-engine only; keep LGPL notices.

## Review Focus

- Address with spaces or a second argument (`"a.b --demo"`) → treated as no address, game opens normally (Task 1 test).
- Saved `server_mode = demo` after Test versions is turned off → falls back to Aqualis (Task 2 test).
- Leaving a mode restores the player's own accent, including "Aqualis" = null accent (Task 2 test).
- A mode with no address keeps the plain "Play" label and launches with no extra arguments (Task 2/3 tests).
- Launch extra survives only for that launch: the engine reads it from the intent each time, never from a stored pref (Task 1 test on `args(null)`).

---

### Task 1: Engine quick join

**Files:**
- Create: `third_party/amethyst/app_pojavlauncher/src/main/java/net/kdt/pojavlaunch/QuickJoin.java`
- Modify: `.../pojavlaunch/Tools.java` (`getMinecraftClientArgs`: append `QuickJoin.args(QUICK_JOIN)` to the returned array; add `public static String QUICK_JOIN;`)
- Modify: `.../pojavlaunch/MainActivity.java` (add `public static final String INTENT_QUICK_JOIN = "aqualis_quick_join";`; before `Tools.launchMinecraft(...)` set `Tools.QUICK_JOIN = getIntent().getStringExtra(INTENT_QUICK_JOIN);`)
- Test: `app/src/test/kotlin/com/xenoorigin/xenion/engine/QuickJoinTest.kt`

**Interfaces:**
- Produces: `QuickJoin.valid(String s): boolean`, `QuickJoin.args(String s): String[]` (empty array when null/invalid), `MainActivity.INTENT_QUICK_JOIN`.

- [ ] **Step 1: Write the failing test**

```kotlin
@Test fun plain_host_and_port_are_valid() { assertTrue(QuickJoin.valid("play.example.net")); assertTrue(QuickJoin.valid("10.0.0.5:25565")) }
@Test fun bad_addresses_are_refused() { listOf(null, "", "a b", "a.b --demo", "-x.net", "host:0", "host:65536", "host:", "h_st.net", "a".repeat(254)).forEach { assertFalse(it.toString(), QuickJoin.valid(it)) } }
@Test fun args_are_the_two_items() { assertArrayEquals(arrayOf("--quickPlayMultiplayer", "mc.example.org:25566"), QuickJoin.args("mc.example.org:25566")) }
@Test fun no_or_bad_address_adds_nothing() { assertEquals(0, QuickJoin.args(null).size); assertEquals(0, QuickJoin.args("x y").size) }
```

- [ ] **Step 2: Run it, expect FAIL (QuickJoin unresolved)** — `./gradlew :app:testDebugUnitTest --tests '*QuickJoinTest*'`
- [ ] **Step 3: Implement `QuickJoin`** with one regex for the host and an int parse for the port; wire `Tools` and `MainActivity` as listed.
- [ ] **Step 4: Run the test, expect PASS.**
- [ ] **Step 5: Commit in the submodule, then the pointer**

```bash
git -C third_party/amethyst add -A && git -C third_party/amethyst commit -m "Quick join: open the game straight into a server (--quickPlayMultiplayer)"
git add third_party/amethyst app/src/test/kotlin/com/xenoorigin/xenion/engine/QuickJoinTest.kt && git commit -m "Engine: quick join into a server"
```

### Task 2: Server modes catalogue and view model

**Files:**
- Create: `app/src/main/kotlin/com/xenoorigin/xenion/ui/ServerModes.kt`
- Modify: `app/src/main/kotlin/com/xenoorigin/xenion/ui/LauncherViewModel.kt`, `ui/Screens.kt` (accent line 87 goes through `ServerModes.accent`)
- Modify: `app/src/main/kotlin/com/xenoorigin/xenion/engine/GameBridge.kt` (`launch(..., joinAddress: String? = null)` → `.putExtra(MainActivity.INTENT_QUICK_JOIN, joinAddress)` only when `QuickJoin.valid`)
- Test: `app/src/test/kotlin/com/xenoorigin/xenion/ui/ServerModesTest.kt`

**Interfaces:**
- Consumes: `QuickJoin.valid`, `MainActivity.INTENT_QUICK_JOIN` (Task 1).
- Produces:
  - `data class ServerMode(val id: String, val name: String, val tagline: String, val accent: Accent?, val gradient: List<Color>?, val address: String?, val test: Boolean)` (`accent == null` = player's own; `gradient == null` = player's banner art)
  - `object ServerModes { val AQUALIS: ServerMode; val DEMO: ServerMode; val ALL: List<ServerMode>; fun offered(testVersions: Boolean): List<ServerMode>; fun pick(savedId: String?, testVersions: Boolean): ServerMode; fun accent(mode: ServerMode, playerAccent: Accent?): Accent?; fun joinAddress(mode: ServerMode): String?; fun playLabel(mode: ServerMode): String }`
  - VM: `var serverMode: ServerMode` (state), `fun selectMode(m: ServerMode)` (saves `server_mode`, re-applies accent); `play()` passes `ServerModes.joinAddress(serverMode)` to `GameBridge.launch`.

- [ ] **Step 1: Write the failing test**

```kotlin
@Test fun demo_only_with_test_versions() { assertEquals(listOf("aqualis"), ServerModes.offered(false).map { it.id }); assertEquals(listOf("aqualis", "demo"), ServerModes.offered(true).map { it.id }) }
@Test fun saved_hidden_or_unknown_falls_back() { assertEquals("aqualis", ServerModes.pick("demo", false).id); assertEquals("aqualis", ServerModes.pick("nope", true).id); assertEquals("demo", ServerModes.pick("demo", true).id) }
@Test fun accent_follows_mode_then_player() { assertEquals(Accent.RED, ServerModes.accent(ServerModes.DEMO, Accent.GREEN)); assertEquals(Accent.GREEN, ServerModes.accent(ServerModes.AQUALIS, Accent.GREEN)); assertNull(ServerModes.accent(ServerModes.AQUALIS, null)) }
@Test fun no_address_means_plain_play() { assertNull(ServerModes.joinAddress(ServerModes.DEMO)); assertEquals("Play", ServerModes.playLabel(ServerModes.DEMO)) }
@Test fun address_mode_label_and_join() { val m = ServerModes.DEMO.copy(name = "Test SMP", address = "mc.example.org"); assertEquals("Play on Test SMP", ServerModes.playLabel(m)); assertEquals("mc.example.org", ServerModes.joinAddress(m)) }
@Test fun bad_address_is_dropped() { val m = ServerModes.DEMO.copy(address = "a.b --demo"); assertNull(ServerModes.joinAddress(m)); assertEquals("Play", ServerModes.playLabel(m)) }
```

- [ ] **Step 2: Run, expect FAIL** — `./gradlew :app:testDebugUnitTest --tests '*ServerModesTest*'`
- [ ] **Step 3: Implement** `ServerModes` (Demo: name "Demo", tagline "A test mode to try the switch", RED, gradient `0xFF3A0B12, 0xFFB3263A`, test = true; Aqualis: tagline "Your own Aqualis", accent/gradient null), then the VM state (read `server_mode` with `pick(saved, testVersions)`; re-pick when `switchTestVersions` runs) and the `GameBridge` extra.
- [ ] **Step 4: Run the test and the whole unit suite, expect PASS** — `./gradlew :app:testDebugUnitTest`
- [ ] **Step 5: Commit** — `git commit -m "Server modes: catalogue, remembered choice, accent and quick join"` (files above)

### Task 3: Home rework with mode switch, ship

**Files:**
- Modify: `app/src/main/kotlin/com/xenoorigin/xenion/ui/Home.kt` — new layout (spec addendum): `Row { HeroStage(weight 1f); SideColumn(width ≈ 30% clamped 200–300dp) }`.
  - `HeroStage(vm, still)`: background (mode gradient or banner art, 300 ms crossfade, 0 when still); `ModeSwitch(vm)` top-left (only when `offered(...)` has >1 mode); shortcut chips top-right ("Client mods" → `Tab.CLIENT` or the tab the old card opened, "Stats" → `Tab.STATS`); `NameTag` + `SkinView(skinHash, still, request, tapRandom = true, cape = rememberCape(vm), gameDir = vm.gameDir, uuid, refresh = vm.skinRev)` centred, filling ~80% of the stage height; pose chips Wave and Dance at the bottom that set a `PoseRequest`.
  - `SideColumn(vm, news)`: `NewsCard` showing the 2 newest items + "See all" (opens the existing news list/sheet), and `PlayBlock` showing the version line (`vm.selected` label) and `ServerModes.playLabel(vm.serverMode)` when enabled.
  - Remove `Greeting`, `ClientModsCard`, `HeroInfo` from Home (keep `ArtSheet`, reachable from a pencil chip on the stage).
- Modify: `app/src/test/kotlin/com/xenoorigin/xenion/shots/ScreenShots.kt` (pictures `home_rework`, `home_mode_demo`)
- Modify: `app/build.gradle.kts` (versionCode 95, versionName "2.17.0"), `ui/News.kt` (item 95 "2.17.0", "A new Home and server modes")
- Test: `app/src/test/kotlin/com/xenoorigin/xenion/ui/HomeModeSwitchTest.kt`

**Interfaces:**
- Consumes: `vm.serverMode`, `vm.selectMode`, `ServerModes.offered/playLabel` (Task 2), `SkinView`, `PoseRequest`, `Action.WAVE/DANCE`, `rememberCape(vm)` (existing, `ui/Pages.kt`).

- [ ] **Step 1: Write the failing test** (Robolectric compose): with Test versions on, chips "Aqualis" and "Demo" exist; clicking "Demo" makes `vm.serverMode.id == "demo"` and `Xc.accent == Accent.RED`; with Test versions off, no "Demo" chip. Chips have `contentDescription` "Mode Aqualis, selected" / "Mode Demo". Home shows the "Player model" node and a "Play" button.
- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement** the layout above; chips are glass pills with 48dp touch height, selected chip filled with the mode accent.
- [ ] **Step 4: Run all unit tests and the shots; look at both pictures** (nothing cut off at 1600×720 and 2400×1080).
- [ ] **Step 5: Build the release APK** (`./gradlew :app:assembleRelease` with the keystore env vars from the scratchpad), commit, push the engine submodule to aqualis-engine, then `main`.
