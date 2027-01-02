package com.xenoorigin.xenion.ui

import java.io.File

/** ที่เก็บค่าแบบ key/value (ในแอปคือ SharedPreferences; ในเทสต์คือ Map) */
interface KeyValue {
    fun get(key: String): String?
    fun put(key: String, value: String)
}

enum class Tab2 { APPEARANCE, GAME, GRAPHICS, TOUCH, JAVA }

/** รายการตั้งค่าทั้งหมด: ชนิด, ค่าเริ่มต้น, ช่วงค่า, และมีผลแล้วหรือรอเครื่องยนต์เกม */
sealed class Setting(val key: String, val tab: Tab2, val title: String, val help: String, val live: Boolean) {
    class Toggle(key: String, tab: Tab2, title: String, help: String, val default: Boolean, live: Boolean = true) : Setting(key, tab, title, help, live)
    class Slider(key: String, tab: Tab2, title: String, help: String, val min: Int, val max: Int, val default: Int, val unit: String, val step: Int = 1, live: Boolean = true) : Setting(key, tab, title, help, live)
    class Choice(key: String, tab: Tab2, title: String, help: String, val options: List<String>, val defaultChoice: String, live: Boolean = true) : Setting(key, tab, title, help, live)

    companion object {
        /** Picked in Cosmetics (not listed in Settings). */
        val HomeStand = Choice("home_stand", Tab2.APPEARANCE, "Stand", "How your player stands on Home.", listOf("Stand 1", "Stand 2", "Stand 3", "Stand 4", "Random"), "Stand 1")
        val ReduceMotion = Toggle("reduce_motion", Tab2.APPEARANCE, "Reduce motion", "Holds the world, your player and the camera still.", false)
        val PlayerGlow = Toggle("player_glow", Tab2.APPEARANCE, "Player glow", "An outline round your player in your highlight colour.", true)
        val UiSize = Choice("ui_size", Tab2.APPEARANCE, "Interface size", "Auto fits your screen.", listOf("Auto", "Small", "Normal", "Large", "Huge"), "Auto")
        val ButtonSounds = Toggle("btn_sfx", Tab2.APPEARANCE, "Button sounds", "", false)
        val ButtonParticles = Toggle("btn_particles", Tab2.APPEARANCE, "Button particles", "", false)
        val GlassStyle = Choice("glass_style", Tab2.APPEARANCE, "Glass", "Liquid bends the world at its edge. Solid is the lightest on your phone.", GlassKind.entries.map { it.label }, GlassKind.LIQUID.label)
        val BlurStrength = Slider("glass_blur", Tab2.APPEARANCE, "Glass blur", "How soft the world looks through the glass.", 0, 40, 14, "dp", 2)
        val GlassTint = Slider("glass_tint", Tab2.APPEARANCE, "Glass colour", "Higher is darker and easier to read.", 20, 95, 62, "%", 3)
        val Corners = Choice("corners", Tab2.APPEARANCE, "Corners", "", CornerKind.entries.map { it.label }, CornerKind.SOFT.label)
        val ButtonLook = Choice("btn_style", Tab2.APPEARANCE, "Buttons", "", ButtonKind.entries.map { it.label }, ButtonKind.FILLED.label)
        val FontSet = Choice("font_set", Tab2.APPEARANCE, "Font", "", FontKind.entries.map { it.label }, FontKind.FENIX.label)
        val TabsPlace = Choice("nav_place", Tab2.APPEARANCE, "Tabs", "Where the tabs sit.", NavPlace.entries.map { it.label }, NavPlace.TOP.label)
        val WorldPlace = Choice("world_place", Tab2.APPEARANCE, "World", "", com.xenoorigin.xenion.ui.world.Island.entries.map { it.label }, com.xenoorigin.xenion.ui.world.Island.CHERRY.label)
        val WorldTime = Choice("world_time", Tab2.APPEARANCE, "Time of day", "Auto follows light and dark mode.", com.xenoorigin.xenion.ui.world.Sky.entries.map { it.label }, com.xenoorigin.xenion.ui.world.Sky.AUTO.label)
        val WorldBlocks = Choice("world_blocks", Tab2.APPEARANCE, "Blocks", "Game uses the pictures from the Minecraft on this phone.", listOf("Smooth", "Game"), "Smooth")
        val SimpleWorld = Toggle("world_simple", Tab2.APPEARANCE, "Simple world", "No drifting leaves or glow. Lighter on your phone.", false)
        val PanelSide = Choice("panel_side", Tab2.APPEARANCE, "Panels", "Which side pages and Play open on.", listOf("Right", "Left"), "Right")
        val PanelWidth = Slider("panel_width", Tab2.APPEARANCE, "Page width", "", 46, 76, 58, "%", 2)
        val ShowCoins = Toggle("show_coins", Tab2.APPEARANCE, "Coins in the bar", "", true)
        val AccentColor = Choice("accent", Tab2.APPEARANCE, "Highlight", "Buttons, tabs and highlights.", com.xenoorigin.xenion.ui.Accent.entries.map { it.label }, com.xenoorigin.xenion.ui.Accent.AQUALIS.label)
        val UiMode = Choice("ui_mode", Tab2.APPEARANCE, "Mode", "In the app and in the game.", listOf("Dark", "Light"), "Dark")
        val AppTheme = Choice("theme", Tab2.APPEARANCE, "Theme", "", XTheme.entries.map { it.label }, XTheme.FENIX.label)
        val AutoUpdate = Toggle("auto_update", Tab2.GAME, "Check for updates on launch", "Look for a new Fenix build each time the app opens.", true)
        val KeepOpen = Toggle("keep_open", Tab2.GAME, "Run in the background", "Fenix Client stays open while you play or use another app, so downloads keep going. Uses more RAM.", false)
        val Renderer = Choice("renderer", Tab2.GRAPHICS, "Renderer", "How Minecraft's graphics run on your phone. Auto uses MobileGlues, the fastest for most phones. Zink (Vulkan) can help when the game shows black or broken pictures; if your phone can't run it, Auto is used.", listOf("Auto", "MobileGlues", "Zink (Vulkan)"), "Auto", live = false)
        val ResolutionScale = Slider("res_scale", Tab2.GRAPHICS, "Resolution", "Lower renders faster and runs cooler.", 25, 100, 75, "%", 5, live = false)
        val FullScreen = Toggle("full_screen", Tab2.GRAPHICS, "Use the whole screen", "Draw the game next to the camera hole too, so there is no black bar on one side. Turn off if part of the game hides behind the camera.", true, live = false)
        /** Minecraft 26 and newer; see VulkanTrial. */
        val Vulkan263 = Toggle("vulkan_263", Tab2.GRAPHICS, "Vulkan", "Minecraft 26.3 and newer. Often faster on newer phones. If the game can't start with it, it goes back to OpenGL.", false, live = false)
        val FpsLimit = Choice("fps", Tab2.GRAPHICS, "Frame rate limit", "Cap the frame rate to save battery and heat.", listOf("30", "60", "Unlimited"), "60", live = false)
        val ButtonSize = Slider("btn_size", Tab2.TOUCH, "Button size", "Size of the on-screen game buttons.", 50, 200, 100, "%", 5, live = false)
        val ButtonOpacity = Slider("btn_alpha", Tab2.TOUCH, "Button opacity", "How see-through the game buttons are.", 10, 100, 60, "%", 5, live = false)
        val LookSensitivity = Slider("look", Tab2.TOUCH, "Look sensitivity", "How fast the camera turns when you drag.", 25, 300, 100, "%", 5, live = false)
        val Vibrate = Toggle("vibrate", Tab2.TOUCH, "Vibrate on press", "A short buzz when you press a game button.", true, live = false)
        val LowMemory = Toggle("low_memory", Tab2.JAVA, "Low memory mode", "For phones with little RAM or a slower chip: Minecraft gets at most 1 GB and render distance, shadows and clouds go down, so the game and your music keep running.", false, live = false)
        val JavaMemory = Slider("java_mb", Tab2.JAVA, "Memory for Minecraft", "RAM given to Java. Too much can get the app closed by Android.", 512, 4096, 1024, "MB", 64, live = false)

        /** เวอร์ชันข้อตกลงที่ผู้ใช้ยอมรับแล้ว (0 = ยังไม่เคย) — ไม่แสดงในหน้า Settings */
        /** The update build the player put off with Later (0 = none) — not shown in Settings */
        val UpdateLater = Slider("update_later", Tab2.GAME, "Update later", "", 0, 1_000_000, 0, "", 1, live = false)

        /** DeviceProfile.VERSION the phone was tuned for (0 = not yet) — not shown in Settings */
        val PerfTuned = Slider("perf_tuned", Tab2.GAME, "Tuned for phone", "", 0, 99, 0, "", 1, live = false)

        /** Modrinth.FPS_PACK_VERSION added by itself, from when one note stood for all versions (now see FpsPack) — not shown in Settings */
        val FpsPackAdded = Slider("fps_pack_added", Tab2.GAME, "FPS pack added", "", 0, 99, 0, "", 1, live = false)

        val AcceptedTerms = Slider("terms_accepted", Tab2.GAME, "Accepted terms", "", 0, 99, 0, "", 1, live = false)

        val all: List<Setting> by lazy {
            // Only settings that really change something. FpsLimit, ButtonSize, ButtonOpacity, LookSensitivity
            // and Vibrate are not wired to the game yet, so they stay hidden (saved values are kept).
            listOf(AppTheme, AccentColor, UiMode, GlassStyle, BlurStrength, GlassTint, Corners, ButtonLook, FontSet, TabsPlace, PanelSide, PanelWidth, UiSize, WorldPlace, WorldTime, WorldBlocks, SimpleWorld, ShowCoins, PlayerGlow, ReduceMotion, ButtonSounds, ButtonParticles, AutoUpdate, KeepOpen, Renderer, Vulkan263, ResolutionScale, FullScreen,
                LowMemory, JavaMemory)
        }

        /**
         * How big everything is. Auto gives every screen the same room: as much as one 420 dp high and 800 dp wide
         * has, so a low phone shows as much as a tall one and a tablet isn't all empty space. It never goes so
         * small that a button is hard to hit.
         */
        fun uiScale(choice: String, screenWidthDp: Int, screenHeightDp: Int): Float = when (choice) {
            "Small" -> 0.85f
            "Normal" -> 1f
            "Large" -> 1.15f
            "Huge" -> 1.3f
            else -> minOf(screenHeightDp / 420f, screenWidthDp / 800f).coerceIn(0.84f, 1.5f)
        }

        /** ช่วงหน่วยความจำ Java ตามแรมเครื่อง: 512 MB ถึงครึ่งหนึ่งของแรม (ไม่เกิน 4096) */
        fun javaMemoryRange(totalRamMb: Long): IntRange = 512..maxOf(512, minOf(4096L, totalRamMb / 2).toInt())
    }
}

