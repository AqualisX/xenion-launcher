package com.xenoorigin.xenion.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File

/**
 * ภาพแบนเนอร์บนหน้า Home: ภาพเริ่มต้นของ Xenion หรือภาพที่ผู้ใช้เลือก (จากเครื่อง หรือภาพหน้าจอในเกม F2)
 * ภาพที่เลือกถูกย่อแล้วเก็บไว้ใน files/banner.jpg — เก็บเฉพาะในเครื่อง ไม่ส่งไปไหน
 */
object BannerArt {
    private const val MAX_SIDE = 1600

    fun file(dir: File) = File(dir, "banner.jpg")

    /** ภาพหน้าจอจากเกม (โฟลเดอร์ screenshots ของเกม) ใหม่สุดก่อน */
    fun screenshots(gameDir: File, limit: Int = 12): List<File> =
        File(gameDir, "screenshots").listFiles()
            ?.filter { it.isFile && it.name.lowercase().let { n -> n.endsWith(".png") || n.endsWith(".jpg") } }
            ?.sortedByDescending { it.lastModified() }?.take(limit) ?: emptyList()

    /** inSampleSize ที่ทำให้ด้านยาวไม่เกิน maxSide (เป็นเลขยกกำลังสองตามที่ BitmapFactory ต้องการ) */
    fun sampleSize(w: Int, h: Int, maxSide: Int): Int {
        var s = 1
        while (maxOf(w, h) / (s * 2) >= maxSide) s *= 2
        return s
    }

    private fun decode(open: () -> java.io.InputStream?, maxSide: Int): Bitmap? {
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open()?.use { BitmapFactory.decodeStream(it, null, b) } ?: return null
        if (b.outWidth <= 0 || b.outHeight <= 0) return null
        val o = BitmapFactory.Options().apply { inSampleSize = sampleSize(b.outWidth, b.outHeight, maxSide) }
        val bmp = open()?.use { BitmapFactory.decodeStream(it, null, o) } ?: return null
        val scale = maxSide.toFloat() / maxOf(bmp.width, bmp.height)
        if (scale >= 1f) return bmp
        return Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true).also { if (it !== bmp) bmp.recycle() }
    }

    private fun store(dir: File, bmp: Bitmap): Boolean {
        val out = file(dir)
        val tmp = File(dir, out.name + ".part")
        val ok = tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bmp.recycle()
        return ok && (tmp.renameTo(out) || (out.delete() && tmp.renameTo(out)))
    }

    /** เรียกจากเธรดพื้นหลัง: คืน false ถ้าอ่านภาพไม่ได้ */
    fun saveFromUri(ctx: Context, uri: Uri): Boolean = runCatching {
        val bmp = decode({ ctx.contentResolver.openInputStream(uri) }, MAX_SIDE) ?: return false
        store(ctx.filesDir, bmp)
    }.getOrDefault(false)

    fun saveFromFile(ctx: Context, src: File): Boolean = runCatching {
        val bmp = decode({ src.inputStream() }, MAX_SIDE) ?: return false
        store(ctx.filesDir, bmp)
    }.getOrDefault(false)

    fun reset(ctx: Context) { file(ctx.filesDir).delete() }

    /** ภาพที่ใช้แสดง: ภาพของผู้ใช้ ถ้าไม่มีใช้ภาพพิกเซลเริ่มต้น (ขยาย 4 เท่าแบบไม่เบลอ เพื่อให้ขยับช้าๆ ได้โดยขอบพิกเซลยังคม) */
    fun load(ctx: Context): Pair<Bitmap, Boolean>? = runCatching {
        file(ctx.filesDir).takeIf { it.isFile }?.let { f -> decode({ f.inputStream() }, MAX_SIDE)?.let { return it to true } }
        val o = BitmapFactory.Options().apply { inScaled = false }
        val px = BitmapFactory.decodeResource(ctx.resources, com.xenoorigin.xenion.R.drawable.banner_default, o) ?: return null
        Bitmap.createScaledBitmap(px, px.width * 4, px.height * 4, false).also { if (it !== px) px.recycle() } to false
    }.getOrNull()

    /** ภาพย่อสำหรับแถวเลือกภาพ */
    fun thumb(src: File, maxSide: Int = 320): Bitmap? = runCatching { decode({ src.inputStream() }, maxSide) }.getOrNull()
}
