# Place Pictures and Server MOTD Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Pictures for worlds and servers in the Quick join sheet, and live server info (styled MOTD, players, ping).

**Architecture:** `quick/Pictures.kt` reads and downsamples PNGs (file or Base64/data URI) with size caps. `quick/Motd.kt` turns a status `description` (legacy § string or text component JSON) into styled runs. `quick/ServerPing.kt` speaks the Server List Ping over a socket with SRV lookup and hard limits. The view model pings when the sheet opens; Home draws thumbnails and the MOTD.

**Tech Stack:** Kotlin, Compose, org.json (Android; real org.json in tests), android.net.DnsResolver (API 29+, minSdk 31), JUnit4 + Robolectric.

**Spec:** `docs/superpowers/specs/2026-12-17-place-pictures-and-motd-design.md`

## Global Constraints

- Picture files ≤ 1 MB; decoded with `inSampleSize` so the longest side is ≤ 128 px; bad data → null.
- Ping: connect + read timeout 3 s per server; ≤ 8 at once; packet length VarInt ≤ 3 bytes and ≤ 2,097,151; JSON string ≤ 262,144 chars; any failure → unreachable.
- MOTD: ≤ 2 lines shown; ≤ 4,096 characters and ≤ 2,000 runs and depth ≤ 32 parsed.
- Address: `host[:port]`; no port → SRV `_minecraft._tcp.host` (not for IP literals) else 25565.
- Version 98 / "2.19.0"; News item 98.

## Review Focus

- A server that sends a 2 MB length then trickles bytes → times out in 3 s, no freeze (Task 2 fake-server test with a slow server).
- Gradient MOTD from a plugin (`extra` with one `#RRGGBB` colour per letter) → each letter keeps its colour (Task 2 Motd test).
- `§x§F§F§0§0§0§0Red` hex form → red run (Task 2 Motd test).
- A world without `icon.png` → letter square, no crash (Task 1 test).
- Server unreachable → row still selectable, says "Can't reach right now" (Task 3 test).

---

### Task 1: Pictures

**Files:** Create `quick/Pictures.kt`; modify `quick/Places.kt` (`WorldEntry.icon: File? = null` set when `icon.png` exists; `ServerEntry.icon: String? = null` from the `icon` tag); test `quick/PicturesTest.kt` (Robolectric), extend `PlacesTest`.

**Interfaces:** `object Pictures { const val MAX_BYTES = 1 shl 20; fun sampleSize(w: Int, h: Int, max: Int = 128): Int; fun base64Png(s: String?): ByteArray?` (accepts raw Base64 or `data:image/png;base64,`; null if bad or > MAX_BYTES) `; fun decode(bytes: ByteArray?): android.graphics.Bitmap?; fun file(f: File?): android.graphics.Bitmap? }`.

- [ ] Tests: `sampleSize(64,64)=1`, `(256,256)=2`, `(1024,512)=8`; `base64Png("data:image/png;base64,"+b64)` = bytes; garbage → null; over 1 MB → null; `decode` of a 4×4 PNG made with Bitmap.compress → 4×4; `decode(garbage)` = null; `Worlds.list` sets `icon` when `icon.png` exists, null otherwise; `ServerList.read` carries the `icon` string.
- [ ] Run RED → implement → GREEN; commit `Quick join: world pictures and server icons (reading)`.

### Task 2: MOTD and Server List Ping

**Files:** Create `quick/Motd.kt`, `quick/ServerPing.kt`; tests `quick/MotdTest.kt`, `quick/ServerPingTest.kt`.

**Interfaces:**
- `data class Run(val text: String, val color: Int? /*0xRRGGBB*/, val bold: Boolean = false, val italic: Boolean = false, val underlined: Boolean = false, val strikethrough: Boolean = false, val obfuscated: Boolean = false)`; `object Motd { fun fromDescription(d: Any?): List<Run>` (String, JSONObject, JSONArray) `; fun legacy(s: String, base: Run = Run("", null)): List<Run>; fun lines(runs: List<Run>, max: Int = 2): List<List<Run>> }`.
- `data class ServerStatus(val motd: List<Run>, val online: Int?, val max: Int?, val version: String?, val favicon: String?, val pingMs: Long)`; `object ServerPing { fun parseAddress(a: String): Pair<String, Int?>; fun status(json: String, pingMs: Long): ServerStatus?; fun ping(address: String, timeoutMs: Int = 3000, srv: (String) -> Pair<String, Int>? = ::srvLookup): ServerStatus?` (null = unreachable) `; fun srvLookup(host: String): Pair<String, Int>?; fun parseSrv(dnsResponse: ByteArray): Pair<String, Int>? }`.

- [ ] Tests (Motd): legacy `"§6Gold §lBold§r plain"` → gold, gold+bold, plain(null); colour resets bold; `§x§F§F§0§0§0§0Red` → 0xFF0000; component `{"text":"A","color":"red","extra":[{"text":"B","bold":true},{"text":"C","color":"#123456"}]}` → A red, B red bold, C #123456; gradient list of 3 letters keeps 3 colours; `"text"` with `§a` inside a component; `lines` splits on `\n` and keeps 2; depth/size limits stop without exception.
- [ ] Tests (ServerPing): `parseAddress("a.b")=("a.b",null)`, `("a.b:25570")=("a.b",25570)`; `status()` on a sample JSON (string description, component description, missing players); `parseSrv` on a hand-built DNS answer; a local fake server (ServerSocket on 127.0.0.1) answering the handshake → `ping("127.0.0.1:<port>")` returns MOTD/players; a server that claims a 2 MB packet and sends nothing → null within ~3.5 s; a closed port → null.
- [ ] RED → implement → GREEN; commit `Quick join: server list ping and styled MOTD`.

### Task 3: Sheet and Home, ship

**Files:** modify `ui/LauncherViewModel.kt` (`var serverInfo: Map<String, PingState>`; `fun refreshPings()` on IO, ≤ 8 at once; `sealed class PingState { Loading; Done(ServerStatus); Unreachable }` in `quick/`), `ui/Home.kt` (`PlaceThumb`, MOTD text with `AnnotatedString`, obfuscated ticker, Where-line thumbnail), `ScreenShots.kt`, `build.gradle.kts` (98 / 2.19.0), `News.kt` (item 98); test `ui/QuickJoinHomeTest.kt` additions.

- [ ] Tests: a server whose ping is Unreachable shows "Can't reach right now" and is still selectable; a Done state shows its MOTD text and "12/100"; a world row with `icon.png` has content description "… picture"; Where line still works.
- [ ] RED → implement → GREEN; full suite; shots at both sizes checked; release build verified (98 / 2.19.0); commit; push.