class Settings(private val kv: KeyValue) {
    fun bool(s: Setting.Toggle) = kv.get(s.key)?.toBooleanStrictOrNull() ?: s.default
    fun int(s: Setting.Slider) = kv.get(s.key)?.toIntOrNull()?.coerceIn(s.min, s.max) ?: s.default
    fun choice(s: Setting.Choice) = kv.get(s.key)?.takeIf { it in s.options } ?: s.defaultChoice
    /** True when the player (or a first-start tune) has stored a value for this setting. */
    fun has(s: Setting) = kv.get(s.key) != null
    fun set(s: Setting.Toggle, v: Boolean) = kv.put(s.key, v.toString())
    fun set(s: Setting.Slider, v: Int) = kv.put(s.key, v.coerceIn(s.min, s.max).toString())
    fun set(s: Setting.Choice, v: String) { if (v in s.options) kv.put(s.key, v) }
}

/** รายชื่อเวอร์ชันจาก Rust core ("id\ttype" ต่อบรรทัด หรือ "ERR:…") */
class VersionList(val releases: List<String>, val snapshots: List<String>, val error: String?) {
    companion object {
        fun parse(text: String): VersionList {
            if (text.startsWith("ERR:")) return VersionList(emptyList(), emptyList(), text.removePrefix("ERR:"))
            val rows = text.lines().mapNotNull { l -> l.split('\t').takeIf { it.size == 2 } }
            return VersionList(rows.filter { it[1] == "release" }.map { it[0] }, rows.filter { it[1] == "snapshot" }.map { it[0] }, null)
        }
    }
}

