# In-game Mod Menu Rework Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rework the in-game Client menu into a top-tab + card grid layout where each card has a heart (top right), a big Aqualis icon, a gear and a full-width Enabled/Disabled bar.

**Architecture:** Rework `ClientMenu` in place (Compose, Liquid Glass helpers `glassPanel`/`glassTile`). Filtering and favourites are pure Kotlin helpers with unit tests; the look is checked with the existing Robolectric `MenuShots` pictures.

**Tech Stack:** Kotlin, Jetpack Compose, Robolectric, JUnit4.

**Spec:** `docs/superpowers/specs/2026-12-14-mod-menu-rework-design.md`

## Global Constraints
- Layout idea only from the reference picture; logo, icons and colours are Aqualis's own (`XenionMark`, `ModTile`/`ToolIcon`, `Xc.Accent`). No orange, no green.
- On = glowing `Xc.Accent` bar with label "Enabled"; off = grey glass bar with label "Disabled".
- Heart sits at the **top right** of each card.
- Favourites stay on the phone: SharedPreferences `"xenion"`, key `"mod_favorites"`.
- Settings sheet, HUD editor, buttons editor and waypoints behave as today.
- Touch targets at least 40 dp tall for the bar, heart and gear.

## Review Focus
- Favourites filter on with no favourites → an empty-state line ("No favourites yet. Tap ♥ on a mod."), not a blank panel. Test in Task 1 (`shown` returns empty) + picture in Task 3.
- Search and favourites filter together → only favourites that match. Test in Task 1.
- Saved favourites string with unknown or blank keys (mod removed in an update) → ignored. Test in Task 1.
- Client off for this game → warning line still shown, cards still toggle. Covered by keeping the existing warning in Task 2.
- Small screen (380 dp tall) → grid scrolls, top bar does not wrap. Picture check in Task 3.

---

### Task 1: Favourites and filtering helpers

**Files:**
- Create: `app/src/main/kotlin/com/xenoorigin/xenion/engine/ModFavorites.kt`
- Test: `app/src/test/kotlin/com/xenoorigin/xenion/engine/ModFavoritesTest.kt`

**Interfaces:**
- Produces: `object ModFavorites { const val PREF = "mod_favorites"; fun decode(s: String?): Set<String>; fun encode(keys: Set<String>): String; fun toggle(keys: Set<String>, key: String): Set<String>; fun shown(tools: List<ClientTools.Tool>, group: String?, query: String, favOnly: Boolean, favs: Set<String>): List<ClientTools.Tool> }`
  (`group == null` means All; query matches title, help or group title, case-insensitive, trimmed.)

- [ ] Step 1: Write tests: `decode(null)` and `decode("")` are empty; `decode("fps,,zoom, nope")` keeps only keys in `ClientTools.TOOLS` → `{"fps","zoom"}`; `encode(decode(x))` round-trips sorted; `toggle({"fps"},"fps")` = `{}` and `toggle({},"fps")` = `{"fps"}`; `shown(TOOLS, null, "", true, emptySet())` is empty; `shown(TOOLS, null, "fps", true, setOf("fps","zoom"))` = only `fps`; `shown(TOOLS, null, "", false, emptySet()).size == TOOLS.size`.
- [ ] Step 2: Run `./gradlew -q :app:testDebugUnitTest --tests '*ModFavoritesTest*'` → FAIL (unresolved).
- [ ] Step 3: Implement `ModFavorites`.
- [ ] Step 4: Run the same command → PASS.
- [ ] Step 5: Commit.

### Task 2: Favourites in PanelState and the new menu

**Files:**
- Modify: `app/src/main/kotlin/com/xenoorigin/xenion/engine/GamePanel.kt` (PanelState: `var favorites by mutableStateOf<Set<String>>(emptySet())`, `var saveFavorites: (Set<String>) -> Unit = {}`; load from prefs where `dock` is loaded, save via prefs.edit)
- Modify: `app/src/main/kotlin/com/xenoorigin/xenion/engine/ClientMenu.kt`

**Interfaces:**
- Consumes: `ModFavorites.shown/toggle/encode/decode`.

- [ ] Step 1: Replace the left rail with a top bar: `XenionMark`, tabs Mods (selected) / Edit HUD / Buttons / Waypoints (`state.hudEdit`, `state.buttonsEdit`, `state.waypointsOpen`, closing the menu first; Edit HUD and Waypoints disabled when `!state.clientOn`), Close at right.
- [ ] Step 2: Under it, one glass panel: chip row (All + `ClientTools.Group` titles, using `Pill`), `SearchBox`, heart filter toggle at the right; then the off-warning, empty-state line, and `LazyVerticalGrid(GridCells.Adaptive(150.dp))`.
- [ ] Step 3: New `ModCard(state, t, fav, onFav, onSettings)`: name top left (2 lines max), heart top right (filled `Xc.Accent` when favourite, `contentDescription` "Favourite <name>" + stateDescription), big `ModTile(t.key, on, 46.dp)` centred, bottom row gear (`contentDescription` "Settings for <name>") + bar ("Enabled"/"Disabled", `contentDescription` "<name> on/off" toggle). Card tap = settings (`picked`), as today. Keep the existing pop and cineIn animations.
- [ ] Step 4: Delete the now-unused `ToolCard`, `SideAction`, `PlayGlyph`, `rememberModThumb` use in the grid (keep `ToolDetail` with its clip).
- [ ] Step 5: Run `./gradlew -q :app:testDebugUnitTest` → all pass.
- [ ] Step 6: Commit.

### Task 3: Pictures, version, ship

**Files:**
- Modify: `app/src/test/kotlin/com/xenoorigin/xenion/shots/MenuShots.kt` (after `client_mods`: set `state.favorites = setOf("fps","zoom")`, save `client_mods_favs` with the filter on, via a test tag `"fav_filter"` click)
- Modify: version (build 88, "2.15.5") + News entry 88 "New mod menu".

- [ ] Step 1: Full build with `AQUALIS_SHOTS` → exit 0, tests 0 failures.
- [ ] Step 2: Look at `client_mods.png`, `client_mods_favs.png`, `mod_detail.png`: heart top right, bars readable, nothing cut at 380 dp.
- [ ] Step 3: Commit, push main, send pictures and APK.
