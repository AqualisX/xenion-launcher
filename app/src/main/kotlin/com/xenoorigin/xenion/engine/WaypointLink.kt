package com.xenoorigin.xenion.engine

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Talks to the mod's waypoints (client-mod Waypoints.java). The mod keeps the points per world or server
 * and per dimension; the launcher only sends commands and shows the list it gets back.
 *
 * To the mod: "wp here <color> <name> [icon]", "wp look <color> <name> [icon]", "wp at <x> <y> <z> <color> <name> [icon]",
 * "wp on <id> <0|1>", "wp all <0|1>", "wp name <id> <name>", "wp color <id> <color>", "wp icon <id> <icon>",
 * "wp move <id>" (to where you stand), "wp del <id>", "wp watch <0|1>".
 * From the mod: "wps <world> <dim> <x> <y> <z> <way you look, in degrees>" then one line per point:
 * "id name x y z color on death dim distance icon" (distance -1 = another dimension). Names are URL-encoded.
 */
object WaypointLink {
    data class Point(val id: Int, val name: String, val x: Int, val y: Int, val z: Int, val color: Int, val on: Boolean, val death: Boolean, val dim: String, val distance: Long, val icon: String = "pin")
    data class Report(val world: String, val dim: String, val x: Int, val y: Int, val z: Int, val points: List<Point>, val yaw: Float = 180f)

    /** The colours to pick from (RGB). */
    val COLORS = listOf(0x3AA8FF, 0x4ADE80, 0xFACC15, 0xFF8A3D, 0xFF5555, 0xF472B6, 0xA78BFA, 0xFFFFFF)

    /** The icons to pick from, the same as in the game (the skull is for where you died). */
    val ICONS = WaypointIcons.SHAPES.keys.filter { it != "death" }

    private const val MAX_COORD = 30_000_000

    /** URL-encoded name; "-" stands for "no name" (the mod picks one), so the command never ends in a space. */
    fun enc(s: String): String = cleanName(s).let { if (it.isEmpty()) "-" else URLEncoder.encode(it, "UTF-8") }
    private fun dec(s: String): String = runCatching { URLDecoder.decode(s, "UTF-8") }.getOrDefault("")

    /** Same rule as the mod: no control characters, at most 32 characters. */
    fun cleanName(s: String): String {
        val b = StringBuilder()
        s.codePoints().filter { !Character.isISOControl(it) }.limit(32).forEach { b.appendCodePoint(it) }
        return b.toString().trim()
    }

    fun hex(color: Int) = "%06x".format(color and 0xFFFFFF)

    fun here(color: Int, name: String, icon: String = "pin") = "wp here ${hex(color)} ${enc(name)} $icon"
    fun look(color: Int, name: String, icon: String = "pin") = "wp look ${hex(color)} ${enc(name)} $icon"
    fun at(x: Int, y: Int, z: Int, color: Int, name: String, icon: String = "pin"): String? {
        if (listOf(x, y, z).any { kotlin.math.abs(it) > MAX_COORD }) return null
        return "wp at $x $y $z ${hex(color)} ${enc(name)} $icon"
    }
    fun on(id: Int, on: Boolean) = "wp on $id ${if (on) 1 else 0}"
    fun rename(id: Int, name: String) = cleanName(name).takeIf { it.isNotEmpty() }?.let { "wp name $id ${enc(it)}" }
    fun color(id: Int, color: Int) = "wp color $id ${hex(color)}"
    fun icon(id: Int, icon: String) = "wp icon $id $icon"
    fun all(on: Boolean) = "wp all ${if (on) 1 else 0}"
    fun move(id: Int) = "wp move $id"
    fun delete(id: Int) = "wp del $id"
    fun watch(on: Boolean) = "wp watch ${if (on) 1 else 0}"

    /** Reads a "wps" packet; bad lines are skipped, a bad header gives null. */
    fun parse(packet: String): Report? {
        val lines = packet.split('\n')
        val h = lines.first().trim().split(' ')
        if (h.size !in 6..7 || h[0] != "wps") return null
        val x = h[3].toIntOrNull() ?: return null
        val y = h[4].toIntOrNull() ?: return null
        val z = h[5].toIntOrNull() ?: return null
        val points = lines.drop(1).mapNotNull { l ->
            val f = l.trim().split(' ')
            if (f.size !in 10..11) return@mapNotNull null
            Point(
                id = f[0].toIntOrNull() ?: return@mapNotNull null,
                name = cleanName(dec(f[1])).ifEmpty { return@mapNotNull null },
                x = f[2].toIntOrNull() ?: return@mapNotNull null,
                y = f[3].toIntOrNull() ?: return@mapNotNull null,
                z = f[4].toIntOrNull() ?: return@mapNotNull null,
                color = f[5].takeIf { it.matches(Regex("[0-9a-fA-F]{6}")) }?.toInt(16) ?: return@mapNotNull null,
                on = f[6] == "1", death = f[7] == "1", dim = f[8],
                distance = f[9].toLongOrNull() ?: -1,
                icon = f.getOrNull(10)?.takeIf { it in WaypointIcons.SHAPES } ?: if (f[7] == "1") "death" else "pin",
            )
        }
        return Report(dec(h[1]).ifEmpty { "World" }, h[2], x, y, z, points, h.getOrNull(6)?.toFloatOrNull() ?: 180f)
    }

    /** "minecraft:the_nether" -> "Nether". */
    fun dimName(dim: String): String = when (dim) {
        "minecraft:overworld" -> "Overworld"
        "minecraft:the_nether" -> "Nether"
        "minecraft:the_end" -> "End"
        else -> dim.substringAfter(':').split('_').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
    }

    fun distance(m: Long): String = when {
        m < 0 -> ""
        m >= 1000 -> "%.1f km".format(java.util.Locale.US, m / 1000.0)
        else -> "$m m"
    }

    /** Which way a point is from you, in degrees to the right of where you look (-180 to 180). */
    fun turn(r: Report, p: Point): Float {
        val north = Math.toDegrees(kotlin.math.atan2((p.x - r.x).toDouble(), -(p.z - r.z).toDouble())).toFloat() // 0 = north, 90 = east
        return ((north - (r.yaw - 180f)) % 360f + 540f) % 360f - 180f
    }

    /** Where a point is on the round map (north up, 1 = the edge): what is near gets the most room, what is far stays in. */
    fun onMap(r: Report, p: Point): Pair<Float, Float> {
        val dx = (p.x - r.x).toDouble(); val dz = (p.z - r.z).toDouble()
        val d = kotlin.math.hypot(dx, dz)
        if (d < 1) return 0f to 0f
        val out = (kotlin.math.ln(1 + d / 12) / kotlin.math.ln(1 + 2000 / 12.0)).coerceIn(0.24, 1.0) // never on top of you
        return (dx / d * out).toFloat() to (dz / d * out).toFloat()
    }
}
