package com.xenoorigin.xenion.ui.skin

/** นโยบายการเคลื่อนไหว: ถ้าผู้ใช้ปิดแอนิเมชันของระบบ (scale = 0) ให้หยุดการขยับที่เกิดเอง */
object MotionPolicy {
    fun reduced(animatorDurationScale: Float) = animatorDurationScale == 0f
    fun autoWaveAllowed(reduced: Boolean) = !reduced
}
