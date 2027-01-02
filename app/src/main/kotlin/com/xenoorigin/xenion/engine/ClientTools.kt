package com.xenoorigin.xenion.engine

import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.security.SecureRandom
import java.util.Locale
import java.util.Properties

/**
 * Fenix Client's in-game tools (HUD, zoom, freelook, visuals, …), as the launcher sees them.
 * The choices live in config/aqualis-client.properties, which the Fabric mod reads when the game starts.
 * While the game runs, the Client menu changes them live over 127.0.0.1 with a per-launch token,
 * so no other app on the phone can switch them.
 *
 * Values: tools are "1"/"0"; settings are one of their listed choices; HUD places are
 * "hud.<tool>" = "x,y,scale" with x and y as fractions of the screen.
 */
object ClientTools {
    const val PORT = 47654
    const val FILE = "config/aqualis-client.properties"

    enum class Group(val title: String) { HUD("HUD"), PVP("PvP"), VISUAL("Visual"), SKY("Sky"), UTILITY("Utility"), PERFORMANCE("Performance") }

    data class Choice(val value: String, val label: String)
    data class Setting(val key: String, val title: String, val choices: List<Choice>, val default: String)
    data class Tool(
        val key: String,
        val title: String,
        val help: String,
        val group: Group,
        val settings: List<Setting> = emptyList(),
        /** Shown under the card: things the player should know before using it. */
        val note: String? = null,
        /** On until the player turns it off. */
        val defaultOn: Boolean = false,
        /** Draws a block on the HUD that can be moved in the HUD editor (always true for the HUD group). */
        val movable: Boolean = false,
    ) {
        val onHud get() = group == Group.HUD || movable
    }

    private fun c(vararg pairs: String) = pairs.toList().chunked(2).map { Choice(it[0], it[1]) }

    private val ON_OFF = c("on", "On", "off", "Off")

    private val COLORS = c("white", "White", "aqua", "Aqua", "blue", "Blue", "green", "Green", "yellow", "Yellow", "pink", "Pink")

    /** Settings for every HUD tool together (look of the text and boxes). */
    val HUD_SETTINGS = listOf(
        Setting("hud_style", "Look", c("box", "Box", "shadow", "Shadow", "plain", "Plain"), "box"),
        Setting("hud_color", "Text colour", COLORS, "white"),
    )

