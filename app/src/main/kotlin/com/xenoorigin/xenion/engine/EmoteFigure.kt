package com.xenoorigin.xenion.engine

import android.graphics.Bitmap
import android.graphics.LightingColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.xenoorigin.xenion.ui.skin.Mat4
import com.xenoorigin.xenion.ui.skin.PartName
import com.xenoorigin.xenion.ui.skin.Rot
import com.xenoorigin.xenion.ui.skin.Side
import com.xenoorigin.xenion.ui.skin.SkinModel
import com.xenoorigin.xenion.ui.skin.Vec3
import com.xenoorigin.xenion.ui.skin.partMatrix
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

/**
 * How the player stands for each emote at [phase] (0..1, looping). Degrees about each part's pivot,
 * the same way the Home player is posed: arms out to the side with z (right arm negative, left
 * positive), forward with negative x. [lift] moves the whole body up (model pixels), [bend] tips the
 * upper body forward from the hips, [yaw] turns the whole body.
 */
object EmotePose {
    data class Frame(val parts: Map<PartName, Rot>, val lift: Float = 0f, val bend: Float = 0f, val yaw: Float = 0f)

    fun at(id: String, phase: Float): Frame {
        val s = sin(phase * 2.0 * PI).toFloat()
        val s2 = sin(phase * 4.0 * PI).toFloat()
        var head = Rot(); var right = Rot(z = -4f); var left = Rot(z = 4f); var legR = Rot(); var legL = Rot()
        var lift = 0f; var bend = 0f; var yaw = 0f
        when (id) {
            "wave" -> { // arm out to the side and up, waving: never raised straight up in front
                right = Rot(x = -8f, z = -128f + 18f * s2); left = Rot(z = 6f); head = Rot(z = 4f * s)
            }
            "dance" -> {
                right = Rot(x = -10f, z = -(20f + 130f * max(0f, s))); left = Rot(x = -10f, z = 20f + 130f * max(0f, -s))
                legR = Rot(x = 14f * s); legL = Rot(x = -14f * s); head = Rot(x = 8f * abs(s2), z = 8f * s)
                lift = 1.2f * abs(s2); yaw = 14f * s
            }
            "cheer" -> {
                right = Rot(z = -150f + 10f * s2); left = Rot(z = 150f - 10f * s2)
                lift = 3f * max(0f, s); legR = Rot(x = -10f * max(0f, s)); legL = Rot(x = 10f * max(0f, s)); head = Rot(x = -12f)
            }
            "clap" -> { // hands meet in front of the chest
                val shut = abs(s2)
                right = Rot(x = -72f, y = 18f + 14f * shut); left = Rot(x = -72f, y = -18f - 14f * shut)
            }
            "bow" -> {
                val a = 0.5f + 0.5f * s
                bend = 38f * a; head = Rot(x = 12f * a)
                right = Rot(x = -40f * a, y = 30f * a); left = Rot(x = 12f * a, z = 4f)
            }
            "sit" -> {
                lift = -10f; legR = Rot(x = -88f, y = 8f); legL = Rot(x = -88f, y = -8f)
                right = Rot(x = -42f, z = -6f); left = Rot(x = -42f, z = 6f); head = Rot(x = 4f, y = 24f * s)
            }
            "point" -> { // straight out at shoulder height, tapping; other hand on the hip
                right = Rot(x = -86f + 5f * max(0f, s2), y = -38f); left = Rot(x = -8f, z = 28f); head = Rot(y = -16f)
            }
            "shrug" -> {
                val up = max(0f, s)
                right = Rot(x = -30f, z = -22f - 10f * up); left = Rot(x = -30f, z = 22f + 10f * up); head = Rot(z = 10f * s)
            }
            "facepalm" -> { // hand to the forehead, head shaking
                right = Rot(x = -135f, y = 34f); left = Rot(z = 5f); head = Rot(x = 16f, y = 8f * s)
            }
        }
        return Frame(mapOf(PartName.HEAD to head, PartName.BODY to Rot(), PartName.RIGHT_ARM to right, PartName.LEFT_ARM to left,
            PartName.RIGHT_LEG to legR, PartName.LEFT_LEG to legL), lift, bend, yaw)
    }
}

/** One textured face of the model, in screen space, ready to sort and draw. */
internal class ScreenFace(val pts: FloatArray, val uv: FloatArray, val depth: Float, val side: Side)

/**
 * Puts the posed model on screen with a fixed camera (turned [camYaw], looking down [camPitch]),
 * orthographic so it reads like an inventory icon. Faces turned away are dropped; the rest come back
 * far to near.
 */
internal fun projectFaces(model: SkinModel, frame: EmotePose.Frame, cx: Float, feetY: Float, scale: Float,
                          camYaw: Float = -25f, camPitch: Float = 10f): List<ScreenFace> {
    val cam = Mat4.rotX(camPitch) * Mat4.rotY(camYaw + frame.yaw) * Mat4.translate(0f, frame.lift, 0f)
    val hip = Mat4.translate(0f, 12f, 0f) * Mat4.rotX(frame.bend) * Mat4.translate(0f, -12f, 0f)
    val out = ArrayList<ScreenFace>(160)
    for (part in model.parts) {
        val upper = part.name != PartName.RIGHT_LEG && part.name != PartName.LEFT_LEG
        val m = partMatrix(if (upper) cam * hip else cam, part, frame.parts.getValue(part.name))
        for (f in part.base + part.overlay) {
            val pts = FloatArray(8); var z = 0f
            f.corners.forEachIndexed { i, c ->
                val p = m.transform(c)
                pts[i * 2] = cx + p[0] * scale; pts[i * 2 + 1] = feetY - p[1] * scale; z += p[2]
            }
            val cross = (pts[2] - pts[0]) * (pts[5] - pts[3]) - (pts[3] - pts[1]) * (pts[4] - pts[2])
            if (cross <= 0f) continue
            val uv = FloatArray(8); f.uv.forEachIndexed { i, (u, v) -> uv[i * 2] = u; uv[i * 2 + 1] = v }
            out += ScreenFace(pts, uv, z / 4f, f.side)
        }
    }
    out.sortBy { it.depth }
    return out
}

