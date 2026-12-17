package com.xenoorigin.xenion.quick

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.zip.GZIPOutputStream

class NbtTest {
    /** servers.dat for {servers:[{name:"Home",ip:"10.0.0.5:25565",hidden:0b}]}, written byte by byte. */
    private fun handMade(): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).run {
            writeByte(10); writeUTF("")                 // root compound, empty name
            writeByte(9); writeUTF("servers")           // list
            writeByte(10); writeInt(1)                  // of 1 compound
            writeByte(8); writeUTF("name"); writeUTF("Home")
            writeByte(8); writeUTF("ip"); writeUTF("10.0.0.5:25565")
            writeByte(1); writeUTF("hidden"); writeByte(0)
            writeByte(0)                                // end of server
            writeByte(0)                                // end of root
        }
        return bytes.toByteArray()
    }

    private val expected = Tag.Compound(linkedMapOf(
        "servers" to Tag.NList(Tag.COMPOUND, listOf(Tag.Compound(linkedMapOf(
            "name" to Tag.Str("Home"), "ip" to Tag.Str("10.0.0.5:25565"), "hidden" to Tag.TByte(0),
        )))),
    ))

    @Test fun reads_a_hand_made_servers_dat() {
        assertEquals(expected, Nbt.read(handMade()))
    }

    @Test fun reads_gzip() {
        val gz = ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { it.write(handMade()) } }.toByteArray()
        assertEquals(expected, Nbt.read(gz))
    }

    @Test fun writes_what_the_game_writes() {
        assertEquals(handMade().toList(), Nbt.write(expected).toList())
    }

    @Test fun round_trips_every_tag_type() {
        val all = Tag.Compound(linkedMapOf(
            "b" to Tag.TByte(-3), "s" to Tag.TShort(1234), "i" to Tag.TInt(-99999), "l" to Tag.TLong(1L shl 40),
            "f" to Tag.TFloat(1.5f), "d" to Tag.TDouble(-2.25), "ba" to Tag.ByteArr(byteArrayOf(1, 2, 3)),
            "str" to Tag.Str("โลกของฉัน ✓"), "empty" to Tag.NList(Tag.END, emptyList()),
            "list" to Tag.NList(Tag.COMPOUND, listOf(Tag.Compound(linkedMapOf("x" to Tag.TInt(1))), Tag.Compound(linkedMapOf()))),
            "ints" to Tag.NList(Tag.INT, listOf(Tag.TInt(1), Tag.TInt(2))),
            "nested" to Tag.Compound(linkedMapOf("deep" to Tag.Compound(linkedMapOf("y" to Tag.Str("z"))))),
            "ia" to Tag.IntArr(intArrayOf(7, -8)), "la" to Tag.LongArr(longArrayOf(Long.MAX_VALUE, 0)),
        ))
        assertEquals(all, Nbt.read(Nbt.write(all)))
    }

    @Test(expected = java.io.IOException::class) fun garbage_is_an_io_error() {
        Nbt.read(byteArrayOf(10, 0, 0, 9, 0, 1, 65, 10, 0x7f, 0x7f, 0x7f, 0x7f))
    }

    @Test(expected = java.io.IOException::class) fun a_root_that_is_not_a_compound_is_an_io_error() {
        Nbt.read(byteArrayOf(8, 0, 0, 0, 1, 65))
    }

    @Test(expected = java.io.IOException::class) fun a_huge_list_of_tiny_things_is_refused_not_out_of_memory() {
        val raw = ByteArrayOutputStream()
        DataOutputStream(raw).run {
            writeByte(10); writeUTF("")
            writeByte(9); writeUTF("x"); writeByte(10); writeInt(5_000_000)
            repeat(5_000_000) { writeByte(0) } // 5 million empty compounds
            writeByte(0)
        }
        val gz = ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { it.write(raw.toByteArray()) } }.toByteArray()
        Nbt.read(gz)
    }
}