    val TOOLS = listOf(
        // HUD
        Tool("fps", "FPS", "Frames per second.", Group.HUD),
        Tool("ping", "Ping", "Your latency to the server, with signal bars. Shows - in single player.", Group.HUD),
        Tool("cps", "CPS", "Clicks per second: attack | use.", Group.HUD),
        Tool("keystrokes", "Keystrokes", "W A S D, attack, use and jump. Keys sink and light up as you press them, and show your clicks per second.", Group.HUD),
        Tool("coords", "Coordinates", "Your X Y Z position.", Group.HUD),
        Tool("direction", "Direction", "A compass strip that slides as you turn, with your heading under it.", Group.HUD),
        Tool("armor", "Armor status", "Your armor and held item, with what is left of each as a number and a coloured line.", Group.HUD),
        Tool("potions", "Potion effects", "Active effects with their picture, the time left and a line that runs out.", Group.HUD),
        Tool("clock", "Clock", "The time on your phone.", Group.HUD),
        Tool("biome", "Biome", "The biome you're standing in.", Group.HUD),
        Tool("speed", "Speed", "How fast you're moving, in blocks per second.", Group.HUD),
        Tool("day", "Day counter", "Days passed in this world.", Group.HUD),
        Tool("session", "Session time", "How long you've been playing this world.", Group.HUD),
        Tool("items", "Arrows & blocks", "How many arrows and blocks you're carrying.", Group.HUD),
        Tool("lyrics", "Lyrics", "The words of the song playing on your phone (Spotify, YouTube Music and others), in time with the music.", Group.HUD,
            note = "Needs music access: Fenix > Settings > Game > Lyrics. The song's name, artist, album and length go to LRCLIB (lrclib.net) to find the words."),
        Tool("pack_display", "Pack display", "The resource packs you have on, top first.", Group.HUD),
        // PvP
        Tool("combo", "Combo counter", "How many hits in a row you land before you get hit. The number pops on every hit and turns gold at 5 and red at 10.", Group.PVP, movable = true,
            note = "A hit counts when the game shows the target taking damage, so spam clicks don't add to it."),
        Tool("auto_gg", "Auto GG", "Says gg in chat every time you get a kill.", Group.PVP, listOf(
            Setting("gg_text", "Message", c("gg", "gg", "GG", "GG", "gg_wp", "gg wp", "good_game", "good game"), "gg"),
            Setting("gg_who", "After killing", c("players", "Players only", "all", "Players and mobs"), "players"),
        ), note = "It sends a real chat message. On some servers many messages in a row count as spam, so keep it on players only there."),
        Tool("reach", "Reach display", "How far away your last hit landed, in blocks, measured like the server does: from your eyes to the edge of the target.", Group.PVP, movable = true),
        Tool("hitbox", "Hitbox display", "Thin boxes around players and mobs show exactly where you can hit them. The one you're fighting turns red.", Group.PVP, listOf(
            Setting("hitbox_who", "Show on", c("living", "Players and mobs", "players", "Players only", "all", "Everything"), "living"),
            Setting("hitbox_color", "Colour", c("white", "White", "aqua", "Aqua", "green", "Green", "red", "Red", "yellow", "Yellow", "pink", "Pink"), "white"),
            Setting("hitbox_look", "Where they look", ON_OFF, "off"),
        ), note = "Walls hide the boxes, the same as the game's own F3 + B."),
        Tool("wtap", "W-Tap indicator", "Shows whether you reset your sprint between hits (let go of forward, then press it again) and how often you do it in this fight.", Group.PVP, movable = true),
        Tool("low_hp", "Low HP warning", "When your health is low, the edges of the screen glow red and beat like a heart.", Group.PVP, listOf(
            Setting("low_hp_at", "Warn at", c("3", "3 hearts", "4", "4 hearts", "5", "5 hearts", "6", "6 hearts"), "4"),
            Setting("low_hp_text", "LOW HP text", ON_OFF, "on"),
            Setting("low_hp_sound", "Heartbeat sound", ON_OFF, "on"),
        )),
        // Visual
        Tool("fullbright", "Fullbright", "See in the dark without torches or night vision.", Group.VISUAL,
            note = "Some servers don't allow it."),
        Tool("crosshair", "Custom crosshair", "Your own crosshair shape and colour.", Group.VISUAL, listOf(
            Setting("crosshair_style", "Shape", c("plus", "Plus", "dot", "Dot", "circle", "Circle", "cross", "Cross"), "plus"),
            Setting("crosshair_color", "Colour", c("white", "White", "aqua", "Aqua", "green", "Green", "red", "Red", "yellow", "Yellow", "pink", "Pink"), "white"),
        ), note = "It kicks a little when you attack, and a thin line under it shows when your next hit is ready."),
        Tool("outline", "Block outline", "Colour and thickness of the box around the block you look at.", Group.VISUAL, listOf(
            Setting("outline_color", "Colour", c("aqua", "Aqua", "white", "White", "blue", "Blue", "green", "Green", "red", "Red", "yellow", "Yellow"), "aqua"),
            Setting("outline_width", "Thickness", c("thin", "Thin", "normal", "Normal", "thick", "Thick"), "normal"),
        )),
        Tool("motion_blur", "Motion blur", "The picture smears softly while you turn the camera, like a real camera. Standing still stays sharp, and your hand stays sharp. It turns itself off while the game runs under 30 FPS, so slow phones keep their frames.", Group.VISUAL, listOf(
            Setting("motion_blur_strength", "Strength", c("low", "Low", "medium", "Medium", "high", "High"), "medium"),
        ), note = "Much lighter than it was. If the game still feels slow while you turn, turn it off."),
        Tool("low_fire", "Low fire", "The on-fire flames cover less of your screen.", Group.VISUAL),
        Tool("no_hurt_cam", "No hurt shake", "The screen doesn't tilt when you take damage.", Group.VISUAL),
        Tool("cape", "Fenix cape", "A cape that ripples as you run, jump and turn. Pick a Fenix design or your own picture.", Group.VISUAL, listOf(
            Setting("cape_style", "Design", c("mark", "Fenix", "custom", "Your picture"), "mark"),
            Setting("cape_physics", "Moves with you", ON_OFF, "on"),
        ), note = "Other Fenix players see your design when you share in Fenix mark. Your own picture never leaves your phone."),
        Tool("gloves", "Vampire gloves", "Dark leather gloves with red trim, a blood gem and small claws, wrapped in red mist with bats flying round you.", Group.VISUAL, listOf(
            Setting("gloves_aura", "Mist and bats", ON_OFF, "on"),
        ), note = "Free. Pick them in Cosmetics too."),
        Tool("kill_effect", "Kill animations", "What you kill plays a death animation, with a hit marker and kill pop on your screen. Only you see them.", Group.VISUAL, listOf(
            Setting("kill_effect_style", "Animation", c(
                "soar", "Rise away", "shatter", "Shatter", "spin", "Spin out", "launch", "Launch", "sink", "Sink",
                "burn", "Burn up", "freeze", "Freeze", "strike", "Lightning", "hearts", "Hearts", "classic", "Classic fall",
            ), "soar"),
            Setting("kill_hud", "On screen", c("all", "Marker + kill pop", "marker", "Hit marker", "off", "Nothing"), "all"),
        ), note = "Every animation is free. Picking one plays a preview in front of you."),
        Tool("hit_color", "Hit colour", "Players and mobs flash your colour instead of red when they get hurt. Only on your screen.", Group.VISUAL, listOf(
            Setting("hit_color_value", "Colour", c("aqua", "Aqua", "blue", "Blue", "green", "Green", "purple", "Purple", "pink", "Pink", "yellow", "Yellow", "white", "White", "black", "Black"), "aqua"),
        )),
        Tool("item_physics", "Item physics", "Dropped items lie flat on the ground at a random turn instead of floating and spinning, and tumble while they fall.", Group.VISUAL),
        Tool("sword_trail", "Sword trail", "A coloured slash follows your swing in first person.", Group.VISUAL, listOf(
            Setting("trail_color", "Colour", c("aqua", "Aqua", "white", "White", "red", "Red", "gold", "Gold", "purple", "Purple", "rainbow", "Rainbow"), "aqua"),
            Setting("trail_items", "When holding", c("weapons", "Swords, axes, tridents, maces", "all", "Anything"), "weapons"),
        )),
        Tool("hand_sway", "Hand sway", "Your hand and the item in it trail a little behind when you turn or look up and down, then settle.", Group.VISUAL, listOf(
            Setting("sway_amount", "Amount", c("subtle", "Subtle", "normal", "Normal", "strong", "Strong"), "normal"),
        )),
        Tool("aura", "Fenix Aura", "Soft coloured light circles around you. Following your combo, it starts aqua and warms up to gold and red as your combo grows; a kill sends out a burst.", Group.VISUAL, listOf(
            Setting("aura_color", "Colour", c("combo", "Follows your combo", "aqua", "Aqua", "purple", "Purple", "gold", "Gold", "pink", "Pink", "white", "White"), "combo"),
            Setting("aura_style", "Shape", c("ring", "Ring at your feet", "spiral", "Spiral", "sparkle", "Sparkles"), "ring"),
        ), note = "Only on your screen: other players don't see it."),
        Tool("music_hud", "Music reactive HUD", "Your HUD pulses to the beat of whatever is playing on your phone (Spotify, YouTube Music and others), with bars that move with the music.", Group.VISUAL, listOf(
            Setting("music_style", "Show", c("both", "Pulse + bars", "pulse", "Pulse only", "bars", "Bars only"), "both"),
            Setting("music_pulse", "Pulse", c("soft", "Soft", "strong", "Strong"), "soft"),
        ), note = "Needs permission to listen to the sound your phone plays. Only how loud it is reaches the game; nothing is recorded or saved.", movable = true),
        // Sky
        Tool("time_changer", "Time changer", "Pick the time of day you see. Only on your screen.", Group.SKY, listOf(
            Setting("time_of_day", "Time", c("sunrise", "Sunrise", "day", "Day", "sunset", "Sunset", "night", "Night"), "day"),
        )),
        Tool("clear_weather", "Weather changer", "Pick the weather you see: clear, rain or a thunderstorm. Only on your screen.", Group.SKY, listOf(
            Setting("weather_mode", "Weather", c("clear", "Clear", "rain", "Rain", "thunder", "Thunderstorm"), "clear"),
        )),
        // Utility
        Tool("zoom", "Zoom", "Adds a hold-to-zoom button on the screen.", Group.UTILITY, listOf(
            Setting("zoom_level", "Zoom", c("2", "2×", "3", "3×", "4", "4×", "6", "6×", "8", "8×", "10", "10×"), "4"),
        )),
        Tool("freelook", "Freelook", "Adds a hold button: look around your player without turning.", Group.UTILITY,
            note = "Some servers don't allow it."),
        Tool("waypoints", "Waypoints", "Mark places with a name, a colour and an icon: a beam of light you see from far away, and how far it is.", Group.UTILITY, listOf(
            Setting("wp_beam", "Beam of light", ON_OFF, "on"),
            Setting("wp_box", "Glow on the ground", ON_OFF, "on"),
            Setting("wp_arrows", "Arrow when off screen", ON_OFF, "on"),
            Setting("wp_arrive", "Message when you arrive", ON_OFF, "on"),
            Setting("wp_death", "Mark where you die", ON_OFF, "on"),
            Setting("wp_quick", "Quick button on screen", ON_OFF, "on"),
        )),
        Tool("badge", "Fenix mark", "A white star in front of your name tag (turn on Own nametag to see it).", Group.UTILITY, listOf(
            Setting("badge_share", "Show to other Fenix players", ON_OFF, "off"),
        ), note = "Sharing sends your player name, UUID, Fenix cape design (never your own picture) and whether you wear the vampire gloves to the Fenix player list, and checks the names of players near you. Off: nothing is sent.", defaultOn = true),
        Tool("emotes", "Emotes", "A button on the screen opens your emotes in a row over the game: wave, dance, cheer, clap, bow, sit, point, shrug, facepalm. Moving ends an emote.", Group.UTILITY,
            note = "Other Fenix players on the same server see your emotes when you share in Fenix mark.", defaultOn = true),
        Tool("title_screen", "Fenix main menu", "Your island from the app behind the game's main menu, with you standing on it.", Group.UTILITY,
            note = "Off: the game's own main menu. Changes show the next time the game starts.", defaultOn = true),
        Tool("arrival", "World entrance", "Coming into a world, the camera circles you once and then flies to your own eyes. Move or look around to skip it.", Group.UTILITY,
            note = "Once each time you join. It is off while Reduce motion is on in the app.", defaultOn = true),
        Tool("pause_menu", "Fenix pause menu", "Pause shows the Fenix panel: Client settings, Waypoints, Discord and the game's own buttons.", Group.UTILITY,
            note = "Off: the game's own pause menu.", defaultOn = true),
        Tool("toggle_sprint", "Toggle sprint", "Tap sprint once to keep running.", Group.UTILITY),
        Tool("chat_time", "Chat time", "Puts the time in front of each chat message.", Group.UTILITY),
        Tool("hide_scoreboard", "Hide scoreboard", "Hides the scoreboard on the right side.", Group.UTILITY),
        Tool("bigger_gui", "Bigger GUI", "Lets the hotbar, hearts and chat grow past Minecraft's usual size limit while you play, so they are easier to read on a phone. Menus keep their normal size, so nothing in them is cut off.", Group.UTILITY, listOf(
            Setting("gui_boost", "Extra size", c("1", "+1 step", "2", "+2 steps"), "1"),
        ), note = "How much bigger it can go depends on your screen and the Resolution setting."),
        Tool("own_name", "Own nametag", "Shows your name above your head in third person.", Group.UTILITY),
        Tool("shulker_preview", "Shulker Box Preview", "Point at a shulker box in your inventory or a chest to see what's inside: a 9 × 3 grid in the box's colour.", Group.UTILITY,
            note = "Works on boxes in menus, not on boxes placed in the world.", defaultOn = true),
        Tool("fight_replay", "Fight replay clip", "When you get a kill, the last few seconds of the fight are saved as a short video in your Gallery (Movies > Fenix).", Group.UTILITY, listOf(
            Setting("replay_length", "Length", c("5", "5 seconds", "8", "8 seconds", "12", "12 seconds"), "8"),
        ), note = "Only records while you fight, at a small size, so it uses little power. The video stays on your phone."),
        // Performance
        Tool("boost", "FPS Boost", "Lighter graphics. Draws a little less when the game gets slow or the memory is nearly full, and brings it back when there is room.", Group.PERFORMANCE, listOf(
            Setting("boost_target", "Keep at least", c("30", "30 FPS", "45", "45 FPS", "60", "60 FPS"), "45"),
            Setting("boost_crowd", "Many players", c("plain", "Far ones plain", "nearest", "Nearest 24", "off", "All in full"), "plain"),
            Setting("boost_far", "Animals and mobs far off", c("calm", "Move in fewer steps", "nearest", "Nearest 32 animals", "full", "All in full"), "calm"),
            Setting("boost_focus", "Draw the world in", c("100", "The whole screen", "80", "The middle 80%", "65", "The middle 65%", "50", "The middle 50%"), "100"),
            Setting("boost_picture", "Softer picture if needed", ON_OFF, "off"),
        ), note = "Your own settings come back when you turn it off. In a crowd, players further off lose their armour, items and names. Monsters are always drawn."),
        Tool("dynamic_fps", "Dynamic FPS", "Fewer frames in menus and while paused, to save battery and heat.", Group.PERFORMANCE),
        Tool("fps_cap", "FPS limit", "Caps frames per second so the phone stays cooler.", Group.PERFORMANCE, listOf(
            Setting("fps_cap_value", "Limit", c("30", "30", "45", "45", "60", "60", "90", "90", "120", "120"), "60"),
        )),
        Tool("particle_limit", "Fewer particles", "Less smoke, splashes and sparkles.", Group.PERFORMANCE, listOf(
            Setting("particle_level", "Amount", c("less", "Less", "minimal", "Minimal"), "less"),
        )),
    )

