package com.xenoorigin.xenion.ui.skin

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** เมทริกซ์ 4×4 แบบ column-major (รูปแบบเดียวกับ OpenGL) เขียนเองเพื่อให้ทดสอบบน JVM ได้ */
class Mat4(val m: FloatArray = FloatArray(16).also { it[0] = 1f; it[5] = 1f; it[10] = 1f; it[15] = 1f }) {
    operator fun times(o: Mat4): Mat4 {
        val r = FloatArray(16)
        for (c in 0..3) for (row in 0..3) {
            var s = 0f
            for (k in 0..3) s += m[k * 4 + row] * o.m[c * 4 + k]
            r[c * 4 + row] = s
        }
        return Mat4(r)
    }

    /** แปลงจุด แล้วคืน (x, y, z, w) */
    fun transform(p: Vec3): FloatArray = FloatArray(4) { row ->
        m[row] * p.x + m[4 + row] * p.y + m[8 + row] * p.z + m[12 + row]
    }

    companion object {
        fun translate(x: Float, y: Float, z: Float) = Mat4().also { it.m[12] = x; it.m[13] = y; it.m[14] = z }
        fun scale(k: Float) = Mat4().also { it.m[0] = k; it.m[5] = k; it.m[10] = k }
        private fun rad(d: Float) = Math.toRadians(d.toDouble())
        fun rotX(d: Float): Mat4 { val a = rad(d); val c = cos(a).toFloat(); val s = sin(a).toFloat()
            return Mat4().also { it.m[5] = c; it.m[6] = s; it.m[9] = -s; it.m[10] = c } }
        fun rotY(d: Float): Mat4 { val a = rad(d); val c = cos(a).toFloat(); val s = sin(a).toFloat()
            return Mat4().also { it.m[0] = c; it.m[2] = -s; it.m[8] = s; it.m[10] = c } }
        fun rotZ(d: Float): Mat4 { val a = rad(d); val c = cos(a).toFloat(); val s = sin(a).toFloat()
            return Mat4().also { it.m[0] = c; it.m[1] = s; it.m[4] = -s; it.m[5] = c } }
        fun perspective(fovYDeg: Float, aspect: Float, near: Float, far: Float): Mat4 {
            val f = (1.0 / tan(Math.toRadians(fovYDeg / 2.0))).toFloat()
            val r = FloatArray(16)
            r[0] = f / aspect; r[5] = f; r[10] = (far + near) / (near - far); r[11] = -1f
            r[14] = 2f * far * near / (near - far)
            return Mat4(r)
        }
    }
}

/** เมทริกซ์ของแต่ละส่วนร่างกาย: หมุนรอบจุดหมุนของส่วนนั้น (z → x → y) */
fun partMatrix(global: Mat4, part: Part, rot: Rot): Mat4 {
    val p = part.pivot
    return global * Mat4.translate(p.x, p.y, p.z) * Mat4.rotY(rot.y) * Mat4.rotX(rot.x) * Mat4.rotZ(rot.z) *
        Mat4.translate(-p.x, -p.y, -p.z)
}

/** มุมมองกล้องคงที่ + การหมุนจากนิ้ว (yaw/pitch) */
fun viewMatrix(aspect: Float, yaw: Float, pitch: Float, distance: Float = 80f): Mat4 =
    projection(aspect) * cameraMatrix(yaw, pitch, distance)

/** The lens only (30° tall). */
fun projection(aspect: Float): Mat4 = Mat4.perspective(30f, aspect, 10f, 260f)

/** Model pixels to the camera's space, before the lens. */
fun cameraMatrix(yaw: Float, pitch: Float, distance: Float = 80f): Mat4 =
    Mat4.translate(0f, 0f, -distance) * Mat4.rotX(pitch) * Mat4.rotY(yaw) * Mat4.translate(0f, -17f, 0f)

/** Camera distance that keeps arms flung out to the sides (±21 model px) inside a narrow view. */
fun fitDistance(aspect: Float): Float = maxOf(80f, 21f / (0.2679f * aspect.coerceAtLeast(0.3f)))

/** Camera distance that keeps worn wings (and the bats round them) inside the view. */
fun wingsDistance(aspect: Float): Float = maxOf(80f, 25f / (0.2679f * aspect.coerceAtLeast(0.3f)))
