package com.xenoorigin.xenion.quick

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.ServerSocket
import kotlin.concurrent.thread

class ServerPingTest {
    @Test fun addresses_split_into_host_and_port() {
        assertEquals("a.b" to null, ServerPing.parseAddress("a.b"))
        assertEquals("a.b" to 25570, ServerPing.parseAddress("a.b:25570"))
        assertEquals("10.0.0.5" to 25565, ServerPing.parseAddress(" 10.0.0.5:25565 "))
        assertEquals("2001:db8::1" to 25570, ServerPing.parseAddress("[2001:db8::1]:25570"))
        assertEquals("::1" to null, ServerPing.parseAddress("[::1]"))
        assertEquals("2001:db8::1" to null, ServerPing.parseAddress("2001:db8::1"))
    }

    @Test fun status_json_both_kinds_of_description() {
        val s = ServerPing.status("""{"version":{"name":"Paper 1.21.11","protocol":774},"players":{"max":100,"online":12},"description":{"text":"Hi","color":"gold"},"favicon":"data:image/png;base64,AAAA"}""", 45)!!
        assertEquals(listOf(Run("Hi", 0xFFAA00)), s.motd)
        assertEquals(12, s.online); assertEquals(100, s.max); assertEquals("Paper 1.21.11", s.version)
        assertEquals("data:image/png;base64,AAAA", s.favicon); assertEquals(45L, s.pingMs)
        val v = ServerPing.status("""{"description":"§aA Minecraft Server"}""", 3)!!
        assertEquals(listOf(Run("A Minecraft Server", 0x55FF55)), v.motd)
        assertNull(v.online); assertNull(v.favicon)
        assertNull(ServerPing.status("not json", 1))
    }

    /** A DNS answer for _minecraft._tcp.example.com SRV 0 5 25570 mc.example.org, built by hand. */
    @Test fun srv_answer_is_read() {
        val out = ByteArrayOutputStream()
        DataOutputStream(out).run {
            writeShort(0x1234); writeShort(0x8180); writeShort(1); writeShort(1); writeShort(0); writeShort(0)
            for (l in listOf("_minecraft", "_tcp", "example", "com")) { writeByte(l.length); writeBytes(l) }
            writeByte(0); writeShort(33); writeShort(1)
            writeShort(0xC00C)                       // name: pointer to the question
            writeShort(33); writeShort(1); writeInt(300)
            val rdata = ByteArrayOutputStream().also { r -> DataOutputStream(r).run {
                writeShort(0); writeShort(5); writeShort(25570)
                for (l in listOf("mc", "example", "org")) { writeByte(l.length); writeBytes(l) }
                writeByte(0)
            } }.toByteArray()
            writeShort(rdata.size); write(rdata)
        }
        assertEquals("mc.example.org" to 25570, ServerPing.parseSrv(out.toByteArray()))
        assertNull(ServerPing.parseSrv(byteArrayOf(0, 1, 2)))
    }

    private fun varInt(out: DataOutputStream, v: Int) { var x = v; while (true) { if (x and 0x7F.inv() == 0) { out.writeByte(x); return }; out.writeByte((x and 0x7F) or 0x80); x = x ushr 7 } }
    private fun readVarInt(input: DataInputStream): Int { var r = 0; var s = 0; while (true) { val b = input.readUnsignedByte(); r = r or ((b and 0x7F) shl s); if (b and 0x80 == 0) return r; s += 7 } }
    private fun packet(out: DataOutputStream, body: ByteArray) { varInt(out, body.size); out.write(body); out.flush() }

    @Test fun pings_a_real_socket() {
        val server = ServerSocket(0)
        val json = """{"version":{"name":"1.21.11"},"players":{"max":20,"online":3},"description":{"text":"Hello","color":"#00AAFF"}}"""
        thread {
            server.accept().use { s ->
                val input = DataInputStream(s.getInputStream()); val out = DataOutputStream(s.getOutputStream())
                repeat(2) { input.readFully(ByteArray(readVarInt(input))) }  // handshake + status request
                val body = ByteArrayOutputStream().also { b -> DataOutputStream(b).run {
                    varInt(this, 0); val j = json.toByteArray(); varInt(this, j.size); write(j)
                } }.toByteArray()
                packet(out, body)
                val ping = ByteArray(readVarInt(input)); input.readFully(ping)
                packet(out, ping)                                              // pong: same id + payload
            }
        }
        val st = ServerPing.ping("127.0.0.1:${server.localPort}", 2000, srv = { null })!!
        assertEquals(listOf(Run("Hello", 0x00AAFF)), st.motd)
        assertEquals(3, st.online)
        assertTrue(st.pingMs >= 0)
        server.close()
    }

