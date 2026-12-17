package com.xenoorigin.xenion.quick

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.util.zip.GZIPInputStream

/**
 * Minecraft Java's NBT tags (big-endian). Enough to read `level.dat` and to read and write `servers.dat`
 * without losing anything: every type is kept, compounds keep their order.
 */
sealed class Tag(val type: Int) {
    object End : Tag(END)
    data class TByte(val v: Byte) : Tag(BYTE)
    data class TShort(val v: Short) : Tag(SHORT)
    data class TInt(val v: Int) : Tag(INT)
    data class TLong(val v: Long) : Tag(LONG)
    data class TFloat(val v: Float) : Tag(FLOAT)
    data class TDouble(val v: Double) : Tag(DOUBLE)
    class ByteArr(val v: ByteArray) : Tag(BYTE_ARRAY) {
        override fun equals(other: Any?) = other is ByteArr && v.contentEquals(other.v)
        override fun hashCode() = v.contentHashCode()
    }
    data class Str(val v: String) : Tag(STRING)
    /** [elementType] matters for an empty list: the game writes End (0) there. */
    data class NList(val elementType: Int, val items: List<Tag>) : Tag(LIST)
    data class Compound(val map: Map<String, Tag>) : Tag(COMPOUND)
    class IntArr(val v: IntArray) : Tag(INT_ARRAY) {
        override fun equals(other: Any?) = other is IntArr && v.contentEquals(other.v)
        override fun hashCode() = v.contentHashCode()
    }
    class LongArr(val v: LongArray) : Tag(LONG_ARRAY) {
        override fun equals(other: Any?) = other is LongArr && v.contentEquals(other.v)
        override fun hashCode() = v.contentHashCode()
    }

    companion object {
        const val END = 0; const val BYTE = 1; const val SHORT = 2; const val INT = 3; const val LONG = 4
        const val FLOAT = 5; const val DOUBLE = 6; const val BYTE_ARRAY = 7; const val STRING = 8
        const val LIST = 9; const val COMPOUND = 10; const val INT_ARRAY = 11; const val LONG_ARRAY = 12
    }
}

object Nbt {
    /** Files bigger than this (after unzipping) are not save files we understand. */
    private const val MAX_BYTES = 32 * 1024 * 1024
    private const val MAX_DEPTH = 512
    /** Save files hold thousands of tags, not millions: a cap keeps a hostile file from filling memory. */
    private const val MAX_TAGS = 1_000_000

    /** Reads a file's bytes: gzip when they start with 1f 8b, else raw. Throws [IOException] on anything malformed. */
    fun read(bytes: ByteArray): Tag.Compound {
        val raw = if (bytes.size >= 2 && bytes[0] == 0x1f.toByte() && bytes[1] == 0x8b.toByte()) gunzip(bytes) else bytes
        try {
            val input = DataInputStream(ByteArrayInputStream(raw))
            if (input.readUnsignedByte() != Tag.COMPOUND) throw IOException("root is not a compound")
            input.readUTF()
            return Reader(input, raw.size).payload(Tag.COMPOUND, 0) as Tag.Compound
        } catch (e: EOFException) {
            throw IOException("file ends too early", e)
        } catch (e: RuntimeException) {
            throw IOException("bad NBT", e)
        }
    }

    /** Writes the raw (not gzipped) form with an unnamed root, as the game writes `servers.dat`. */
    fun write(root: Tag.Compound): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).run { writeByte(Tag.COMPOUND); writeUTF(""); writePayload(this, root) }
        return bytes.toByteArray()
    }

    private fun gunzip(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPInputStream(ByteArrayInputStream(bytes)).use { input ->
            val buf = ByteArray(8192)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                if (out.size() > MAX_BYTES) throw IOException("too big")
            }
        }
        return out.toByteArray()
    }

    /** Reads one file; [tags] counts every tag read so far against [MAX_TAGS]. */
    private class Reader(val input: DataInputStream, val size: Int) {
        var tags = 0

        fun count(each: Int): Int {
            val n = input.readInt()
            if (n < 0 || n.toLong() * each > size) throw IOException("bad length $n")
            return n
        }

        fun payload(type: Int, depth: Int): Tag {
            if (depth > MAX_DEPTH) throw IOException("nested too deep")
            if (++tags > MAX_TAGS) throw IOException("too many tags")
            return when (type) {
                Tag.BYTE -> Tag.TByte(input.readByte())
                Tag.SHORT -> Tag.TShort(input.readShort())
                Tag.INT -> Tag.TInt(input.readInt())
                Tag.LONG -> Tag.TLong(input.readLong())
                Tag.FLOAT -> Tag.TFloat(input.readFloat())
                Tag.DOUBLE -> Tag.TDouble(input.readDouble())
                Tag.BYTE_ARRAY -> Tag.ByteArr(ByteArray(count(1)).also { input.readFully(it) })
                Tag.STRING -> Tag.Str(input.readUTF())
                Tag.LIST -> {
                    val element = input.readUnsignedByte()
                    if (element > Tag.LONG_ARRAY) throw IOException("bad list type $element")
                    val n = count(1)
                    if (element == Tag.END && n > 0) throw IOException("list of End")
                    if (tags.toLong() + n > MAX_TAGS) throw IOException("too many tags")
                    Tag.NList(element, List(n) { payload(element, depth + 1) })
                }
                Tag.COMPOUND -> {
                    val map = LinkedHashMap<String, Tag>()
                    while (true) {
                        val t = input.readUnsignedByte()
                        if (t == Tag.END) break
                        if (t > Tag.LONG_ARRAY) throw IOException("bad tag type $t")
                        val name = input.readUTF()
                        map[name] = payload(t, depth + 1)
                    }
                    Tag.Compound(map)
                }
                Tag.INT_ARRAY -> Tag.IntArr(IntArray(count(4)) { input.readInt() })
                Tag.LONG_ARRAY -> Tag.LongArr(LongArray(count(8)) { input.readLong() })
                else -> throw IOException("bad tag type $type")
            }
        }
    }

    private fun writePayload(out: DataOutputStream, tag: Tag) {
        when (tag) {
            Tag.End -> {}
            is Tag.TByte -> out.writeByte(tag.v.toInt())
            is Tag.TShort -> out.writeShort(tag.v.toInt())
            is Tag.TInt -> out.writeInt(tag.v)
            is Tag.TLong -> out.writeLong(tag.v)
            is Tag.TFloat -> out.writeFloat(tag.v)
            is Tag.TDouble -> out.writeDouble(tag.v)
            is Tag.ByteArr -> { out.writeInt(tag.v.size); out.write(tag.v) }
            is Tag.Str -> out.writeUTF(tag.v)
            is Tag.NList -> {
                out.writeByte(tag.elementType); out.writeInt(tag.items.size)
                tag.items.forEach {
                    require(it.type == tag.elementType) { "list of ${tag.elementType} holds a ${it.type}" }
                    writePayload(out, it)
                }
            }
            is Tag.Compound -> {
                tag.map.forEach { (name, value) -> out.writeByte(value.type); out.writeUTF(name); writePayload(out, value) }
                out.writeByte(Tag.END)
            }
            is Tag.IntArr -> { out.writeInt(tag.v.size); tag.v.forEach(out::writeInt) }
            is Tag.LongArr -> { out.writeInt(tag.v.size); tag.v.forEach(out::writeLong) }
        }
    }
}