/** เวอร์ชันที่ติดตั้งครบ = มีเครื่องหมาย .xenion-ok (บอกรุ่น Java) และ Java รุ่นนั้นติดตั้งแล้ว */
object InstalledVersions {
    private val SAFE = Regex("""^[A-Za-z0-9._+-]+$""")

    /** gameDir = โฟลเดอร์ .minecraft ที่เครื่องยนต์อ่าน */
    private fun marker(gameDir: File, id: String) = File(gameDir, "versions/$id/.xenion-ok")

    fun markInstalled(gameDir: File, id: String, javaMajor: Int): Boolean {
        if (!SAFE.matches(id) || id == "." || id == "..") return false
        val m = marker(gameDir, id); m.parentFile?.mkdirs(); m.writeText(javaMajor.toString()); return true
    }

    fun javaFor(gameDir: File, id: String): Int? = if (SAFE.matches(id)) read(marker(gameDir, id))?.trim()?.toIntOrNull() else null

    /** What a file says, or null when it isn't there (it may be deleted between looking and reading). */
    private fun read(f: File): String? = runCatching { f.takeIf { it.isFile }?.readText() }.getOrNull()

    fun isInstalled(gameDir: File, id: String, javaOk: (Int) -> Boolean): Boolean {
        val j = javaFor(gameDir, id) ?: return false
        // เครื่องยนต์เปิดเกมจาก versions/<id>/<id>.json จึงต้องมีไฟล์นี้ด้วย
        val json = File(gameDir, "versions/$id/$id.json")
        if (!json.isFile || !javaOk(j)) return false
        // เวอร์ชันม็อด (Fabric) สืบทอดจากเวอร์ชัน vanilla: ตัวแม่ต้องติดตั้งอยู่ด้วย
        val parent = parentOf(read(json) ?: return false) ?: return true
        return parent != id && isInstalled(gameDir, parent, javaOk)
    }

