package com.xenoorigin.xenion.quick

import net.kdt.pojavlaunch.QuickJoin
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** What a server says about itself in the game's server list. [favicon] is a `data:image/png;base64,` string. */
data class ServerStatus(val motd: List<Run>, val online: Int?, val max: Int?, val version: String?, val favicon: String?, val pingMs: Long)

/**
 * The Server List Ping (minecraft.wiki, Java Edition protocol/Server List Ping): Handshake with next state 1,
 * Status Request, Status Response (JSON), then Ping/Pong for the latency. Everything is bounded: one deadline
 * for the whole exchange, packet length at most 3 VarInt bytes, JSON at most [MAX_JSON] characters.
 */
object ServerPing {
    const val DEFAULT_PORT = 25565
    const val MAX_PACKET = 2_097_151
    const val MAX_JSON = 262_144
    private val IP = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")

    /** Host and port the way the game splits them: [v6]:port, a bare v6 address (no port), or host:port. */
    fun parseAddress(a: String): Pair<String, Int?> {
        val s = a.trim()
        if (s.startsWith("[")) {
            val close = s.indexOf(']')
            if (close > 0) return s.substring(1, close) to s.substring(close + 1).removePrefix(":").toIntOrNull()
        }
        if (s.count { it == ':' } > 1) return s to null
        val colon = s.lastIndexOf(':')
        if (colon > 0) s.substring(colon + 1).toIntOrNull()?.let { return s.substring(0, colon) to it }
        return s to null
    }

    /** Deeper than any real status needs; JSON parsers recurse per level and could run out of stack. */
    const val MAX_JSON_DEPTH = 64

    /** How deep `{`/`[` nest outside strings, stopping early once past [limit]. */
    fun jsonDepth(json: String, limit: Int = MAX_JSON_DEPTH): Int {
        var depth = 0; var most = 0; var inString = false; var escaped = false
        for (c in json) {
            if (inString) {
                when { escaped -> escaped = false; c == '\\' -> escaped = true; c == '"' -> inString = false }
                continue
            }
            when (c) {
                '"' -> inString = true
                '{', '[' -> { depth++; if (depth > most) { most = depth; if (most > limit) return most } }
                '}', ']' -> depth--
            }
        }
        return most
    }

    fun status(json: String, pingMs: Long): ServerStatus? = try {
        if (jsonDepth(json) > MAX_JSON_DEPTH) throw JSONException("too deep")
        val o = JSONObject(json)
        val players = o.optJSONObject("players")
        ServerStatus(
            motd = Motd.fromDescription(o.opt("description")),
            online = players?.takeIf { it.has("online") }?.optInt("online"),
            max = players?.takeIf { it.has("max") }?.optInt("max"),
            version = o.optJSONObject("version")?.optString("name")?.takeIf { it.isNotEmpty() },
            favicon = o.optString("favicon").takeIf { it.startsWith("data:image/png;base64,") },
            pingMs = pingMs,
        )
    } catch (_: JSONException) { null } catch (_: StackOverflowError) { null }

