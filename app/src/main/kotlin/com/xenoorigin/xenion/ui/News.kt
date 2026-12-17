package com.xenoorigin.xenion.ui

import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** ข่าวอัปเดตของ Aqualis บนหน้า Home; build = versionCode ของรุ่นนั้น */
data class NewsItem(val build: Int, val version: String, val title: String, val summary: String, val date: String)

enum class NewsTag(val label: String) { NEW("NEW"), UPDATE("UPDATE") }

object News {
    const val RELEASES_URL = "https://api.github.com/repos/XenoORIGIN/xenion-launcher/releases?per_page=6"
    private val BUILD = Regex("""^build-(\d+)$""")

    /** ข่าวที่ติดมากับแอป ใช้เมื่อยังดึงจาก GitHub ไม่ได้ (เช่น ไม่มีเน็ต หรือ repo ยังเป็น private) */
    val BUILT_IN = listOf(
        NewsItem(102, "2.19.4", "IPv6 servers", "Servers with an IPv6 address now work like any other: type it as [2001:db8::1]:25565 (or without brackets and port), see who is online in the list, and Play joins it straight away.", "Dec 2026"),
        NewsItem(101, "2.19.3", "Your own stand", "Your player on Home now stands the way you posed it in the pose editor: body turned a little, arms and feet set at their own angles, breathing softly. Every move starts from this stand and settles back into it without a jump.", "Dec 2026"),
        NewsItem(100, "2.19.2", "A more relaxed stand", "Your player on Home now stands at ease: arms held out wide from the sides and a little forward, feet close together, still breathing and swaying gently. Wave, Dance and the other moves start and end in this stand. With Reduce motion on, the player stands still.", "Dec 2026"),
        NewsItem(99, "2.19.1", "Steadier server list", "If a server's live icon is broken, the icon the game saved shows instead. Aqualis never asks more than 8 servers at once, and a server that sends odd or endless data can't slow the list down.", "Dec 2026"),
        NewsItem(98, "2.19.0", "Pictures and live server info", "In Where to play, each world shows its picture and each server its icon. Servers show their message the way the server styles it (colours, gradients, bold and more), how many players are on and the ping. A server that can't be reached says so and can still be picked. The place you picked shows its small picture under Play.", "Dec 2026"),
        NewsItem(97, "2.18.0", "Jump straight into a world or server", "Under Play on Home, tap Where to pick one of your worlds or servers. Play then opens the game right into it, with no menus to tap through. Aqualis remembers your pick for each version, keeps your last three places under Recent, and can add a server to the game's own list. A world last played in another version asks before it opens.", "Dec 2026"),
        NewsItem(96, "2.17.1", "Updates work again", "Aqualis now finds its own updates again. When a new version is out, a card shows on Home: tap Update, wait for the download, then confirm the install. Every download is checked against the exact file before it installs.", "Dec 2026"),
        NewsItem(95, "2.17.0", "A new Home and server modes", "Home is new: your player stands full-size in the middle, with your cape on. Drag to turn them, tap for a move, or press Wave or Dance. News and Play sit on the right, and Client mods and Stats are one tap away at the top. With Test versions on, a mode switch at the top left changes the colours of the whole launcher.", "Dec 2026"),
        NewsItem(94, "2.16.4", "Clearer connection errors", "When Aqualis cannot reach Mojang or another server, the message now says why (no internet, DNS, a certificate problem, a timeout). A shaky connection is tried again up to three times before showing an error.", "Dec 2026"),
        NewsItem(93, "2.16.3", "Safer Java installs", "The Java that Minecraft runs on is now checked against the exact file Aqualis expects before it is installed. Behind the scenes, Aqualis is getting ready for newer Minecraft versions.", "Dec 2026"),
        NewsItem(92, "2.16.2", "Main menu fix", "With Fabric API installed (it comes with the FPS pack), the Aqualis main menu showed the game's own background and \"Java Edition\" under the Aqualis name. The beach background now shows and the Aqualis name sits cleanly under the logo.", "Dec 2026"),
        NewsItem(91, "2.16.1", "Privacy and safety", "Game logs hide server addresses, IPs, chat, folders and player names before you see, copy or share them. The game's sign-in file is removed once the game is closed. Settings has a new Delete my data button for the Aqualis player list. Updates only install when their checksum matches the release.", "Dec 2026"),
        NewsItem(90, "2.16.0", "New main menu and a boot screen", "The game's main menu has the Aqualis look: white glass buttons (frosted or clear), a beach background with shaders and the Aqualis name and version under the logo. Turn it off or pick the button look in the Client menu (Aqualis menu). The black screen after Play now shows a clean boot screen until Minecraft starts loading. Also fixes a crash on Android 12 when picking a skin file or importing buttons.", "Dec 2026"),
        NewsItem(89, "2.15.6", "Clean mod icons", "Mod cards in the game show a big white line icon instead of a coloured tile. Mods that are off turn grey, so you see at a glance what is on.", "Dec 2026"),
        NewsItem(88, "2.15.5", "New mod menu", "The in-game mod menu has big tabs on top and easier cards: tap the wide Enabled bar to turn a mod on or off, the gear for its settings, and the heart in the corner to keep it in your favourites. Motion blur is lighter now and turns itself off while the game runs under 30 FPS.", "Dec 2026"),
        NewsItem(87, "2.15.4", "Skin picker fixes", "Getting a skin by Minecraft name works now (it stopped at \"Mojang sent something unexpected\"). The skin window fits short screens and scrolls, the Skin button sits in your offline account's row, and the account list no longer gets squashed.", "Dec 2026"),
        NewsItem(86, "2.15.3", "Your own skin on offline accounts", "Offline accounts can now wear a skin: pick a PNG file from your phone, or take the skin of any Minecraft player by name. Open Accounts, choose your offline account and tap Your skin. You see it in the launcher, in the emote bar and in the game (third person, your hand, inventory, player list). Other players don't see it. Classic or Slim arms are worked out for you and you can switch them.", "Dec 2026"),
        NewsItem(85, "2.15.2", "3D players in the emote bar", "Each emote slot now shows a 3D player wearing your own skin, turned a little to the side and doing the emote, with a soft shadow on the ground under their feet. The bar and its slots cast shadows over the game, and the slot under your finger lifts higher with a deeper shadow.", "Dec 2026"),
        NewsItem(84, "2.15.1", "Emotes in a hotbar", "The emote wheel is now a row of nine slots at the bottom of the screen, like the game's hotbar, numbered 1 to 9. Each slot shows a blocky player doing that emote. Tap one, or put your finger on the bar, slide along it and let go; the slot under your finger lifts, its player moves and its name shows above the bar.", "Dec 2026"),
        NewsItem(83, "2.15.0", "Better emotes and a bigger HUD", "Every emote was redone. Wave now lifts your arm out to the side and waves it, and Point stays at shoulder height, so neither looks like a gesture it shouldn't. Cheer raises both arms through the sides, Clap brings your hands together in front, Facepalm puts your hand on your forehead, Bow puts a hand behind your back and Dance moves more. The emote wheel is bigger: each tile shows a small moving figure of its emote, the wheel springs open, and you can slide your finger to an emote and let go to play it. The game now uses the whole screen, so there is no black bar on the camera side pushing the game over; Settings > Graphics > Use the whole screen turns that off. New mod: Bigger GUI lets the hotbar, hearts and chat grow past Minecraft's usual limit while you play, and menus keep their normal size.", "Dec 2026"),
        NewsItem(82, "2.14.0", "PvP mods, and a clip of every kill", "A new PvP group in Client mods. Combo counter shows how many hits in a row you land and pops on every hit. Auto GG says gg in chat when you get a kill, players only unless you choose mobs too. Reach display shows how far your last hit landed. Hitbox display draws a box around players and mobs, with the one you're fighting in red. W-Tap indicator tells you whether you reset your sprint between hits. Target HUD shows who you're fighting with their face, health bar, armor and distance. Projectile trajectory shows where an arrow, trident, pearl, snowball or potion will land; many servers ban it, so it starts off. Low HP warning makes the screen edges glow red and beat like a heart. Also new: Hit colour, Item physics, Sword trail, Hand sway, Pack display, Aqualis Aura (light around you that warms up with your combo) and Music reactive HUD (your HUD pulses to the music playing on your phone). Fight replay clip saves the last seconds of a fight as a video in your Gallery when you get a kill. Clear weather is now Weather changer: clear, rain or a storm.", "Dec 2026"),
        NewsItem(81, "2.13.0", "Shulker Box Preview and mods you can watch", "New mod: Shulker Box Preview. Point at a shulker box in your inventory or a chest and you see what is inside in a 9 × 3 grid in the box's own colour, with how many of each. The Client mods menu is now a grid of cards: each mod has its own coloured icon and a picture from the game, and tapping a mod plays a short clip recorded in real Minecraft that shows the game with the mod off and then on. Capes, the Aqualis mark on name tags and motion blur now show even when Fabric API isn't installed; before, the cape could turn plain black and the mark an empty box.", "Dec 2026"),
        NewsItem(80, "2.12.1", "The real Aqualis mark on name tags", "The mark in front of your name, over your head, in the player list and in chat, is now the real Aqualis logo from the app icon, smooth and sharp, instead of the old blocky drawing.", "Dec 2026"),
        NewsItem(79, "2.12.0", "In-game menus, like a film", "The Game menu and the Client mods menu open like a scene in a film: the game darkens toward the edges, black bars slide in at the top and bottom, and the menu glides forward and settles while a light runs across the glass. The Game menu now has its sections down the left, like the mods menu, and the highlight glides between them. Sections slide in the way you moved, rows come in one after another, and a mod's icon pops when you turn it on. Your on-screen buttons fade away while a menu is open, so they no longer sit on top of it. Reduce motion turns the movement off.", "Dec 2026"),
        NewsItem(78, "2.11.0", "Moving glass and smoother motion", "The glass now moves: a soft band of light sweeps slowly across each panel, with faint ripples like light under water, over a dark, blurred game scene that drifts behind it. Pages slide the way the tabs go, cards and rows come in one after another, buttons send out a ring of light from where you touch, switches spring across, numbers count up and the download bar glides with a running shine. Reduce motion turns all of it off.", "Dec 2026"),
        NewsItem(77, "2.10.0", "Calmer and clearer", "The coloured glow behind the app is gone, panels and buttons are one flat colour, and buttons have plain corners. Home has less on it: your play time is one line, Client mods shows how many are on with a switch for each one that is on, and What's new shows the newest note. Titles are normal words instead of spaced-out capitals.", "Dec 2026"),
        NewsItem(76, "2.9.1", "The blue look is back", "Aqualis is back to the look you liked: blue glass, the tabs along the top, and the Home dashboard with your player card, Client mods, what's new and the mods that are on. Ocean is the theme again; your accent colour stays.", "Dec 2026"),
        NewsItem(75, "2.9.0", "A new Home", "Home is now a lobby. Your 3D player stands on a podium under turning light rays: drag to spin them, tap for a move. The version and a big Play button sit beside them. On the left, On now has quick switches for every Client mod, with the ones that are on at the top, and a button to all Client mods.", "Dec 2026"),
        NewsItem(74, "2.8.0", "Cartoon look", "Aqualis now has a bold cartoon look on a dark background: thick dark outlines and hard shadows on panels, cards and buttons, and buttons sink into their shadow when you press them. The picked page in the side menu is a coloured sticker, and card titles are small stickers too. Headings keep the same clean font.", "Dec 2026"),
        NewsItem(73, "2.7.1", "Clean headings", "Headings are back to clean, easy-to-read text. The dark-grey look and the side menu stay.", "Dec 2026"),
        NewsItem(71, "2.6.0", "A new layout", "The pages now sit in a menu down the left side, so the screen has more room for what you are doing. Settings is at the bottom of the menu with a Play button under it, so you can start the game from any page. Each page has a heading and a short line about it, your account is at the top of Home, and Accounts and the Client mods card are tidier.", "Dec 2026"),
        NewsItem(70, "2.5.0", "A new look", "Aqualis has a new modern look: flat dark-grey panels, lighter cards, thin borders and solid buttons with a crisp edge. Graphite is the new default; Ocean, Lagoon and Midnight are still in Settings > Appearance, and the accent colour still changes buttons and highlights. Panels no longer blur what is behind them, which is lighter on the phone.", "Dec 2026"),
        NewsItem(69, "2.4.1", "Tuned for your phone", "Aqualis now looks at your phone and picks the game memory, picture size and view distance to fit it, and holds steady clocks so frames stop swinging as the phone heats up. Before, every phone got 1 GB and the same settings. Settings > Graphics shows what was picked, a Tune again button, and how long the last start took.", "Dec 2026"),
        NewsItem(68, "2.4.0", "Updates that really arrive", "When a new Aqualis is out, a card pops up when you open the app with what is new, its size and an Update now button with a download bar. Later hides it until the next build, and Settings shows a dot while an update waits. Downloads are checked against the official release before they install. Settings now only lists what works: Renderer offers Auto, MobileGlues and Zink (Vulkan), and switches back to Auto if your phone can not run Zink.", "Dec 2026"),
        NewsItem(67, "2.3.4", "Bolder sky colours", "Sky colours now paint the whole sky, right down to the pale haze above the horizon. Vivid is a rich blue, Deep a darker blue, Aqua a bright turquoise. Tested in real Minecraft.", "Dec 2026"),
        NewsItem(66, "2.3.3", "Skybox really shows now", "Found the real cause: the skybox was drawn every frame but facing away from you, so the game hid it. Fixed and tested in real Minecraft: northern lights, nebula and sunset now cover the sky.", "Dec 2026"),
        NewsItem(65, "2.3.2", "Sky check", "Turning on Sky colours or Skybox now shows a short check two seconds later, so we can see where the sky gets stuck on your phone. Vivid sky colours are stronger.", "Dec 2026"),
        NewsItem(64, "2.3.1", "Sky fixes", "Sky colours now change the whole sky, not just the very top: the haze near the horizon gets the same look. Skybox shows all the time unless you pick At night. Switching either one shows a short message in the game.", "Dec 2026"),
        NewsItem(63, "2.3.0", "Motion blur", "Client menu > Visual > Motion blur: the picture smears softly while you turn the camera, at low, medium or high strength. Standing still stays sharp, and so does your hand. Off until you turn it on.", "Dec 2026"),
        NewsItem(62, "2.2.0", "Beautiful sky", "A new Sky group in the Client menu. Sky colours gives deeper blues, stronger sunrises and sunsets and brighter stars. Skybox paints the sky with northern lights, a nebula or a sunset, at night or all day. Time changer and Clear weather moved here too.", "Dec 2026"),
        NewsItem(61, "2.1.2", "Your real skin on Home", "The face on your player card and the 3D player in Accounts now wear the same skin you have in the game. Offline players get the same default skin the game picks for their name (Steve, Alex and the others), read from the game files on your phone. Slim-arm skins show with slim arms.", "Dec 2026"),
        NewsItem(60, "2.1.1", "A new Home and a Stats page", "Home is now a dashboard: a greeting, your player card with your skin\u2019s face and name tag, today\u2019s play time and streak, how many Client mods are on, what\u2019s new, and the mods on right now (switch them off from Home). The menu moved to tabs along the top. New Stats tab with play time per day, a 17-week activity map and your most played versions; it stays on this phone. Pick your own accent colour in Settings > Appearance.", "Dec 2026"),
        NewsItem(58, "2.0.1", "Blue is back, calmer cape", "The app is back to the blue glass look of 1.9 (Home included), with the new features kept. The in-game Client menu is now a list with every mod’s name and a short note, and tapping a mod opens its settings right there. Capes hang and trail calmly instead of shaking, and cost less to draw. Game music is left alone.", "Dec 2026"),
        NewsItem(57, "2.0.0", "A cleaner Aqualis", "A calmer black and white look with a little blue, a simpler Home and a clean pause screen. The Client menu is redesigned, and its round buttons can be moved and resized (Client menu > Move buttons). One sharp Aqualis cape (or your own picture) that hangs and moves like real cloth, and a crisp name tag mark. Emotes are livelier, and what you kill plays a death animation with a hit marker and kill pop, all free. New: play music from a folder inside the game (Settings > Game), and Low memory mode (Settings > Java) for phones with little RAM. The Store is gone for now.", "Dec 2026"),
        NewsItem(56, "1.9.0", "Kill effects, lyrics and your cape on Home", "Pick a free kill effect (Splash, Sparkle, Hearts) in the new Store; more effects are shown there and go on sale soon. Lyrics shows the words of the song playing on your phone while you play (Client menu > HUD). Your cape now shows on the 3D player in the app, and Home is back to the earlier layout.", "Dec 2026"),
        NewsItem(55, "1.8.0", "Emotes and Steady FPS", "Tap the new emote button in game to wave, dance, cheer, clap, bow, sit, point, shrug or facepalm. Aqualis players who share in Aqualis mark see each other\u2019s emotes on the same server. Steady FPS (Client menu > Performance) shortens the view distance when frames drop and brings it back when there is room.", "Dec 2026"),
        NewsItem(54, "1.7.1", "See other Aqualis players", "Turn on Client menu > Aqualis mark > Show to other Aqualis players and you will see the Aqualis mark and Aqualis capes on other players who did the same. Off unless you turn it on; your own cape picture is never shared.", "Dec 2026"),
        NewsItem(53, "1.7.0", "Capes and a clean glass look", "Wear an Aqualis cape in game: six designs or your own picture, with cloth that sways as you move (Accounts page, or Client menu > Cape). Your name tag now shows the Aqualis mark. The whole app and the in-game menus have a cleaner blue glass look.", "Dec 2026"),
        NewsItem(52, "1.6.0", "Lobby Home and Aqualis pause menu", "Home is now a living lobby: your player stands in the middle and can wave, dance, sit, swing a sword, stretch, look around and cheer. Pausing the game shows the Aqualis menu with Client settings, Waypoints and our Discord.", "Dec 2026"),
        NewsItem(51, "1.5.1", "Quick waypoint button", "A new button by the Aqualis menu: tap to set a waypoint where you stand, hold to set it at the block you look at. Turn it off in the Waypoints settings.", "Dec 2026"),
        NewsItem(50, "1.5.0", "Waypoints", "Mark places where you stand, where you look or at coordinates. Each one has a name, a colour, a beam of light, a glowing frame and its distance, plus an arrow when it's off screen. A Death point is set when you die. Points are kept per world, server and dimension. Find them in the Client menu.", "Dec 2026"),
        NewsItem(49, "1.4.1", "See your modpack on Home", "When you play with a modpack, Home shows its name next to the mods count.", "Dec 2026"),
        NewsItem(48, "1.4.0", "Texture packs, shaders and modpacks", "Get texture packs, shaders (with Iris) and Fabric modpacks from Modrinth in the Mods tab. Bring your buttons from Pojav, Mojo, Zalith or Fold Craft. Freelook and zoom now let you look around while you hold them, and Home moves more: water, a glowing Play button and a player you can spin.", "Dec 2026"),
        NewsItem(47, "1.3.0", "31 in-game mods, new Client menu", "A card menu with search and groups: HUD, Visual, Utility and Performance. New: freelook, custom crosshair, block outline, fullbright, time changer, clear weather, chat time, dynamic FPS and more. Move and resize your HUD right on the game screen.", "Dec 2026"),
        NewsItem(46, "1.2.0", "Your buttons, your way", "Pick a button look (Glass, Solid, Outline, Blocky) with your own colour, opacity and corners. Resize buttons by dragging the corner dot or pinching. A new default layout, and the whole game screen in Aqualis blue.", "Dec 2026"),
        NewsItem(45, "1.1.0", "Aqualis Client in game", "Fabric 1.21.11 only, mod icons and versions, plus in-game tools: FPS, ping, CPS, keystrokes, coordinates, zoom, toggle sprint and FPS boost.", "Dec 2026"),
        NewsItem(43, "1.0.0", "Hello, Aqualis", "A new name, a calm blue glass look, smooth motion and a first-run setup.", "Dec 2026"),
        NewsItem(39, "0.20.1", "Mods per version", "Each game version keeps its own mods, and mods for another version are turned off before playing.", "Dec 2026"),
        NewsItem(38, "0.20.0", "A brand-new Home", "Last played profiles, news and your own background art.", "Dec 2026"),
        NewsItem(35, "0.18.0", "Play time", "See when you last played each version.", "Dec 2026"),
        NewsItem(28, "0.14.0", "Mods from Modrinth", "Search mods, install the FPS pack and their required mods.", "Dec 2026"),
    )

