package com.xenoorigin.xenion.ui

import java.io.File

/**
 * ม็อดแยกตามเกมเวอร์ชัน
 * เกมอ่านม็อดจาก .minecraft/mods เสมอ (ตัวเกมของ engine ก็ตรวจ Sodium ฯลฯ จากโฟลเดอร์นี้) จึงไม่เปลี่ยนที่อ่าน
 * แต่ให้ mods/ เป็นชุดของเวอร์ชันที่ใช้อยู่ (จดไว้ใน mods/.xenion-owner) ชุดของเวอร์ชันอื่นพักไว้ที่ xenion-mods/<เวอร์ชัน>/
 * ก่อนเปิดเกมเวอร์ชันไหน ก็สลับชุดของเวอร์ชันนั้นเข้ามาใน mods/ (ย้ายไฟล์ในเครื่องเดียวกัน เร็วมาก)
 *
 * ค่าใน .xenion-owner: ไม่มีไฟล์ = แบบเก่า (ทุกเวอร์ชันใช้ร่วมกัน ต้องแยกก่อน), "-" = ว่าง ไม่มีเจ้าของ, อื่นๆ = เกมเวอร์ชัน
 */
object ModSets {
    private const val OWNER = ".xenion-owner"
    private const val NONE = "-"

    fun live(gameDir: File) = File(gameDir, "mods")
    fun parked(gameDir: File, gv: String) = File(gameDir, "xenion-mods/${safe(gv)}")

    private fun safe(gv: String) = gv.replace(Regex("[^A-Za-z0-9._-]"), "_").ifEmpty { "_" }

    private fun activeFile(gameDir: File, gv: String) = File(gameDir, "xenion-mods/.active-${safe(gv)}")

    /** Which mod set game version [gv] plays with: its own ([gv]) or a modpack's ("gv+slug", see Packs.setKey). */
    fun activeKey(gameDir: File, gv: String): String {
        val k = activeFile(gameDir, gv).takeIf { it.isFile }?.readText()?.trim().orEmpty()
        return if (k.startsWith("$gv+") && k.length > gv.length + 1) k else gv
    }

    fun setActive(gameDir: File, gv: String, key: String) {
        val f = activeFile(gameDir, gv)
        f.parentFile?.mkdirs()
        if (key == gv) f.delete() else f.writeText(key)
    }

    fun owner(gameDir: File): String? = File(live(gameDir), OWNER).takeIf { it.isFile }?.readText()?.trim()

    private fun setOwner(gameDir: File, v: String) {
        val d = live(gameDir).apply { mkdirs() }
        val tmp = File(d, "$OWNER.part")
        tmp.writeText(v)
        if (!tmp.renameTo(File(d, OWNER))) { File(d, OWNER).delete(); tmp.renameTo(File(d, OWNER)) }
    }

    /** โฟลเดอร์ที่ม็อดของเกมเวอร์ชัน gv อยู่ตอนนี้ (หน้า Mods ใช้อันนี้) */
    @Synchronized
    fun dirFor(gameDir: File, gv: String): File {
        val o = owner(gameDir)
        // not split yet (no owner): what's in mods/ belongs to the plain game version, never to a modpack
        return if (o == gv || (o == null && !gv.contains('+'))) live(gameDir) else parked(gameDir, gv)
    }

    private fun moveAll(from: File, to: File) {
        val files = from.listFiles()?.filter { it.name != OWNER && !it.name.endsWith(".part") } ?: return
        if (files.isEmpty()) return
        to.mkdirs()
        for (f in files) {
            val dest = File(to, f.name)
            if (dest.exists()) dest.deleteRecursively()
            if (!f.renameTo(dest)) { f.copyRecursively(dest, overwrite = true); f.deleteRecursively() }
        }
    }

    /** ก่อนเปิดเกม: ให้ mods/ เป็นชุดของ gv */
    @Synchronized
    fun activate(gameDir: File, gv: String) {
        val cur = owner(gameDir)
        if (cur == gv) return
        if (cur == null) { // ยังไม่ได้แยก: ถือว่าที่มีอยู่เป็นของเกมเวอร์ชันนั้น (ไม่ใช่ของ modpack)
            if (!gv.contains('+')) { setOwner(gameDir, gv); return }
            setOwner(gameDir, gv.substringBefore('+'))
            return activate(gameDir, gv)
        }
        if (cur != NONE) { moveAll(live(gameDir), parked(gameDir, cur)); setOwner(gameDir, NONE) }
        moveAll(parked(gameDir, gv), live(gameDir))
        setOwner(gameDir, gv)
    }

    /**
     * ครั้งแรกหลังอัปเดต: แยกโฟลเดอร์ mods แบบเก่าที่ใช้ร่วมกัน
     * ม็อดที่บอกไว้ว่าใช้กับ [preferred] ไม่ได้ แต่ใช้กับเวอร์ชัน Fabric อื่นที่ลงไว้ได้ → ย้ายไปชุดของเวอร์ชันนั้น
     * (ถ้าใช้ได้หลายเวอร์ชัน ก็คัดลอกไปให้ทุกเวอร์ชัน) ที่เหลืออยู่กับ [preferred]
     */
    @Synchronized
    fun migrate(gameDir: File, fabricGameVersions: List<String>, preferred: String?) {
        if (owner(gameDir) != null) return
        val versions = fabricGameVersions.distinct()
        val keep = preferred ?: versions.lastOrNull() ?: return
        val dir = live(gameDir)
        val jars = dir.listFiles()?.filter { it.isFile && (it.name.endsWith(".jar") || it.name.endsWith(".jar.disabled")) } ?: emptyList()
        val index = File(dir, ".xenion-modrinth.txt").takeIf { it.isFile }?.readLines().orEmpty()
        for (jar in jars) {
            val meta = ModCompat.readMeta(jar) ?: continue
            if (ModCompat.allows(meta.minecraft, keep) != false) continue
            val homes = versions.filter { it != keep && ModCompat.allows(meta.minecraft, it) == true }
            if (homes.isEmpty()) continue // ไม่ใช่ของเวอร์ชันไหนที่ลงไว้: อยู่ที่เดิม ตอนเปิดเกมจะถูกปิดให้
            homes.forEach { gv ->
                val to = parked(gameDir, gv).apply { mkdirs() }
                jar.copyTo(File(to, jar.name), overwrite = true)
                val base = jar.name.removeSuffix(".disabled")
                val lines = index.filter { it.trim().endsWith(" $base") }
                if (lines.isNotEmpty()) File(to, ".xenion-modrinth.txt").appendText(lines.joinToString("") { "$it\n" })
            }
            jar.delete()
        }
        setOwner(gameDir, keep)
    }
}