    /** Asks the server for its status; null = can't reach it (or it answered nonsense). Blocking: call off the main thread. */
    fun ping(
        address: String, timeoutMs: Int = 3000, srv: (String) -> Pair<String, Int>? = ::srvLookup,
        resolve: (String) -> InetAddress = { InetAddress.getByName(it) },
    ): ServerStatus? {
        if (!QuickJoin.valid(address.trim())) return null
        val deadline = System.currentTimeMillis() + timeoutMs
        val (host, explicit) = parseAddress(address)
        val (connectHost, port) = when {
            explicit != null -> host to explicit
            IP.matches(host) || QuickJoin.isIpv6(host) -> host to DEFAULT_PORT
            else -> srv(host) ?: (host to DEFAULT_PORT)
        }
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(lookUp(connectHost, resolve, deadline), port), left(deadline))
                socket.tcpNoDelay = true
                val out = socket.getOutputStream()
                val input = socket.getInputStream()
                val sent = System.currentTimeMillis()
                // like the game, name what the player typed: proxies behind an SRV record pick the backend by it
                out.write(packet(0) { varInt(it, -1); string(it, host); it.writeShort(explicit ?: DEFAULT_PORT); varInt(it, 1) })
                out.write(packet(0) {})
                out.flush()
                val body = readPacket(input, socket, deadline)
                val reader = Cursor(body)
                if (reader.varInt() != 0) return null
                val len = reader.varInt()
                if (len < 0 || len > MAX_JSON * 3 + 3 || len > reader.left) return null
                val json = String(body, reader.pos, len, Charsets.UTF_8)
                if (json.length > MAX_JSON) return null
                val statusMs = System.currentTimeMillis() - sent
                // ping/pong for a truer latency; if the server skips it, the status round trip will do
                val pingMs = runCatching {
                    val t = System.currentTimeMillis()
                    out.write(packet(1) { it.writeLong(t) }); out.flush()
                    readPacket(input, socket, deadline)
                    System.currentTimeMillis() - t
                }.getOrDefault(statusMs)
                status(json, pingMs)
            }
        } catch (_: IOException) { null } catch (_: RuntimeException) { null } catch (_: StackOverflowError) { null }
    }

    /** The name lookup blocks and has no timeout of its own, so it runs aside and gets only the time left. */
    private fun lookUp(host: String, resolve: (String) -> InetAddress, deadline: Long): InetAddress {
        val task = java.util.concurrent.FutureTask { resolve(host) }
        Thread(task, "aqualis-ping-dns").apply { isDaemon = true }.start()
        return try {
            task.get(left(deadline).toLong(), TimeUnit.MILLISECONDS)
        } catch (e: java.util.concurrent.ExecutionException) {
            throw IOException("lookup failed", e.cause)
        } catch (e: java.util.concurrent.TimeoutException) {
            task.cancel(true); throw IOException("lookup timed out")
        } catch (e: InterruptedException) {
            task.cancel(true); Thread.currentThread().interrupt(); throw IOException("interrupted")
        }
    }

    private fun left(deadline: Long): Int {
        val ms = deadline - System.currentTimeMillis()
        if (ms <= 0) throw IOException("timed out")
        return ms.toInt()
    }

    private fun packet(id: Int, body: (DataOutputStream) -> Unit): ByteArray {
        val b = ByteArrayOutputStream()
        DataOutputStream(b).also { varInt(it, id); body(it) }
        val inner = b.toByteArray()
        val framed = ByteArrayOutputStream()
        DataOutputStream(framed).also { varInt(it, inner.size); it.write(inner) }
        return framed.toByteArray()
    }

    private fun varInt(out: DataOutputStream, v: Int) {
        var x = v
        while (true) {
            if (x and 0x7F.inv() == 0) { out.writeByte(x); return }
            out.writeByte((x and 0x7F) or 0x80)
            x = x ushr 7
        }
    }

    private fun string(out: DataOutputStream, s: String) {
        val b = s.toByteArray(Charsets.UTF_8)
        varInt(out, b.size); out.write(b)
    }

    /** One read with whatever time is left, so a server can't stall us by trickling bytes. */
    private fun readByte(input: InputStream, socket: Socket, deadline: Long): Int {
        socket.soTimeout = left(deadline)
        val b = input.read()
        if (b < 0) throw IOException("closed")
        return b
    }

    private fun readPacket(input: InputStream, socket: Socket, deadline: Long): ByteArray {
        var len = 0
        for (k in 0 until 3) {
            val b = readByte(input, socket, deadline)
            len = len or ((b and 0x7F) shl (7 * k))
            if (b and 0x80 == 0) break
            if (k == 2) throw IOException("length too long")
        }
        if (len <= 0 || len > MAX_PACKET) throw IOException("bad length $len")
        val buf = ByteArray(len)
        var got = 0
        while (got < len) {
            socket.soTimeout = left(deadline)
            val n = input.read(buf, got, len - got)
            if (n < 0) throw IOException("closed")
            got += n
        }
        return buf
    }

    private class Cursor(val b: ByteArray) {
        var pos = 0
        val left get() = b.size - pos
        fun varInt(): Int {
            var r = 0
            for (k in 0 until 5) {
                if (pos >= b.size) throw IOException("short")
                val x = b[pos++].toInt() and 0xFF
                r = r or ((x and 0x7F) shl (7 * k))
                if (x and 0x80 == 0) return r
            }
            throw IOException("VarInt too big")
        }
    }

    /** `_minecraft._tcp.<host>` through Android's resolver (API 29+); null when there is no record or no answer in time. */
    fun srvLookup(host: String): Pair<String, Int>? = try {
        val latch = CountDownLatch(1)
        var answer: ByteArray? = null
        android.net.DnsResolver.getInstance().rawQuery(
            null, "_minecraft._tcp.$host", android.net.DnsResolver.CLASS_IN, 33, android.net.DnsResolver.FLAG_EMPTY,
            { it.run() }, null,
            object : android.net.DnsResolver.Callback<ByteArray> {
                override fun onAnswer(a: ByteArray, rcode: Int) { if (rcode == 0) answer = a; latch.countDown() }
                override fun onError(e: android.net.DnsResolver.DnsException) { latch.countDown() }
            },
        )
        latch.await(1500, TimeUnit.MILLISECONDS)
        answer?.let { parseSrv(it) }
    } catch (_: Throwable) { null }

    /** The SRV record with the lowest priority in a DNS response, as (target, port). */
    fun parseSrv(msg: ByteArray): Pair<String, Int>? {
        try {
            fun u16(p: Int) = ((msg[p].toInt() and 0xFF) shl 8) or (msg[p + 1].toInt() and 0xFF)
            fun name(start: Int): Pair<String, Int> {   // (name, position after it in the record)
                val labels = ArrayList<String>()
                var p = start; var end = -1; var hops = 0
                while (true) {
                    val len = msg[p].toInt() and 0xFF
                    when {
                        len == 0 -> { if (end < 0) end = p + 1; break }
                        len and 0xC0 == 0xC0 -> {
                            if (end < 0) end = p + 2
                            if (++hops > 16) throw IOException("loop")
                            p = u16(p) and 0x3FFF
                        }
                        else -> { labels += String(msg, p + 1, len, Charsets.US_ASCII); p += len + 1 }
                    }
                }
                return labels.joinToString(".") to end
            }
            val qd = u16(4); val an = u16(6)
            var p = 12
            repeat(qd) { p = name(p).second + 4 }
            var best: Triple<Int, String, Int>? = null
            repeat(an) {
                p = name(p).second
                val type = u16(p); val rdlen = u16(p + 8); val rdata = p + 10
                if (type == 33) {
                    val prio = u16(rdata); val port = u16(rdata + 4); val target = name(rdata + 6).first
                    if (target.isNotEmpty() && (best == null || prio < best!!.first)) best = Triple(prio, target, port)
                }
                p = rdata + rdlen
            }
            return best?.let { it.second to it.third }
        } catch (_: Exception) { return null }
    }
}