    /**
     * เครื่องยนต์ใส่ versions/<id>/<id>.jar ลง classpath เสมอ แม้เวอร์ชัน Fabric ไม่มีเกมของตัวเอง
     * จึงคัดลอก jar ของเวอร์ชันแม่มาไว้ (แบบเดียวกับที่ PojavLauncher/Amethyst ทำ) คืน false ถ้าทำไม่ได้
     */
    fun ensureClientJar(gameDir: File, id: String): Boolean {
        if (!SAFE.matches(id)) return false
        val target = File(gameDir, "versions/$id/$id.jar")
        if (target.isFile) return true
        val parent = parentOf(read(File(gameDir, "versions/$id/$id.json")) ?: return false)?.takeIf { SAFE.matches(it) && it != id } ?: return false
        val source = File(gameDir, "versions/$parent/$parent.jar").takeIf { it.isFile } ?: return false
        val tmp = File(target.parentFile, "$id.jar.part")
        return runCatching { source.copyTo(tmp, overwrite = true); tmp.renameTo(target) }.getOrDefault(false).also { if (!it) tmp.delete() }
    }

    private val INHERITS = Regex(""""inheritsFrom"\s*:\s*"([^"]+)"""")
    fun parentOf(json: String): String? = INHERITS.find(json)?.groupValues?.get(1)

    /** เวอร์ชัน Fabric ที่ติดตั้งไว้ให้ vanilla `id` (ตัวใหม่สุดตามชื่อ) หรือ null */
    fun fabricFor(gameDir: File, id: String, javaOk: (Int) -> Boolean): String? =
        list(gameDir, javaOk).filter { VersionLabel.isFabric(it) && VersionLabel.gameVersion(it) == id }.maxOrNull()

    fun list(gameDir: File, javaOk: (Int) -> Boolean): List<String> =
        File(gameDir, "versions").listFiles()?.map { it.name }?.filter { isInstalled(gameDir, it, javaOk) }?.sorted() ?: emptyList()
}

/**
 * ครอบที่เก็บค่าด้วย state ของ Compose: ทุกการอ่านถูกติดตาม ทุกการเขียนทำให้หน้าจอที่อ่านค่านั้นวาดใหม่
 * (แก้บั๊กสวิตช์/แถบเลื่อนใน Settings กดแล้วไม่เปลี่ยน)
 */
class ObservableKeyValue(private val backing: KeyValue) : KeyValue {
    // โหลดค่าทุกตัวที่รู้จักไว้ก่อน (ไม่ต้องเขียน state ระหว่างวาดหน้าจอ); ค่าที่ไม่มีเก็บเป็น "" แทน null
    private val cache = androidx.compose.runtime.mutableStateMapOf<String, String>().apply {
        Setting.all.forEach { put(it.key, backing.get(it.key) ?: "") }
    }

