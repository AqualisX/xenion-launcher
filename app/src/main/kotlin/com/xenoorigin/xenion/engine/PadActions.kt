package com.xenoorigin.xenion.engine

/**
 * What a button on the game's screen does: [keys] go down together (key numbers as the game counts them,
 * below zero = the engine's own: mouse buttons, keyboard…). [hold]: stays down until it is tapped again.
 * [menus]: also there while a menu of the game is open. [from]: the mod it belongs to.
 */
data class PadAction(val name: String, val icon: String?, val keys: List<Int>, val hold: Boolean = false, val menus: Boolean = false, val bind: String? = null, val from: String? = null)

/** Everything a new button can do, in plain words. No Android in here, so it can be tested. */
object PadActions {
    class Group(val name: String, val icon: String, val actions: List<PadAction>)

    private const val CTRL = 341
    private val FIXED = listOf(
        Group("Basics", "fight", listOf(
            PadAction("Attack", "attack", listOf(-3)), PadAction("Use", "use", listOf(-4)),
            PadAction("Jump", "jump", listOf(32), bind = "key.jump"), PadAction("Sneak", "sneak", listOf(340), hold = true, bind = "key.sneak"),
            PadAction("Sprint", "toggle_sprint", listOf(CTRL), hold = true, bind = "key.sprint"), PadAction("Pick block", "pick", listOf(-6)),
            PadAction("Drop", "drop", listOf(81), bind = "key.drop"), PadAction("Drop all", "drop", listOf(CTRL, 81)),
            PadAction("Swap hands", "swap", listOf(70), bind = "key.swapOffhand"),
            PadAction("Forward", "up", listOf(87), bind = "key.forward"), PadAction("Back", "down", listOf(83), bind = "key.back"),
            PadAction("Left", "back", listOf(65), bind = "key.left"), PadAction("Right", "next", listOf(68), bind = "key.right"),
        )),
        Group("Screens", "screen", listOf(
            PadAction("Inventory", "bag", listOf(69), menus = true, bind = "key.inventory"), PadAction("Chat", "chat", listOf(84), bind = "key.chat"),
            PadAction("Command", "command", listOf(47), bind = "key.command"), PadAction("Players", "players", listOf(258), bind = "key.playerlist"),
            PadAction("Pause", "pause_menu", listOf(256), menus = true), PadAction("Achievements", "trophy", listOf(76), bind = "key.advancements"),
            PadAction("Keyboard", "keystrokes", listOf(-1), menus = true), PadAction("Mouse pointer", "pointer", listOf(-5), menus = true),
            PadAction("Hide buttons", "hide_scoreboard", listOf(-2), menus = true),
        )),
        Group("Hotbar", "hotbar", (1..9).map { PadAction("Slot $it", null, listOf(48 + it), bind = "key.hotbar.$it") } +
            // the engine turns the wheel the other way round from what it calls them
            listOf(PadAction("Slot before", "back", listOf(-8)), PadAction("Next slot", "next", listOf(-7)))),
        Group("View", "view", listOf(
            PadAction("Camera", "view", listOf(294), bind = "key.togglePerspective"), PadAction("Screenshot", "camera", listOf(291), bind = "key.screenshot"),
            PadAction("Hide HUD", "hide_hud", listOf(290), bind = "key.toggleGui"), PadAction("Debug", "debug", listOf(292)),
        )),
    )

    /** The game's own keys: everything else in its settings came with a mod. */
    private val GAME = setOf(
        "attack", "use", "forward", "left", "back", "right", "jump", "sneak", "sprint", "drop", "inventory", "chat", "playerlist", "pickItem", "command", "friends",
        "socialInteractions", "toggleGui", "toggleSpectatorShaderEffects", "screenshot", "togglePerspective", "smoothCamera", "fullscreen", "spectatorOutlines",
        "spectatorHotbar", "swapOffhand", "saveToolbarActivator", "loadToolbarActivator", "advancements", "quickActions", "otherPlayers", "repeatRecipeOrTrade",
    )

    /** What each key in the game's settings (options.txt) is set to, as its name and a key number. Ones with no key are left out. */
    fun binds(options: String): Map<String, Int> = buildMap {
        options.lineSequence().forEach { l ->
            if (!l.startsWith("key_")) return@forEach
            val cut = l.lastIndexOf(':'); if (cut < 5) return@forEach
            code(l.substring(cut + 1).trim())?.let { put(l.substring(4, cut), it) }
        }
    }

    /** The list to choose from, with the keys the player set in the game, and one more group for the keys of their mods. */
    fun groups(binds: Map<String, Int> = emptyMap()): List<Group> {
        val known = FIXED.map { g -> Group(g.name, g.icon, g.actions.map { a -> a.bind?.let { binds[it] }?.let { a.copy(keys = listOf(it)) } ?: a }) }
        val mods = binds.filterKeys { k -> k.startsWith("key.debug.").not() && !k.startsWith("key.hotbar.") && k.removePrefix("key.") !in GAME }
            .map { (k, code) -> words(k).let { (from, name) -> PadAction(name, null, listOf(code), menus = true, from = from) } }
            .sortedWith(compareBy({ it.from ?: "" }, { it.name }))
        return if (mods.isEmpty()) known else known + Group("Your mods", "mods", mods)
    }

