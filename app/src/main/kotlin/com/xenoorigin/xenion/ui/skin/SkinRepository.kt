package com.xenoorigin.xenion.ui.skin

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** โหลดสกินจากเซิร์ฟเวอร์สกินของ Mojang แล้วเก็บไว้ในเครื่อง (ไม่ได้ฝังภาพของ Mojang ไว้ในแอป) */
object SkinRepository {
    /** สกิน Steve ค่าเริ่มต้น (แบบใหม่ที่มีชั้นแขนเสื้อ) บน textures.minecraft.net */
    const val STEVE_HASH = "31f477eb1a7beee631c2ca64d06f8f68fa93a3386d04452ab27f43acdf1b60cb"

    fun steve(context: Context): Bitmap? = load(context, STEVE_HASH)

    fun load(context: Context, hash: String): Bitmap? {
        require(hash.matches(Regex("[0-9a-f]{40,64}"))) { "bad skin hash" }
        val file = File(context.filesDir, "skins/$hash.png")
        decode(file)?.let { return it }
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".part")
        val conn = URL("https://textures.minecraft.net/texture/$hash").openConnection() as HttpURLConnection
        return try {
            conn.connectTimeout = 15_000; conn.readTimeout = 15_000
            if (conn.responseCode != 200) return null
            conn.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            val bmp = decode(tmp) ?: return null.also { tmp.delete() }
            tmp.renameTo(file)
            bmp
        } catch (e: Exception) {
            tmp.delete(); null
        } finally {
            conn.disconnect()
        }
    }

    /** รับเฉพาะสกิน 64×64 (รูปแบบปัจจุบัน) */
    private fun decode(f: File): Bitmap? {
        if (!f.isFile) return null
        val opts = BitmapFactory.Options().apply { inScaled = false; inPremultiplied = false }
        val b = BitmapFactory.decodeFile(f.path, opts) ?: return null
        return if (b.width == 64 && b.height == 64) b else null
    }
}
