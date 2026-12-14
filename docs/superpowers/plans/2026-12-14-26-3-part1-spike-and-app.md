# Minecraft 26.3, Part 1: Spike + App Multi-Version Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Prove vanilla 26.3 + Fabric runs on the dev machine, then make the launcher able to install and launch either 1.21.11 or 26.3 (26.3 hidden behind a test switch), each with its own game folder and Java.
**Architecture:** A pure `GameVersions` catalogue drives install, Play and folders. `vm.gameDir` stays the shared store (versions, libraries, assets in `.minecraft`); a new `vm.dataDir` is the selected version's game folder (saves, options, mods, config). The engine profile's `gameDir` points the game at that folder.
**Tech Stack:** Kotlin/Compose, Robolectric/JUnit4, Rust core (unchanged), Amethyst engine profiles; desktop spike with JDK 25 + Fabric on Xvfb.
**Spec:** `docs/superpowers/specs/2026-12-14-minecraft-26-3-design.md`
**Later plans:** Part 2 = engine (26.3 on Android with OpenGL/MobileGlues, SDL, LWJGL 3.4.3), Part 3 = client mod port (common + per-version), Part 4 = Vulkan experimental + Auto + compat check, Part 5 = release gate.

## Global Constraints
- Versions: `1.21.11` (Java 21, folder `.minecraft`, default) and `26.3` (Java 25, folder `aqualis-26.3` under the engine's game home).
- 26.3 is not offered to players until the release gate: only shown when the hidden "Test versions" switch is on.
- Separate game folder per version; a world is never moved between versions (copy with a warning is a later plan).
- Java runtimes: download URL `https://github.com/AngelAuraMC/angelauramc-openjdk-build/releases/download/download_jre{N}/jre{N}-android-arm64.tar.xz`, checked against a SHA-256 pinned in code for 21 and 25; a mismatch stops the install with a clear message.
- 1.21.11 behaviour unchanged: all existing tests keep passing; its folder stays `.minecraft`.

## Review Focus
- Player had 1.21.11 selected and data in `.minecraft` -> after update, same folder, same worlds, same mods (test in Task 2/3).
- "Test versions" off but `selected_version` saved as a 26.3 id -> falls back to 1.21.11, no crash (test in Task 3).
- Java 25 download fails or hash differs -> clear error, no half-installed runtime registered (test in Task 4).
- 26.3 chosen but Aqualis Client has no 26.3 jar yet -> game starts without the mod, Client menu says it isn't available for 26.3 yet (test in Task 5).
- Low storage during 26.3 install -> the existing free-space message, nothing left half-done (covered by existing core checks; verify manually in Task 6).

---

### Task 1: Spike, vanilla 26.3 + Fabric on the dev machine (throwaway, notes kept)
**Files:** Create `docs/26.3-notes.md` (findings only; no product code).
- [ ] Get JDK 25 (Adoptium, `api.adoptium.net/v3/binary/latest/25/ga/linux/x64/jdk/hotspot/normal/eclipse`) into the scratchpad, verify its published SHA-256.
- [ ] Install 26.3 + Fabric Loader 0.20.1 into a scratch game folder (Fabric installer or the Rust core's `installFabric` logic), launch on Xvfb with llvmpipe, OpenGL backend.
  Expected: log reaches `Reloading ResourceManager` and a screenshot shows the title screen.
- [ ] Try the Vulkan backend with software Vulkan if present (`ls /usr/share/vulkan/icd.d`); record result either way.
- [ ] Write `docs/26.3-notes.md`: launch args/natives 26.3 needs (SDL, shaderc, spvc, vma), the 20 moved/missing mod imports and their 26.3 replacements, anything that failed. Commit.

### Task 2: GameVersions catalogue
**Files:** Create `ui/GameVersions.kt`; Test `ui/GameVersionsTest.kt`.
**Produces:**
```kotlin
data class GameVersion(val id: String, val java: Int, val folder: String, val name: String, val test: Boolean)
object GameVersions {
    val ALL: List<GameVersion>                       // 1.21.11 then 26.3
    val DEFAULT: GameVersion                         // 1.21.11
    fun offered(testVersions: Boolean): List<GameVersion>
    fun byId(id: String?): GameVersion?              // exact game id; also accepts a Fabric id via VersionLabel.gameVersion
    fun dataDir(gameHome: File, v: GameVersion): File // folder ".minecraft" for 1.21.11, "aqualis-26.3" for 26.3
}
```
- [ ] Tests: `ALL.map{it.id} == listOf("1.21.11","26.3")`; 1.21.11 java 21 test=false folder ".minecraft"; 26.3 java 25 test=true folder "aqualis-26.3"; `offered(false)` has only 1.21.11; `offered(true)` both; `byId("fabric-loader-0.20.1-26.3")` -> 26.3; `byId("1.20.1")` null; `dataDir(home, 1.21.11) == File(home, ".minecraft")`.
- [ ] RED, implement, GREEN, commit.

### Task 3: View model uses the selected version
**Files:** Modify `ui/LauncherViewModel.kt` (replace `M1_VERSION` uses with `version: GameVersion`), `ui/VersionCard.kt` (`MainVersion` per version), `ui/SettingsModel.kt` (hidden setting `test_versions`, off); Test `ui/SettingsAndVersionsTest.kt` additions.
**Consumes:** Task 2. **Produces:** `vm.version: GameVersion` (state), `vm.dataDir: File`, `fun installMain(v: GameVersion = version)`, `fun mainFabric(v: GameVersion = version): String?`, `fun selectGame(v: GameVersion)`.
- [ ] Tests: saved `selected_version` = a 26.3 Fabric id with test versions off -> `version == DEFAULT`; with test versions on -> 26.3; `dataDir` for 1.21.11 equals the old `gameDir` (unchanged folder).
- [ ] Every place that reads or writes player data (`ClientTools`, `CapeArt`, skins, mod sets, Pages/Home/GamePanel calls listed by `grep -rn "vm.gameDir" ui`) switches to `vm.dataDir`; install/versions/libraries keep `vm.gameDir`.
- [ ] Hidden switch: tapping the app version line in Settings 7 times toggles `test_versions` and shows "Test versions on/off".
- [ ] Full unit tests pass, commit.

### Task 4: Java runtimes with pinned checksums
**Files:** Modify `engine/GameBridge.kt` (`installJava`); Create `engine/JavaRuntimes.kt`; Test `engine/JavaRuntimesTest.kt`.
**Produces:** `object JavaRuntimes { fun url(major: Int): String?; fun sha256(major: Int): String?; fun verify(file: File, major: Int): Boolean }` (21 and 25 only; others null).
- [ ] Step: download both archives once, compute SHA-256, put the values in `JavaRuntimes` (record date and size in a comment).
- [ ] Tests: url(25) ends with `jre25-android-arm64.tar.xz`; url(17) null; verify(file with wrong bytes, 25) false; verify(file whose hash matches a test override) true.
- [ ] `installJava` deletes the archive and throws "Java {N} didn't match its published file, so it wasn't installed" on mismatch, before `installRuntimeNamed`.
- [ ] RED/GREEN, commit.

### Task 5: Launch the selected version in its own folder
**Files:** Modify `engine/GameBridge.kt` (`launch` takes `GameVersion`; `writeProfile` sets `p.gameDir` = folder name for 26.3, null for 1.21.11), `engine/ClientMod.kt` (`sync(ctx, dataDir, version)`: installs the mod jar only for versions it has, removes it otherwise), `engine/GamePanel.kt` (reads data from the profile's game folder).
- [ ] Tests (ClientModTest additions): sync for 26.3 with no 26.3 jar removes `mods/xenion-client.jar` and returns `false`; for 1.21.11 installs as today.
- [ ] Client menu shows "Aqualis Client isn't ready for 26.3 yet" when `clientOn` is false on 26.3.
- [ ] Full unit tests pass, commit.

### Task 6: Versions page and test APK
**Files:** Modify `ui/VersionCard.kt`/Versions page to list `GameVersions.offered(test)`; picture test in `shots/ScreenShots.kt` (`versions_test_on.png`).
- [ ] Picture shows 1.21.11 (default) and 26.3 with a "Test" label when the switch is on; only 1.21.11 when off.
- [ ] Version: build 93, "2.16.3". News entry mentions only the Java checksum check (26.3 stays hidden).
- [ ] Full build with pictures, push, send APK to the owner with the steps to turn on Test versions and install 26.3 (expected on the phone at this point: install works; the game itself may not start until Part 2).