    @Test fun a_server_that_promises_a_big_packet_and_stalls_times_out() {
        val server = ServerSocket(0)
        thread {
            runCatching { server.accept().use { s ->
                s.getOutputStream().apply { write(byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0x7F)); flush() }
                Thread.sleep(5000)
            } }
        }
        val t0 = System.currentTimeMillis()
        assertNull(ServerPing.ping("127.0.0.1:${server.localPort}", 1000, srv = { null }))
        assertTrue(System.currentTimeMillis() - t0 < 2500)
        server.close()
    }

    @Test fun a_closed_port_is_unreachable() {
        val port = ServerSocket(0).use { it.localPort }
        assertNull(ServerPing.ping("127.0.0.1:$port", 1000, srv = { null }))
        assertNull(ServerPing.ping("bad host!", 1000, srv = { null }))
    }
    /** Behind an SRV record, the handshake names what the player typed (proxies route by it), not the SRV target. */
    @Test fun the_handshake_names_the_typed_host_not_the_srv_target() {
        val server = ServerSocket(0)
        var seen: Pair<String, Int>? = null
        thread {
            runCatching { server.accept().use { s ->
                val input = DataInputStream(s.getInputStream())
                val hs = ByteArray(readVarInt(input)); input.readFully(hs)
                val d = DataInputStream(hs.inputStream())
                readVarInt(d); readVarInt(d)                                   // packet id, protocol
                val host = ByteArray(readVarInt(d)).also { d.readFully(it) }.toString(Charsets.UTF_8)
                seen = host to d.readUnsignedShort()
            } }
        }
        ServerPing.ping("mc.example.net", 1500, srv = { "127.0.0.1" to server.localPort })
        server.close()
        assertEquals("mc.example.net" to 25565, seen)
    }

    private fun handshakeOn(server: ServerSocket, out: (Pair<String, Int>) -> Unit) = thread {
        runCatching { server.accept().use { s ->
            val input = DataInputStream(s.getInputStream())
            val hs = ByteArray(readVarInt(input)); input.readFully(hs)
            val d = DataInputStream(hs.inputStream())
            readVarInt(d); readVarInt(d)
            out(ByteArray(readVarInt(d)).also { d.readFully(it) }.toString(Charsets.UTF_8) to d.readUnsignedShort())
        } }
    }

    /** An IPv6 address is looked up as itself (no SRV), and the handshake names it without brackets, as the game does. */
    @Test fun an_ipv6_address_is_pinged_directly() {
        val server = ServerSocket(0)
        var seen: Pair<String, Int>? = null
        var looked: String? = null
        val t = handshakeOn(server) { seen = it }
        ServerPing.ping("[2001:db8::1]:${server.localPort}", 1500, srv = { error("no SRV for an address") },
            resolve = { looked = it; java.net.InetAddress.getLoopbackAddress() })
        t.join(2000); server.close()
        assertEquals("2001:db8::1", looked)
        assertEquals("2001:db8::1" to server.localPort, seen)
    }

    @Test fun a_bare_ipv6_address_uses_the_default_port_without_srv() {
        var looked: String? = null
        ServerPing.ping("2001:db8::1", 500, srv = { error("no SRV for an address") },
            resolve = { looked = it; throw java.net.UnknownHostException() })
        assertEquals("2001:db8::1", looked)
    }

    /** Looking the name up counts against the same 3 s: a slow resolver can't hold the row on "Checking…". */
    @Test fun a_slow_name_lookup_is_cut_off_by_the_deadline() {
        val t0 = System.currentTimeMillis()
        assertNull(ServerPing.ping("slow.example.net:25565", 1000, srv = { null }, resolve = { Thread.sleep(10_000); java.net.InetAddress.getLoopbackAddress() }))
        assertTrue(System.currentTimeMillis() - t0 < 2500)
    }
    /** Deeply nested JSON would overflow the parser's stack; it is refused instead. */
    @Test fun very_deep_json_is_refused_not_a_crash() {
        assertNull(ServerPing.status("{\"description\":" + "[".repeat(200_000) + "]".repeat(200_000) + "}", 1))
        assertNull(ServerPing.status("[".repeat(65) + "]".repeat(65), 1))
        // brackets inside strings don't count
        assertEquals(listOf(Run("[[[[", null)), ServerPing.status("{\"description\":\"" + "[".repeat(4) + "\"}", 1)!!.motd)
    }

    @Test fun json_depth_counts_brackets_outside_strings() {
        assertEquals(3, ServerPing.jsonDepth("""{"a":[{"b":1}]}"""))
        assertEquals(1, ServerPing.jsonDepth("""{"t":"[[[{{{\"[["}"""))
        assertEquals(ServerPing.MAX_JSON_DEPTH + 1, ServerPing.jsonDepth("[".repeat(100_000)))
    }

    /** A server that sends one byte at a time can't stretch the 3 s limit. */
    @Test fun a_server_that_trickles_bytes_times_out() {
        val server = ServerSocket(0)
        thread {
            runCatching { server.accept().use { s ->
                val out = s.getOutputStream()
                out.write(byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0x7F)); out.flush()
                repeat(20) { out.write(0); out.flush(); Thread.sleep(300) }
            } }
        }
        val t0 = System.currentTimeMillis()
        assertNull(ServerPing.ping("127.0.0.1:${server.localPort}", 1000, srv = { null }))
        assertTrue(System.currentTimeMillis() - t0 < 2500)
        server.close()
    }
}
