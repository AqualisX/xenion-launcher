# Boot Screen + Aqualis Title Screen Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A clean boot screen over the black wait, and an Aqualis-themed Minecraft title screen.
**Architecture:** App: pure `BootStages` parser + Compose `BootCurtain` in GamePanel; `MenuBackground` downloads/extracts the panorama into the game folder. Mod: `MenuPack` repository source, `TitleTheme` drawing + mixins.
**Tech Stack:** Kotlin/Compose, Robolectric; Fabric mixins (Java), MC 1.21.11.
**Spec:** `docs/superpowers/specs/2026-12-14-boot-and-title-design.md`

## Global Constraints
- Download only `https://cdn.modrinth.com/...beach%20landscape.zip`, SHA-512 `pinned in code`; only the six `panorama_N.png` are kept.
- Credit text: `Background: GAMING_SHORTS(RAMA) · CC BY 4.0`. Inter OFL license ships with the mod.
- Title look only when Aqualis Client is on and tool `title_screen` = 1; style key `title_style` in {frosted, clear}, default frosted.

## Review Focus
- Game crashes during boot -> curtain gone at once (test: BootStages/visibility rule).
- Log line arrives before the curtain exists -> stage not lost (curtain reads the latest stage, not events only).
- No network / bad download -> menu background skipped, launch continues (test with a failing downloader).
- Zip with extra or path-traversal entries -> ignored (test).
- Player's own panorama pack -> still shown above ours (pack position BOTTOM).

### Task 1: BootStages (app)
Files: Create `engine/BootStages.kt`, Test `engine/BootStagesTest.kt`.
Produces: `object BootStages { val LABELS: List<String>; fun stageOf(line: String): Int? ; const val DONE = 4 }`
(0 Starting Java, 1 Loading mods, 2 Starting Minecraft, 3 Opening the game, 4 done).
- [ ] Tests: Fabric line -> 1, "Setting user:" -> 2, "Backend library:" -> 3, "Reloading ResourceManager" -> 4, other -> null. RED, implement, GREEN, commit.

### Task 2: BootCurtain (app)
Files: Create `engine/BootCurtain.kt`; Modify `engine/GamePanel.kt` (Logger listener, state `bootStage`, remove listener at done); Test: picture in `MenuShots`.
- [ ] Curtain composable per spec; hides when stage==DONE, game exit, or 120 s. Picture `boot_curtain.png`. Full unit tests pass. Commit.

### Task 3: MenuBackground (app)
Files: Create `engine/MenuBackground.kt`, Test `engine/MenuBackgroundTest.kt`; Modify `GameBridge.launch`, `ClientTools.kt` (tool `title_screen` default on, setting `title_style`, `app_version` written at prepare).
Produces: `MenuBackground.install(gameDir, fetch: (url) -> File)`; folder `config/aqualis/menu-pack/` with pack.mcmeta, six panoramas, transparent `textures/gui/title/edition.png`.
- [ ] Tests: good zip -> 6 files + mcmeta; wrong SHA -> nothing written; traversal/extra entries ignored; already installed -> no fetch. RED/GREEN, commit.

### Task 4: Title theme (mod)
Files: Create `client/MenuPack.java`, `client/TitleTheme.java`, mixins `AbstractButtonMixin`, `LogoRendererMixin`, `SplashRendererMixin`, `TitleScreenMixin`; Modify `PackRepositoryMixin`, mixins json, resources (font, textures, OFL).
- [ ] Build mod; run dev game on Xvfb to the title screen with the menu-pack folder; screenshot both styles; check buttons, badge, credit, no splash. Commit.

### Task 5: Ship
- [ ] Version 90 / 2.16.0 + News; full build with pictures; APK; push.
