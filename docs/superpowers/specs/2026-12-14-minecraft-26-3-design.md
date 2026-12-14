# Minecraft 26.3 support (OpenGL + Vulkan + Auto), with the full Aqualis Client

Status: draft after builder check; two questions for the owner open (marked OPEN). Date: 2026-12-14.

## Why
Players want Aqualis to run the newest Minecraft (26.3) on any Android phone, including Mali GPUs such as
the Mali-G57 in the Galaxy A16 5G (Dimensity 6300), with every Aqualis Client mod working, while
1.21.11 keeps working. Success = on the owner's A16 and on other devices testers try, 26.3 starts, reaches
the main menu and plays at a usable frame rate with the Aqualis Client on, and the player can switch the graphics
backend if one does not work on their GPU.

## What we measured (facts, not guesses)
- Mojang's version manifest lists 26.1, 26.1.1, 26.1.2, 26.2, 26.3, 26.4 as releases; all need Java 25.
  26.3 client.jar is 41.5 MB (sha1 e877b6a0…). Fabric Loader 0.20.1 is the latest stable; Fabric lists 26.x as stable.
- 26.2+ ships two graphics backends in one game: a new layer `com.mojang.renderpearl` with
  `backend.opengl` and `backend.vulkan` (VulkanBackend, VulkanDevice, VulkanGpuSurface, VMA, ShaderC, SPIR-V).
  Mojang: 26.2 snapshot 8 made OpenGL the default (Vulkan experimental); 26.4 snapshot 1 makes Vulkan the default.
  26.3 snapshot 5: ShaderC compiles shaders for OpenGL too (so ShaderC natives are needed even without Vulkan).
- 26.3 uses LWJGL 3.4.3 with `lwjgl-sdl` and no `lwjgl-glfw`.
- Our engine (third_party/amethyst) already contains LWJGL 3.4.1 jars and Android arm64 natives for shaderc, vma,
  vulkan, sdl, and a `JRE_25` runtime slot; the Java 25 Android arm64 download URL exists (HTTP 200).
  Vulkan is NOT wired as a game renderer in the engine (code comment: "TODO other backends such as Vulkan").
  Renderers today: MobileGlues (GL->GLES, default) and Zink (GL->Vulkan, ships Adreno driver only).
- Our client mod (client-mod/, 1.21.11, Mojang mappings, 164 distinct net.minecraft/com.mojang imports):
  20 of those classes are missing or moved in 26.3: GuiGraphics -> GuiGraphicsExtractor, PlayerFaceRenderer ->
  PlayerFaceExtractor, the render API (RenderPipeline, GpuDevice, GpuTexture, RenderPass, FilterMode, UniformType,
  VertexFormat, GpuBuffer*) moved to `com.mojang.renderpearl.api.*`, DepthTestFunction replaced by
  CompareOp/DepthStencilState, MultiBufferSource/ItemInHandRenderer/ShareToLanScreen gone or renamed,
  CameraRenderState/SkyRenderState moved to `...state.level`. All GUI drawing, HUD, motion blur, sky, title theme
  and pause menu code touches these. Method-level changes are unknown until it is compiled against 26.3.
- The dev machine has JDK 21 only; Adoptium JDK 25 is reachable; Gradle 9.6.1 is in use. Building a 26.3 mod here is possible.
  The app is hard-wired to 1.21.11 in about 23 places (`M1_VERSION`, `MAIN_KEY`, install, mods filter, profiles).

## Goals
1. App: a version model (1.21.11 and 26.3) for install, Play, selected version, mod compatibility, Java major (21 / 25).
2. Engine: 26.3 starts on Android with OpenGL (MobileGlues), then with Mojang's Vulkan backend; window/input through
   SDL as 26.3 needs; renderer choice Auto / OpenGL / Vulkan; Auto picks per GPU and falls back when a backend fails
   to start; a compatibility check and a log the player can send.
3. Client mod: ONE source tree. Shared code (config, tool logic, math, link to the app) is common; version-specific code
   (drawing, mixins, renderer glue) lives in per-version folders; one build produces `xenion-client-1.21.11.jar` and
   `xenion-client-26.3.jar`; the app installs the one that matches the game.