    private val TOOL_KEYS = TOOLS.map { it.key }.toSet()
    /** Not shown in the Client menu: the arm shape of your own offline-account skin (set on the Accounts page). */
    private val OWN_SKIN = listOf(Setting("own_skin_slim", "Arms", c("0", "Classic", "1", "Slim"), "0"))
    /**
     * Not shown in the Client menu: Shop items picked on the Cosmetics page. "wings" is written only
     * by the launcher's check that you own them (WingsGate); "wings_mist" is their aura: red mist dripping off them and bats circling them.
     */
    private fun slotChoices(s: WearSlot) = c(WearSlot.NONE, "Off", *s.items.flatMap { listOf(s.value(it), it) }.toTypedArray())
    private val SHOP_WEAR = listOf(
        Setting("wings", "Vampire wings", c("0", "Off", "1", "On"), "0"),
        Setting("wings_mist", "Mist and bats", ON_OFF, "on"),
        Setting(Wear.CAPE.configKey, "Shop cape", slotChoices(Wear.CAPE), WearSlot.NONE),
        Setting(Wear.AURA.configKey, "Aura", slotChoices(Wear.AURA), WearSlot.NONE),
    )
    private val SETTINGS = (TOOLS.flatMap { it.settings } + HUD_SETTINGS + OWN_SKIN + SHOP_WEAR).associateBy { it.key }
    val HUD_KEYS = TOOLS.filter { it.onHud }.map { it.key }
    private val PLACE = Regex("""^(0(\.\d{1,4})?|1(\.0{1,4})?),(0(\.\d{1,4})?|1(\.0{1,4})?),(\d(\.\d{1,4})?)$""")