    override fun get(key: String): String? =
        if (cache.containsKey(key)) cache[key]?.ifEmpty { null } else backing.get(key)

    override fun put(key: String, value: String) {
        backing.put(key, value)
        cache[key] = value
    }
}

/** ชื่อที่คนอ่านเข้าใจสำหรับ id ของเวอร์ชัน เช่น fabric-loader-0.20.1-1.21.11 → "1.21.11 Fabric" */
object VersionLabel {
    private val FABRIC = Regex("""^fabric-loader-([^-]+)-(.+)$""")
    fun isFabric(id: String) = FABRIC.matches(id)
    fun gameVersion(id: String): String = FABRIC.find(id)?.groupValues?.get(2) ?: id
    fun loaderVersion(id: String): String? = FABRIC.find(id)?.groupValues?.get(1)
    fun loader(id: String) = if (isFabric(id)) "Fabric" else "Vanilla"
    fun title(id: String) = if (isFabric(id)) "${gameVersion(id)} Fabric" else id
}

/** ม็อดในโฟลเดอร์ mods: ปิดม็อด = เปลี่ยนชื่อเป็น .jar.disabled (Fabric โหลดเฉพาะ .jar) */
data class ModFile(val file: File) {
    val enabled get() = file.name.endsWith(".jar")
    val name get() = file.name.removeSuffix(".disabled").removeSuffix(".jar")
}

object Mods {
    /** โฟลเดอร์ม็อดของเกมเวอร์ชัน gv (แต่ละเวอร์ชันมีชุดของตัวเอง ดู ModSets) */
    fun dir(gameDir: File, gv: String) = ModSets.dirFor(gameDir, ModSets.activeKey(gameDir, gv))

    fun list(dir: File): List<ModFile> =
        dir.listFiles()?.filter { it.isFile && (it.name.endsWith(".jar") || it.name.endsWith(".jar.disabled")) }
            ?.map { ModFile(it) }?.sortedBy { it.name.lowercase() } ?: emptyList()

    /** คืนไฟล์ใหม่หลังสลับ หรือ null ถ้าเปลี่ยนชื่อไม่ได้ (เช่น มีไฟล์ชื่อนั้นอยู่แล้ว) */
    fun setEnabled(m: ModFile, on: Boolean): File? {
        if (m.enabled == on) return m.file
        val target = File(m.file.parentFile, if (on) m.file.name.removeSuffix(".disabled") else m.file.name + ".disabled")
        if (target.exists()) return null
        if (!m.file.renameTo(target)) return null
        // ผู้เล่นตัดสินใจเองแล้ว: ไม่ต้องเปิด/ปิดให้อัตโนมัติอีก
        ModCompat.forget(target.parentFile ?: return target, target.name.removeSuffix(".disabled"))
        return target
    }

    /** ชื่อไฟล์ที่ปลอดภัยสำหรับม็อดที่ผู้ใช้เลือกมา: ต้องเป็น .jar และไม่มีตัวคั่นพาธ */
    fun safeName(display: String?): String? {
        val n = display?.substringAfterLast('/')?.trim() ?: return null
        if (!n.endsWith(".jar", ignoreCase = true) || n.length <= 4 || n.startsWith(".")) return null
        if (n.any { it == '\\' || it == '\u0000' }) return null
        return n
    }
}