4. Every Aqualis Client mod works on 26.3 before 26.3 is offered to players (owner's choice).

## Non-goals / anti-goals
- Not 26.1, 26.2 or 26.4 now (but the structure must make them cheap to add).
- No promise that every GPU works; the promise is the fallback chain, the check, and the log. No Zink on Mali.
- Do not weaken security: downloads only from pinned hosts with checksums, no bundled Sodium/Iris/etc., LGPL notices kept.
- Not a failure if 1.21.11 users see no change.

## Constraints
- Release gate: 26.3 is not shown to players until the mod port is complete. Test APKs sent to the owner are not releases.
- Real-GPU testing only on the owner's phone(s) and volunteer testers; desktop checks use software GL (llvmpipe) and,
  if available, software Vulkan; results from desktop do not prove phone behaviour.
- Engine changes go to XenoORIGIN/aqualis-engine (private, LGPL-3.0); never to the upstream Amethyst repo.
- The Java runtime download (AngelAuraMC openjdk build) has no checksum check today; adding a pinned SHA-256 for 25 (and 21) is in scope.
- FPS pack mods (Fabric API, Sodium, Lithium, FerriteCore, ImmediatelyFast) must exist for 26.3 on Modrinth; the "FPS pack" button must degrade to what exists.
- Aqualis Client is Mojang-mapped; 26.x is unobfuscated, so Loom must switch to the non-remapping plugin for the 26.3 build.

## Approaches
Mod structure (owner chose A):
- A. One source tree, common + per-version folders, two jars. Picked: one place for features, cheap next versions.
- B. Copy the mod for 26.3. Rejected: every feature written twice, drift.
- C. Drop 1.21.11. Rejected: no fallback if 26.3 fails on a device.
Graphics: build OpenGL first (smallest risk), Vulkan second, Auto last (owner chose all three).
Alternative considered: skip Mojang's Vulkan and only use Zink; rejected (no Mali driver, owner's phone is Mali).

## Milestones (internal; release only at the end)
M0 Spike: vanilla 26.3 + Fabric starts headless on the dev machine; a 26.3 mod skeleton compiles; list of API breaks.
M1 App: version model; 26.3 install (game, Fabric, Java 25 with pinned checksum); 1.21.11 unchanged (tests).
M2 Engine: 26.3 reaches the main menu on the owner's phone with OpenGL/MobileGlues (test APK + log).
M3 Mod: port in groups (HUD, PvP, visual, sky, utility, performance, pause/title); each group checked headless.
M4 Vulkan: Mojang's Vulkan backend on the phone through an Android surface.
M5 Auto + compat check + log upload (to the owner, not a server).
M6 Gate: all mods on 26.3, full tests, owner approves, then 26.3 appears in Versions.

## Left to the builder
Exact class mapping for each API break; how the engine supplies an Android window surface to SDL/Vulkan; how Auto ranks
GPUs (start with vendor/driver strings, then learn from logs); screen layouts for the version picker and graphics settings.

## Calls made after the builder check (the designer's calls, not the owner's; change them if wrong)
- "Usable frame rate": 26.3 must be no slower than 1.21.11 on the same phone with the same settings (A16, FPS pack,
  render distance 6, resolution at the Low-tier default). Measured with the in-game FPS readout and the boot/section log.
- "Every mod works": all tools in the Client menu work on the default backend (OpenGL). On Vulkan they work as far as the
  mod's own drawing allows; a mod that draws through the render API must be checked on both. Where 26.3 removed what a
  mod hooks into, the mod is changed to the nearest equivalent; if that is impossible the mod is hidden on 26.3 and the
  owner is told which one and why before release. There is no list of acceptance criteria beyond the existing per-mod clip and test.
- Game folders: separate folder per game version (`.minecraft` for 1.21.11, a new one for 26.3). Reason: Minecraft upgrades a
  world on open and the older version cannot open it again. Importing a world from one version to the other is a copy with
  a warning, never a move. Cost: some extra storage.
- Devices: the owner's A16 passing is the release gate. Other phones' results only tune Auto's rules and the compat table.
- Logs: the player shares a redacted log (existing LogRedact) through the Android share sheet; it may include GPU name,
  Vulkan/GL version and Android version, no personal data. The privacy text in onboarding is updated to say so. Nothing is
  sent automatically.
- Existing players: 26.3 appears in Versions as a choice; 1.21.11 stays the default; nobody is moved. The compat check
  warns (does not block) on phones without Vulkan or with little RAM.

## OPEN (owner)
1. Release gate for graphics: must Vulkan and Auto work before 26.3 is offered, or may 26.3 ship with OpenGL only and
   Vulkan marked experimental? Proposal: ship when OpenGL + all mods pass on the A16; Vulkan is a switch labelled experimental;
   Auto = OpenGL unless a GPU is known to prefer Vulkan.
2. Folder layout confirmation (see calls): separate folders per version.
