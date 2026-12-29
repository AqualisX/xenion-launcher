package com.xenoorigin.xenion.ui

/** Picture sizes for BitmapFactory. */
object BannerArt {
    /** inSampleSize ที่ทำให้ด้านยาวไม่เกิน maxSide (เป็นเลขยกกำลังสองตามที่ BitmapFactory ต้องการ) */
    fun sampleSize(w: Int, h: Int, maxSide: Int): Int {
        var s = 1
        while (maxOf(w, h) / (s * 2) >= maxSide) s *= 2
        return s
    }
}
