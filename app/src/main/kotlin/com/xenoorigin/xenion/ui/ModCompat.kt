package com.xenoorigin.xenion.ui

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipFile

/**
 * อ่าน fabric.mod.json ในไฟล์ม็อด แล้วดูว่าม็อดนี้ใช้กับเกมเวอร์ชันนี้ / Java นี้ได้ไหม
 * กติกาช่วงเวอร์ชันตาม fabric.mod.json ของ Fabric: "*", ">=1.21", "<27", "~1.21.11", "^1.2", "1.21.x",
 * เว้นวรรค = ต้องตรงทุกข้อ, เป็น array = ตรงข้อไหนก็ได้
 * ตอบ null = ไม่แน่ใจ (อ่านไม่ออก) — ไม่แน่ใจเมื่อไรจะไม่ปิดม็อดให้
 */
object ModCompat {
    data class Meta(val id: String, val minecraft: Any?, val java: Any?, val version: String = "", val depends: Map<String, Any> = emptyMap(), val breaks: Map<String, Any> = emptyMap())

    /** A mod that is on, and its file. */
    class Active(val file: File, val meta: Meta)

    fun readMeta(jar: File): Meta? = runCatching {
        ZipFile(jar).use { z ->
            val e = z.getEntry("fabric.mod.json") ?: return null
            val o = JSONObject(z.getInputStream(e).bufferedReader().use { it.readText() })
            val dep = o.optJSONObject("depends")
            fun rules(j: JSONObject?) = j?.keys()?.asSequence()?.associateWith { k -> j.get(k) }.orEmpty()
            Meta(o.optString("id"), dep?.opt("minecraft"), dep?.opt("java"), o.optString("version"), rules(dep), rules(o.optJSONObject("breaks")))
        }
    }.getOrNull()

    /** null = ไม่แน่ใจ; ไม่ได้ระบุไว้ = ใช้ได้ */
    fun allows(predicate: Any?, version: String): Boolean? {
        if (predicate == null) return true
        val v = Ver.parse(version) ?: return null
        val options = when (predicate) {
            is String -> listOf(predicate)
            is JSONArray -> (0 until predicate.length()).map { predicate.optString(it) }
            is List<*> -> predicate.map { it.toString() }
            else -> return null
        }
        if (options.isEmpty()) return true
        var unknown = false
        for (opt in options) {
            when (matchAll(opt, v)) { true -> return true; null -> unknown = true; false -> {} }
        }
        return if (unknown) null else false
    }

    /** ใช้ได้กับเกมเวอร์ชัน gv และ Java รุ่น javaMajor ไหม (null = ไม่แน่ใจ) */
    fun fits(meta: Meta, gv: String, javaMajor: Int?): Boolean? {
        val mc = allows(meta.minecraft, gv)
        val j = if (javaMajor == null) true else allows(meta.java, javaMajor.toString())
        if (mc == false || j == false) return false
        if (mc == null || j == null) return null
        return true
    }

    fun active(dir: File): List<Active> = dir.listFiles().orEmpty().filter { it.isFile && it.name.endsWith(".jar") }.sortedBy { it.name }
        .mapNotNull { f -> readMeta(f)?.let { Active(f, it) } }

    /** Whether [a] says it can't run with [b] as it is: it needs another version of it, or refuses this one. Only when that is certain. */
    fun clash(a: Meta, b: Meta): Boolean = b.version.isNotEmpty() &&
        (a.depends[b.id]?.let { allows(it, b.version) == false } == true || a.breaks[b.id]?.let { allows(it, b.version) == true } == true)

    /** Every pair that won't start together: the one that says so, and the other. */
    fun clashes(all: List<Active>): List<Pair<Active, Active>> = all.flatMap { a -> all.filter { it !== a && clash(a.meta, it.meta) }.map { a to it } }

    private fun matchAll(range: String, v: Ver): Boolean? {
        val terms = range.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (terms.isEmpty()) return true
        var unknown = false
        for (t in terms) when (matchOne(t, v)) { false -> return false; null -> unknown = true; true -> {} }
        return if (unknown) null else true
    }

    private fun matchOne(t: String, v: Ver): Boolean? {
        if (t == "*") return true
        val ops = listOf(">=", "<=", ">", "<", "=", "~", "^")
        val op = ops.firstOrNull { t.startsWith(it) }
        val body = if (op != null) t.substring(op.length) else t
        // ตัวแทน x / X / *: เทียบเฉพาะส่วนหน้า
        val parts = body.substringBefore('-').substringBefore('+').split('.')
        val wild = parts.indexOfFirst { it == "x" || it == "X" || it == "*" }
        if (wild >= 0 && (op == null || op == "=")) {
            val prefix = parts.take(wild).map { it.toIntOrNull() ?: return null }
            return v.nums.size >= prefix.size && prefix.indices.all { v.at(it) == prefix[it] }
        }
        val r = Ver.parse(body) ?: return null
        return when (op) {
            null, "=" -> v.compareTo(r) == 0
            ">=" -> v >= r
            "<=" -> v <= r
            ">" -> v > r
            "<" -> v < r
            "~" -> v >= r && v < Ver.lowestOf(if (r.nums.size >= 2) listOf(r.at(0), r.at(1) + 1) else listOf(r.at(0) + 1))
            "^" -> v >= r && v < Ver.lowestOf(listOf(r.at(0) + 1))
            else -> null
        }
    }

