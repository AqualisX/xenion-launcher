package com.xenoorigin.xenion.ui

import org.json.JSONObject

/**
 * The settings that can travel inside an exported game (.minecraft/aqualis-settings/):
 *  - controls/layout.json + controls/style.json: the on-screen button layout and button look
 *  - client/…: Fenix Client tool settings, HUD places and waypoints
 *  - launcher.json: the launcher's own settings, only the ones in [portable]
 * Never: accounts, coins, player ids or anything else stored next to them.
 */
object SettingsBundle {
    enum class Part { CONTROLS, CLIENT, LAUNCHER }

    const val FOLDER = "aqualis-settings"
    const val LAYOUT = "controls/layout.json"
    const val STYLE = "controls/style.json"
    const val LAUNCHER = "launcher.json"
    /** Fenix Client files in a game's config folder, and their place in the bundle. */
    val CLIENT_FILES = listOf("aqualis-client.properties", "aqualis-waypoints.txt")
    private const val MAX_FILE = 2 shl 20

    /** Every setting that can leave this phone. */
    val portable: List<Setting> by lazy { Setting.all + Setting.HomeStand }
    /** Those that only make sense on the phone they were made on. */
    val PHONE_ONLY: List<Setting> by lazy { listOf(Setting.Renderer, Setting.Vulkan263, Setting.ResolutionScale, Setting.FullScreen, Setting.LowMemory, Setting.JavaMemory, Setting.UiSize) }

    private val allowed: Set<String> get() = (CLIENT_FILES.map { "client/$it" } + LAYOUT + STYLE + LAUNCHER).toSet()

    fun parts(files: Map<String, ByteArray>): Set<Part> = buildSet {
        if (files.containsKey(LAYOUT) || files.containsKey(STYLE)) add(Part.CONTROLS)
        if (files.keys.any { it.startsWith("client/") }) add(Part.CLIENT)
        if (files.containsKey(LAUNCHER)) add(Part.LAUNCHER)
    }

    /** The bundle files in an imported game's aqualis-settings folder; unknown or huge files are left out. */
    fun read(root: ImportSource): Map<String, ByteArray> {
        val dir = root.child(FOLDER) ?: return emptyMap()
        val out = linkedMapOf<String, ByteArray>()
        fun walk(s: ImportSource, prefix: String) {
            for (c in s.children()) {
                val path = prefix + c.name
                if (c.isDir) { if (prefix.count { it == '/' } < 2) walk(c, "$path/") }
                else if (path in allowed) runCatching {
                    c.open().use { i -> i.readNBytes(MAX_FILE + 1) }.takeIf { it.size <= MAX_FILE }?.let { out[path] = it }
                }
            }
        }
        walk(dir, "")
        return out
    }

    fun launcherJson(values: Map<String, String>): String {
        val o = JSONObject()
        for (s in portable) values[s.key]?.takeIf { valid(s, it) }?.let { o.put(s.key, it) }
        return o.toString(2)
    }

    /** Launcher settings from [json]: only keys of [portable], and only values that setting accepts. */
    fun parseLauncher(json: String): Map<String, String> {
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return emptyMap()
        val out = linkedMapOf<String, String>()
        for (s in portable) {
            val v = o.opt(s.key)?.toString() ?: continue
            if (valid(s, v)) out[s.key] = v
        }
        return out
    }

    internal fun valid(s: Setting, v: String): Boolean = when (s) {
        is Setting.Toggle -> v == "true" || v == "false"
        is Setting.Slider -> v.toIntOrNull()?.let { it in s.min..s.max } == true
        is Setting.Choice -> v in s.options
    }
}
