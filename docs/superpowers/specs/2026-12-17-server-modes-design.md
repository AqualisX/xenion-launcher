# Server modes (part 1): design

Date: 2026-12-17. Approved by the user ("ลองทำมา") after the proposal in chat.

## Intent

The user played Dawn Client and liked its mode switch (Dawn ↔ MCPVP): one tap turns the whole
launcher into a server's theme, and Play takes you into that server. Aqualis should have the
same idea, in its own look, so players get more than a bare Play button.

## Goals (part 1)

- A mode switch at the top of Home: the first chip is always **Aqualis**; more chips follow.
- Picking a mode re-colours the app (accent), changes the hero background, and shows the
  mode's tagline.
- If the mode has a server address, the Play button reads "Play on <name>" and the game opens
  straight into that server (Minecraft's `--quickPlayMultiplayer`, supported on 1.20+, so on
  both 1.21.11 and 26.3).
- The choice is remembered.

## Non-goals (later parts)

- Remote list of modes (Supabase or website JSON), server logos and pictures downloaded from the web.
- Re-theming the in-game main menu per mode.
- Ranked, leaderboards, tourneys, points, stores.

## Anti-goals

- No other server's name, logo or art without the owner's permission. Part 1 ships only
  Aqualis and a **Demo** mode with our own colours and no address, shown only while
  Test versions is on.
- No way for mode data to inject extra arguments into the game command line.

## Approaches considered

1. **Engine adds `--quickPlayMultiplayer host:port`** from a value the launcher hands over.
   Works for every version and needs no mod. Small change in our engine fork. **Picked.**
2. Client mod reads `config/aqualis-join.txt` and connects from the title screen. Only works
   when Aqualis Client is loaded (not 26.3 yet), and flashes the title screen first.
3. Write the server into `servers.dat` and let the player tap it. Not one tap; rejected.

## Design

- `ServerMode(id, name, tagline, accent: Accent, scene, address: String?)` in `ui/ServerModes.kt`.
  `scene` picks one of our own backgrounds or a two-colour gradient.
- `ServerModes.ALL` = Aqualis (no address, follows the player's own accent) and Demo (RED
  accent, red gradient, no address, test-only). `offered(testVersions)` filters.
- `ServerModes.validAddress(s)`: `host[:port]`, host only `[A-Za-z0-9.-]`, 1–253 chars, port
  1–65535. Anything else counts as no address.
- Home: a pill row of chips above the hero. Selected chip uses the mode accent. Hero background
  and Play label follow the mode. Saved in prefs as `server_mode`.
- Theme: while a mode other than Aqualis is picked, `Xc.accent` = the mode accent; switching
  back restores the player's own accent.
- Launch: `GameBridge.launch` puts the validated address in the engine intent; the engine
  (`Tools.getMinecraftClientArgs`) appends `--quickPlayMultiplayer <address>` when present,
  after re-checking it with the same rule.

## Left to the builder

Chip styling, the exact Demo colours, and test layout, following the existing Home look.

## Addendum (same day): Home rework, approved ("เอาตามนี้")

The user asked for a reworked Home with the player standing full-body in the middle, like Dawn's hero.

- Left, most of the width: one big hero card. Mode switch chips on its top-left. Background = mode
  gradient or the player's banner art. The existing 3D `SkinView` stands in the middle (drag to turn,
  tap for a move, cape on, still when Reduce motion is on) with the name tag above, and two pose
  chips (Wave, Dance) at the bottom.
- Right column: news (two latest, "See all" opens the full list) and a Play box showing the version
  and the mode's Play label.
- Greeting, Client mods card and the stats line leave the main area; small chips top-right open the
  Client mods and Stats tabs.
- Our own art only. Execution: inline in this session, one whole-branch review at the end.