    /** เวอร์ชันแบบ Fabric: ตัวเลขคั่นจุด + "-ป้ายก่อนออกจริง" (ว่าง = ต่ำสุดของเลขนั้น) + "+build" (ไม่นับ) */
    class Ver(val nums: List<Int>, val pre: List<String>?) : Comparable<Ver> {
        fun at(i: Int) = nums.getOrElse(i) { 0 }

        override fun compareTo(other: Ver): Int {
            for (i in 0 until maxOf(nums.size, other.nums.size)) at(i).compareTo(other.at(i)).let { if (it != 0) return it }
            val a = pre; val b = other.pre
            if (a == null && b == null) return 0
            if (a == null) return 1
            if (b == null) return -1
            for (i in 0 until maxOf(a.size, b.size)) {
                val x = a.getOrNull(i) ?: return -1
                val y = b.getOrNull(i) ?: return 1
                val xi = x.toIntOrNull(); val yi = y.toIntOrNull()
                val c = when {
                    xi != null && yi != null -> xi.compareTo(yi)
                    xi != null -> -1
                    yi != null -> 1
                    else -> x.compareTo(y)
                }
                if (c != 0) return c
            }
            return 0
        }

        companion object {
            fun parse(s: String): Ver? {
                val core = s.trim().substringBefore('+')
                if (core.isEmpty()) return null
                val dash = core.indexOf('-')
                val numPart = if (dash >= 0) core.substring(0, dash) else core
                val nums = numPart.split('.').map { it.toIntOrNull() ?: return null }
                val pre = if (dash >= 0) core.substring(dash + 1).split('.').filter { it.isNotEmpty() } else null
                return Ver(nums, pre)
            }

            /** ต่ำกว่าทุกรุ่นของเลขนี้ (รวมรุ่นก่อนออกจริง) */
            fun lowestOf(nums: List<Int>) = Ver(nums, emptyList())
        }
    }

    /**
     * ก่อนเปิดเกม: ปิดม็อดที่ไม่ใช่ของเกมเวอร์ชันนี้ / Java นี้ (เปลี่ยนชื่อเป็น .jar.disabled แล้วจดไว้)
     * ม็อดที่เคยถูกปิดให้อัตโนมัติแต่ตอนนี้ใช้ได้แล้ว จะเปิดคืนให้ ม็อดที่ผู้เล่นปิดเองไม่ยุ่ง
     */
    fun forget(dir: File, jarName: String) {
        val listFile = File(dir, ".xenion-autooff")
        if (!listFile.isFile) return
        val rest = listFile.readLines().map { it.trim() }.filter { it.isNotEmpty() && it != jarName }
        if (rest.isEmpty()) listFile.delete() else listFile.writeText(rest.joinToString("") { "$it\n" })
    }

    /** The ones others are built on: of two that clash, the other one is turned off. */
    private val KEEP = setOf("sodium", "fabric-api", "xenion-client")

    data class Reconcile(val turnedOff: List<String>, val turnedOn: List<String>)

    fun reconcile(dir: File, gv: String, javaMajor: Int?): Reconcile {
        val listFile = File(dir, ".xenion-autooff")
        val auto = if (listFile.isFile) listFile.readLines().map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet() else mutableSetOf()
        val off = ArrayList<String>(); val on = ArrayList<String>()
        dir.listFiles()?.filter { it.isFile && it.name.endsWith(".jar") }?.sortedBy { it.name }?.forEach { jar ->
            val m = readMeta(jar) ?: return@forEach
            if (fits(m, gv, javaMajor) == false) {
                val target = File(dir, jar.name + ".disabled")
                if (!target.exists() && jar.renameTo(target)) { off += jar.name.removeSuffix(".jar"); auto += jar.name }
            }
        }
        // two that won't start together (one was added by hand, or is newer than the other can take): without one of them the game starts
        for (i in 0 until 12) {
            val (a, b) = clashes(active(dir)).firstOrNull() ?: break
            val out = if (a.meta.id in KEEP && b.meta.id !in KEEP) b else a
            val target = File(dir, out.file.name + ".disabled")
            if (target.exists() || !out.file.renameTo(target)) break
            off += out.file.name.removeSuffix(".jar"); auto += out.file.name
        }
        for (name in auto.toList()) {
            val disabled = File(dir, "$name.disabled")
            if (!disabled.isFile) { if (!File(dir, name).isFile) auto -= name; continue }
            val m = readMeta(disabled) ?: continue
            if (fits(m, gv, javaMajor) == true && active(dir).none { clash(m, it.meta) || clash(it.meta, m) } && !File(dir, name).exists() && disabled.renameTo(File(dir, name))) {
                on += name.removeSuffix(".jar"); auto -= name
            }
        }
        if (auto.isEmpty()) listFile.delete() else listFile.writeText(auto.joinToString("") { "$it\n" })
        return Reconcile(off, on)
    }
}