    /** NEW = รุ่นที่กำลังใช้อยู่หรือใหม่กว่า; ที่เหลือ = UPDATE */
    fun tag(item: NewsItem, currentBuild: Int) = if (item.build >= currentBuild) NewsTag.NEW else NewsTag.UPDATE

    /** อ่านรายการ release จาก GitHub (tag แบบ build-<versionCode>); ข้าม release ที่ข้อมูลไม่ครบ */
    fun parseReleases(json: String): List<NewsItem> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.getJSONObject(i)
            if (o.optBoolean("draft")) return@mapNotNull null
            val code = BUILD.find(o.optString("tag_name"))?.groupValues?.get(1)?.toIntOrNull() ?: return@mapNotNull null
            val name = o.optString("name").ifBlank { "Build $code" }
            val body = o.optString("body").lines().map { it.trim().trimStart('-', '*', '#', ' ') }.firstOrNull { it.isNotEmpty() }.orEmpty()
            NewsItem(code, name.substringBefore(':').trim(), name.substringAfter(':', name).trim(), body.take(120), monthYear(o.optString("published_at")))
        }
    }.getOrDefault(emptyList())

    private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    fun monthYear(iso: String): String {
        val y = iso.take(4).toIntOrNull() ?: return ""
        val m = iso.drop(5).take(2).toIntOrNull()?.takeIf { it in 1..12 } ?: return "$y"
        return "${MONTHS[m - 1]} $y"
    }

    /** ข่าวจาก GitHub รวมกับที่ติดมากับแอป (ไม่ซ้ำ build) เรียงจากใหม่ไปเก่า */
    fun merge(remote: List<NewsItem>, builtIn: List<NewsItem> = BUILT_IN): List<NewsItem> {
        val seen = remote.map { it.build }.toSet()
        return (remote + builtIn.filter { it.build !in seen }).sortedByDescending { it.build }
    }

    /** เรียกจากเธรดพื้นหลัง: ลองดึงจาก GitHub (เก็บสำเนาไว้ใน cache) ถ้าไม่ได้ใช้สำเนาเดิมหรือข่าวในตัวแอป */
    fun load(cacheDir: File): List<NewsItem> {
        val cache = File(cacheDir, "news.json")
        val fresh = runCatching {
            val c = URL(RELEASES_URL).openConnection() as HttpURLConnection
            try {
                c.connectTimeout = 8_000; c.readTimeout = 8_000
                c.setRequestProperty("Accept", "application/vnd.github+json")
                if (c.responseCode != 200) null else c.inputStream.bufferedReader().use { it.readText() }
            } finally { c.disconnect() }
        }.getOrNull()
        if (fresh != null && parseReleases(fresh).isNotEmpty()) runCatching { cache.writeText(fresh) }
        val text = fresh ?: runCatching { cache.takeIf { it.isFile }?.readText() }.getOrNull()
        return merge(text?.let { parseReleases(it) } ?: emptyList())
    }
}