    fun tool(key: String) = TOOLS.firstOrNull { it.key == key }

    fun file(gameDir: File) = File(gameDir, FILE)

    /** Every known value in the file (tools, settings, HUD places), without the token. */
    fun read(gameDir: File): Map<String, String> {
        val p = load(file(gameDir))
        val out = LinkedHashMap<String, String>()
        TOOLS.forEach { out[it.key] = if (p.getProperty(it.key, if (it.defaultOn) "1" else "0").trim() == "1") "1" else "0" }
        SETTINGS.values.forEach { s ->
            val v = p.getProperty(s.key, "").trim()
            out[s.key] = if (s.choices.any { it.value == v }) v else s.default
        }
        // Steady FPS was a tool of its own before it became part of FPS Boost
        if (p.getProperty("steady_fps", "").trim() == "1") { out["boost"] = "1"; p.getProperty("steady_target", "").trim().takeIf { valid("boost_target", it) }?.let { out["boost_target"] = it } }
        if (p.getProperty(BOOST_ONCE, "").trim() == "1") out[BOOST_ONCE] = "1"
        LOOK_KEYS.forEach { k -> p.getProperty(k, "").trim().takeIf { valid(k, it) }?.let { out[k] = it } }
        HUD_KEYS.forEach { k ->
            val v = p.getProperty("hud.$k", "").trim()
            if (valid("hud.$k", v)) out["hud.$k"] = v
        }
        return out
    }