private val MODEL = SkinModel.classic(false)
private val MODEL_SLIM = SkinModel.classic(true)

/** Light from the upper left of the camera: tops brightest, the far side darkest. */
private fun light(side: Side): Float = when (side) {
    Side.TOP -> 1f; Side.FRONT -> 0.86f; Side.LEFT -> 0.66f; Side.RIGHT -> 0.66f; Side.BACK -> 0.6f; Side.BOTTOM -> 0.45f
}

private val PAINTS = Side.entries.associateWith { side ->
    val k = (255 * light(side)).toInt().coerceIn(0, 255)
    Paint().apply { isFilterBitmap = false; isAntiAlias = false; colorFilter = LightingColorFilter(android.graphics.Color.rgb(k, k, k), 0) }
}

/**
 * The player in [skin] doing emote [id], in 3D with a soft shadow on the ground under their feet.
 * [phase] 0.25 gives a still picture.
 */
@Composable
fun EmoteFigure(id: String, skin: Bitmap, slim: Boolean, modifier: Modifier = Modifier, phase: () -> Float = { 0.25f }) {
    Canvas(modifier) { figure(id, skin, slim, phase()) }
}

private fun DrawScope.figure(id: String, skin: Bitmap, slim: Boolean, phase: Float) {
    val frame = EmotePose.at(id, phase)
    val scale = size.height / 45f
    val cx = size.width / 2f; val feetY = size.height - 4f * scale
    // the shadow: smaller and fainter the higher the player is off the ground
    val up = frame.lift.coerceAtLeast(0f)
    val k = 1f / (1f + up * 0.12f)
    val rx = 9.5f * scale * k; val ry = 2.6f * scale * k
    drawOval(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.55f * k), Color.Transparent), Offset(cx, feetY), rx),
        Offset(cx - rx, feetY - ry), Size(rx * 2, ry * 2))
    val faces = projectFaces(if (slim) MODEL_SLIM else MODEL, frame, cx, feetY, scale)
    val m = Matrix(); val src = FloatArray(6); val dst = FloatArray(6); val r = Rect(); val rf = RectF()
    drawIntoCanvas { c ->
        val nc = c.nativeCanvas
        for (f in faces) {
            src[0] = f.uv[0]; src[1] = f.uv[1]; src[2] = f.uv[2]; src[3] = f.uv[3]; src[4] = f.uv[6]; src[5] = f.uv[7]
            dst[0] = f.pts[0]; dst[1] = f.pts[1]; dst[2] = f.pts[2]; dst[3] = f.pts[3]; dst[4] = f.pts[6]; dst[5] = f.pts[7]
            if (!m.setPolyToPoly(src, 0, dst, 0, 3)) continue
            val u0 = minOf(f.uv[0], f.uv[4]); val v0 = minOf(f.uv[1], f.uv[5]); val u1 = maxOf(f.uv[0], f.uv[4]); val v1 = maxOf(f.uv[1], f.uv[5])
            r.set(u0.toInt(), v0.toInt(), u1.toInt(), v1.toInt()); rf.set(u0, v0, u1, v1)
            if (r.isEmpty) continue
            nc.save(); nc.concat(m); nc.drawBitmap(skin, r, rf, PAINTS.getValue(f.side)); nc.restore()
        }
    }
}

/** A plain stand-in skin while the player's own one loads (or when there is none): no one's art, just colours. */
fun plainSkin(): Bitmap {
    val b = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
    fun fill(x: Int, y: Int, w: Int, h: Int, c: Int) { for (i in x until x + w) for (j in y until y + h) b.setPixel(i, j, c) }
    val face = 0xFFE3C9A8.toInt(); val hair = 0xFF4A3A2C.toInt(); val shirt = 0xFF3E7CC0.toInt(); val pants = 0xFF2E3A52.toInt()
    fill(0, 0, 32, 16, face); fill(8, 0, 8, 8, hair); fill(0, 8, 32, 2, hair); fill(24, 8, 8, 6, hair)  // head: hair on top and back
    fill(9, 12, 2, 1, 0xFF20242C.toInt()); fill(13, 12, 2, 1, 0xFF20242C.toInt())                        // eyes
    fill(16, 16, 24, 16, shirt); fill(40, 16, 16, 16, shirt); fill(40, 26, 16, 6, face)                  // body, right arm + hand
    fill(32, 48, 16, 16, shirt); fill(32, 58, 16, 6, face)                                              // left arm + hand
    fill(0, 16, 16, 16, pants); fill(16, 48, 16, 16, pants)                                             // legs
    return b
}

/** A skin bitmap the canvas can draw (skins are read without premultiplied alpha). */
fun drawableSkin(src: Bitmap): Bitmap {
    if (src.isPremultiplied) return src
    val px = IntArray(src.width * src.height); src.getPixels(px, 0, src.width, 0, 0, src.width, src.height)
    return Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888).also { it.setPixels(px, 0, it.width, 0, 0, it.width, it.height) }
}