    /** "key.xaero.open_map" = Open map, from Xaero. */
    private fun words(key: String): Pair<String?, String> {
        fun plain(s: String) = s.replace(Regex("([a-z])([A-Z])"), "$1 $2").replace('_', ' ').replace('-', ' ').trim().lowercase().replaceFirstChar { it.uppercase() }
        val p = key.split('.').filter { it.isNotBlank() && it.lowercase() !in SKIP }
        return if (p.size < 2) null to plain(p.lastOrNull() ?: key) else plain(p.first()) to plain(p.last())
    }
    private val SKIP = setOf("key", "keys", "keybind", "keybinds", "keybinding", "keybindings", "desc", "name", "hotkey")

    // ---------------------------------------------------------------- the keys themselves
    private val NAMED = linkedMapOf(
        "space" to 32, "apostrophe" to 39, "comma" to 44, "minus" to 45, "period" to 46, "slash" to 47, "semicolon" to 59, "equal" to 61, "left.bracket" to 91,
        "backslash" to 92, "right.bracket" to 93, "grave.accent" to 96, "escape" to 256, "enter" to 257, "tab" to 258, "backspace" to 259, "insert" to 260, "delete" to 261,
        "right" to 262, "left" to 263, "down" to 264, "up" to 265, "page.up" to 266, "page.down" to 267, "home" to 268, "end" to 269, "caps.lock" to 280, "scroll.lock" to 281,
        "num.lock" to 282, "print.screen" to 283, "pause" to 284, "left.shift" to 340, "left.control" to 341, "left.alt" to 342, "left.win" to 343, "right.shift" to 344,
        "right.control" to 345, "right.alt" to 346, "right.win" to 347, "menu" to 348,
        "keypad.decimal" to 330, "keypad.divide" to 331, "keypad.multiply" to 332, "keypad.subtract" to 333, "keypad.add" to 334, "keypad.enter" to 335, "keypad.equal" to 336,
    )
    private val LABELS = mapOf(
        39 to "'", 44 to ",", 45 to "-", 46 to ".", 47 to "/", 59 to ";", 61 to "=", 91 to "[", 92 to "\\", 93 to "]", 96 to "`", 256 to "Esc", 341 to "Ctrl", 340 to "Shift", 342 to "Alt",
        345 to "Right ctrl", 344 to "Right shift", 346 to "Right alt", 262 to "→", 263 to "←", 264 to "↓", 265 to "↑",
        -1 to "Keyboard", -2 to "Hide buttons", -3 to "Left click", -4 to "Right click", -5 to "Mouse pointer", -6 to "Middle click", -7 to "Scroll down", -8 to "Scroll up", -9 to "Menu", -10 to "Mouse 4", -11 to "Mouse 5",
    )

    /** "key.keyboard.f5" or "key.mouse.left" as a number; null when there is none or we don't know it. */
    fun code(name: String): Int? = when {
        name.startsWith("key.mouse.") -> when (name.removePrefix("key.mouse.")) { "left" -> -3; "right" -> -4; "middle" -> -6; "4" -> -10; "5" -> -11; else -> null }
        name.startsWith("key.keyboard.") -> name.removePrefix("key.keyboard.").let { k ->
            when {
                k.length == 1 && k[0] in 'a'..'z' -> k[0].code - 32
                k.length == 1 && k[0] in '0'..'9' -> k[0].code
                k.matches(Regex("f([1-9]|1[0-9]|2[0-5])")) -> 289 + k.drop(1).toInt()
                k.matches(Regex("keypad\\.[0-9]")) -> 320 + k.last().digitToInt()
                else -> NAMED[k]
            }
        }
        else -> null
    }

    /** What is written on a key: "G", "F5", "Ctrl". */
    fun keyName(code: Int): String = LABELS[code] ?: when (code) {
        in 48..57, in 65..90 -> code.toChar().toString()
        in 290..314 -> "F${code - 289}"
        in 320..329 -> "Num ${code - 320}"
        else -> NAMED.entries.firstOrNull { it.value == code }?.key?.replace('.', ' ')?.replaceFirstChar { it.uppercase() } ?: "Key $code"
    }

    fun keysName(keys: List<Int>) = keys.filter { it != 0 }.joinToString(" + ") { keyName(it) }

    /** The keys of a keyboard, row by row, for picking any of them. */
    val BOARD: List<List<Int>> = listOf(
        listOf(256) + (290..301),
        listOf(96) + (49..57) + 48 + listOf(45, 61),
        listOf(258) + "QWERTYUIOP".map { it.code } + listOf(91, 93),
        listOf(341) + "ASDFGHJKL".map { it.code } + listOf(59, 39, 257),
        listOf(340) + "ZXCVBNM".map { it.code } + listOf(44, 46, 47, 265),
        listOf(342, 32, 263, 264, 262),
    )
    /** As many keys as one button can press at once. */
    const val MOST = 4
}