    fun isOn(values: Map<String, String>, key: String) = values[key] == "1"

    fun token(gameDir: File): String = load(file(gameDir)).getProperty("token", "").trim()

    /** Before a launch: keep the player's choices, give this game a fresh token. Returns the token. */
    fun prepare(gameDir: File, random: SecureRandom = SecureRandom(), appVersion: String = ""): String {
        val token = ByteArray(16).also(random::nextBytes).joinToString("") { "%02x".format(it) }
        write(gameDir, read(gameDir), token)
        // the version the Fenix title screen shows under the logo
        if (APP_VERSION.matches(appVersion)) runCatching { File(gameDir, "config/aqualis-version.txt").writeText(appVersion) }
        return token
    }

    private val APP_VERSION = Regex("""^[0-9]{1,3}(\.[0-9]{1,3}){1,3}$""")

    private val LOOK_KEYS = listOf("ui_mode", "ui_accent", "ui_still")
    private val HEX6 = Regex("^[0-9A-Fa-f]{6}$")

    /** The app's look for the game's glass screens: dark or light, the accent as RRGGBB, and whether things should keep [still]. */
    fun look(light: Boolean, accentRgb: Int, still: Boolean = false): Map<String, String> =
        mapOf("ui_mode" to if (light) "light" else "dark", "ui_accent" to "%06X".format(accentRgb and 0xFFFFFF), "ui_still" to if (still) "1" else "0")

