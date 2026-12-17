# Place pictures and server MOTD — design

Approved by the user on 2026-12-17 ("ก" for pictures on worlds and servers, then "เอาตามนี้" for live server
info with plugin MOTDs).

## Intent

The Quick join sheet (Home → Where) should look like the game's own lists: each world shows its picture,
each server shows its icon and its message of the day (MOTD) as the server's plugins style it (colours,
gradients, bold…), with players online and ping.

## Goals

- **World pictures**: `saves/<world>/icon.png` shown as a 44dp rounded square left of each world row.
  No picture or a broken one → a plain square with the first letter of the name.
- **Server icons**: the live favicon from the server ping first, else the cached `icon` (Base64 PNG) from
  `servers.dat`, else the first letter.
- The **Where** line on Home shows the small picture of the picked place.
- **Live server info** when the sheet opens: each server is pinged once (Server List Ping), at most 3 s
  each, all at once (no more than 8 at a time). The row shows up to 2 MOTD lines, `online/max` players and
  the ping in ms. A server that can't be reached says "Can't reach right now" and can still be picked.
- **MOTD formats**: a plain string with legacy `§` codes (§0–§f colours, §k–§o styles, §r reset, and the
  `§x§R§R§G§G§B§B` hex form), and a text component (string, list or object with `text`, `color` as a
  name or `#RRGGBB`, `bold`, `italic`, `underlined`, `strikethrough`, `obfuscated`, `extra`; children
  inherit). `§` codes inside component text are honoured too. Obfuscated text shows changing random letters
  (still under Reduce motion).
- **SRV**: an address without a port looks up `_minecraft._tcp.<host>` first, else uses port 25565.
- Version 2.19.0 (98).

## Non-goals

- Pinging anywhere else than the opened sheet; saving ping results; refreshing `servers.dat` icons.
- Fonts, click/hover events, `translate` keys (shown as their fallback/empty), `shadow_color`.
- The legacy (0xFE) ping for servers older than 1.7.

## Anti-goals

- A hostile or broken server must never crash or freeze the app: hard limits on packet size (≤ 2,097,151
  bytes, per the protocol), JSON size, MOTD length/depth, picture file size (≤ 1 MB) and decoded size
  (downsampled to ≤ 128 px); everything off the main thread; any error = "Can't reach right now".
- Nothing about the player is sent beyond what the game's own Multiplayer screen sends (the phone's IP).

## Facts (minecraft.wiki, checked 2026-12-17)

- World folder lists `icon.png` (`.minecraft` page). Size/creation time not stated → any size accepted.
- `servers.dat` `icon`: "Base64-encoded PNG data of the server icon."
- Server List Ping: Handshake 0x00 (VarInt protocol −1, String address, UShort port, VarInt next state 1),
  Status Request 0x00 → Status Response 0x00 (String JSON), Ping 0x01 (Long) → Pong 0x01. Packet length
  VarInt ≤ 3 bytes. JSON: `version.name`, `players.max/online`, `description` (string with § codes from
  vanilla, component from Spigot/Paper), `favicon` = `data:image/png;base64,…` (64×64).
- Formatting codes table (§0 #000000 … §f #FFFFFF; k obfuscated, l bold, m strikethrough, n underlined,
  o italic, r reset; a colour code resets styles). Text component named colours map to the same values.

## Approaches

1. **Ping in the app, parse MOTD ourselves** — picked: no new dependency, full control of limits.
2. A third-party status web API — dropped: sends the player's server list to someone else, needs network
   to that service, and plugin styling often arrives flattened.
3. Show only cached `servers.dat` data — dropped: has no MOTD at all.

## Left to the builder

Exact row layout, the obfuscated glyph set and tick rate, how the ping figure is coloured.