    /** Saves [look] so the game's glass screens match the app. */
    fun saveLook(gameDir: File, light: Boolean, accentRgb: Int, still: Boolean = false) {
        write(gameDir, read(gameDir) + look(light, accentRgb, still), token(gameDir))
    }

    /** Is this a value the mod will accept for this key? */
    fun valid(key: String, value: String): Boolean = when {
        key in TOOL_KEYS -> value == "0" || value == "1"
        key in SETTINGS -> SETTINGS.getValue(key).choices.any { it.value == value }
        key == "ui_mode" -> value == "dark" || value == "light"
        key == "ui_accent" -> HEX6.matches(value)
        key == BOOST_ONCE || key == "ui_still" -> value == "0" || value == "1"
        key.startsWith("hud.") -> key.removePrefix("hud.") in HUD_KEYS && PLACE.matches(value) &&
            value.split(',')[2].toFloat() in 0.5f..3f
        else -> false
    }

    /** Saves one value (for the next launch too). Unknown keys and bad values are ignored. Returns whether it was saved. */
    fun save(gameDir: File, key: String, value: String): Boolean {
        if (!valid(key, value)) return false
        write(gameDir, read(gameDir) + (key to value), token(gameDir))
        return true
    }

    /** Saves many values at once; unknown keys and bad values are left out. */
    fun saveAll(gameDir: File, values: Map<String, String>) = write(gameDir, read(gameDir) + values.filter { valid(it.key, it.value) }, token(gameDir))

    fun save(gameDir: File, key: String, on: Boolean) = save(gameDir, key, if (on) "1" else "0")

    /** Fenix turned FPS Boost on by itself here before. */
    private const val BOOST_ONCE = "boost_once"

    /** Turns FPS Boost on, the first time only; what the player picks after that stays. Returns whether it did. */
    fun boostOnce(gameDir: File): Boolean {
        val now = read(gameDir)
        if (now[BOOST_ONCE] == "1") return false
        write(gameDir, now + mapOf("boost" to "1", BOOST_ONCE to "1"), token(gameDir))
        return true
    }

    /** Forgets every HUD place, so the tools stack in the top-left corner again. */
    fun resetPlaces(gameDir: File) {
        write(gameDir, read(gameDir).filterKeys { !it.startsWith("hud.") }, token(gameDir))
    }

    fun place(x: Float, y: Float, scale: Float): String =
        String.format(Locale.US, "%.4f,%.4f,%.2f", x.coerceIn(0f, 1f), y.coerceIn(0f, 1f), scale.coerceIn(0.5f, 3f))

    fun setMessage(token: String, key: String, value: String) = "$token set $key $value"
    fun setMessage(token: String, key: String, on: Boolean) = setMessage(token, key, if (on) "1" else "0")
    fun zoomMessage(token: String, held: Boolean) = "$token zoom ${if (held) 1 else 0}"
    fun freelookMessage(token: String, held: Boolean) = "$token freelook ${if (held) 1 else 0}"
    fun editMessage(token: String, editing: Boolean) = "$token edit ${if (editing) 1 else 0}"

    /** A HUD tool's box as the mod drew it, in fractions of the screen. */
    data class Box(val key: String, val x: Float, val y: Float, val w: Float, val h: Float, val scale: Float)

    /** Reads the mod's "hud fps,x,y,w,h,s coords,…" report. Bad parts are skipped. */
    fun parseBoxes(packet: String): List<Box>? {
        val parts = packet.trim().split(' ')
        if (parts.firstOrNull() != "hud") return null
        return parts.drop(1).mapNotNull { p ->
            val f = p.split(',')
            if (f.size != 6 || f[0] !in HUD_KEYS) return@mapNotNull null
            val n = f.drop(1).map { it.toFloatOrNull() ?: return@mapNotNull null }
            if (n.any { it.isNaN() || it < 0f || it > 3f }) return@mapNotNull null
            Box(f[0], n[0], n[1], n[2], n[3], n[4])
        }
    }

    /** What the mod's pause menu may ask the launcher to open. */
    val UI_ACTIONS = setOf("menu", "waypoints", "discord")

    /**
     * Reads the mod's "ui <token> <action>". Returns the action, or null when the token is wrong
     * (another app on the phone can't make us open anything) or the action is unknown.
     */
    fun parseUi(packet: String, token: String): String? {
        val w = packet.trim().split(' ')
        if (w.size != 3 || w[0] != "ui" || token.length < 16) return null
        if (!java.security.MessageDigest.isEqual(w[1].toByteArray(), token.toByteArray())) return null
        return w[2].takeIf { it in UI_ACTIONS }
    }

    /** Reads the mod's "pic <token> <steps>": how many steps softer FPS Boost wants the picture; null when it isn't that or the token is wrong. */
    fun parsePicture(packet: String, token: String): Int? {
        val w = packet.trim().split(' ')
        if (w.size != 3 || w[0] != "pic" || token.length < 16 || !java.security.MessageDigest.isEqual(w[1].toByteArray(), token.toByteArray())) return null
        return w[2].toIntOrNull()?.takeIf { it in 0..com.xenoorigin.xenion.shared.BoostSteps.MAX_COARSE }
    }

    /** Fire and forget; call off the main thread. */
    fun send(message: String) {
        runCatching {
            DatagramSocket().use { s ->
                val b = message.toByteArray(Charsets.US_ASCII)
                s.send(DatagramPacket(b, b.size, InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)), PORT))
            }
        }
    }

    private fun write(gameDir: File, values: Map<String, String>, token: String) {
        val f = file(gameDir)
        f.parentFile?.mkdirs()
        val text = buildString {
            append("# Fenix Client: written by the launcher\n")
            values.forEach { (k, v) -> if (valid(k, v)) append(k).append('=').append(v).append('\n') }
            if (token.isNotEmpty()) append("token=").append(token).append('\n')
        }
        val tmp = File(f.parentFile, f.name + ".part")
        tmp.writeText(text)
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }

    private fun load(f: File): Properties = Properties().apply {
        if (f.isFile) runCatching { f.reader().use { load(it) } }
    }
}
