package com.xenoorigin.xenion.ui

import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil

/**
 * Our own liquid glass. Whatever is drawn under [glassBackdrop] is kept as a picture the phone's GPU
 * already has; each [liquidGlass] panel draws the part behind it again, blurred a little and bent at
 * the rim like a thick piece of glass, with the colours splitting slightly and a light running round
 * the edge. The bending is a small GPU program (Android 13+); Android 12 gets the blur and the edge
 * light, and "Solid" draws a plain panel with no cost at all.
 */
@Stable
class GlassBackdrop {
    internal var layer by mutableStateOf<GraphicsLayer?>(null)
    internal var at by mutableStateOf(Offset.Zero)
    /** counts the 3D world's pictures: a panel that reads it draws its part of the world again */
    internal var tick by androidx.compose.runtime.mutableIntStateOf(0)
    /** Call after the world behind has a new picture. */
    fun moved() { tick++ }
}

/** What one kind of glass does; lengths in dp. */
internal data class GlassLook(val blur: Float, val bezel: Float, val bend: Float, val split: Float, val vivid: Float, val tint: Float, val shine: Float) {
    companion object {
        /** [blurDp] and [tint] are the player's own sliders. */
        fun of(kind: GlassKind, blurDp: Int, tint: Float): GlassLook = when (kind) {
            GlassKind.LIQUID -> GlassLook(blurDp.toFloat(), 22f, 34f, 0.09f, 1.3f, tint, 0.85f)
            GlassKind.CLEAR -> GlassLook(blurDp * 0.2f, 24f, 40f, 0.12f, 1.25f, tint * 0.66f, 1f)
            GlassKind.FROSTED -> GlassLook(blurDp * 1.8f + 8f, 0f, 0f, 0f, 1.15f, tint, 0.45f)
            GlassKind.SOLID -> GlassLook(0f, 0f, 0f, 0f, 1f, 1f, 0.35f)
        }
    }
}

/** Marks what is seen through the glass (the world behind the app). */
fun Modifier.glassBackdrop(state: GlassBackdrop): Modifier = this then BackdropElement(state)

private data class BackdropElement(val state: GlassBackdrop) : ModifierNodeElement<BackdropNode>() {
    override fun create() = BackdropNode(state)
    override fun update(node: BackdropNode) { node.state = state }
    override fun InspectorInfo.inspectableProperties() { name = "glassBackdrop" }
}

private class BackdropNode(var state: GlassBackdrop) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    override fun onAttach() { state.layer = requireGraphicsContext().createGraphicsLayer() }
    override fun onDetach() {
        state.layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        state.layer = null
    }
    override fun onGloballyPositioned(coordinates: LayoutCoordinates) { state.at = coordinates.positionInRoot() }
    override fun ContentDrawScope.draw() {
        val l = state.layer
        // drawn into a plain picture (a screen capture) rather than on the screen: no GPU layers there
        if (l == null || !drawContext.canvas.nativeCanvas.isHardwareAccelerated) { drawContent(); return }
        l.record { this@draw.drawContent() }
        drawLayer(l)
    }
}

/** A panel of glass with rounded corners of [radius]; [weight] scales the bend (small things bend less). */
fun Modifier.liquidGlass(state: GlassBackdrop, radius: Dp, weight: Float = 1f, tintTimes: Float = 1f): Modifier =
    this then GlassElement(state, radius, weight, tintTimes)

private data class GlassElement(val state: GlassBackdrop, val radius: Dp, val weight: Float, val tintTimes: Float) : ModifierNodeElement<GlassNode>() {
    override fun create() = GlassNode(state, radius, weight, tintTimes)
    override fun update(node: GlassNode) { node.state = state; node.radius = radius; node.weight = weight; node.tintTimes = tintTimes; node.stale() }
    override fun InspectorInfo.inspectableProperties() { name = "liquidGlass" }
}

private class GlassNode(var state: GlassBackdrop, var radius: Dp, var weight: Float, var tintTimes: Float) :
    Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    private var layer: GraphicsLayer? = null
    private var at by mutableStateOf(Offset.Zero)
    private var made: Any? = null
    private var effect: RenderEffect? = null
    private var shape: Path? = null
    private var shapeFor: Any? = null

    fun stale() { made = null }
    override fun onAttach() { layer = requireGraphicsContext().createGraphicsLayer() }
    override fun onDetach() { layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }; layer = null; made = null }
    override fun onGloballyPositioned(coordinates: LayoutCoordinates) { at = coordinates.positionInRoot() }

    override fun ContentDrawScope.draw() {
        val r = minOf(radius.toPx(), size.minDimension / 2)
        val light = Xc.light
        val look = GlassLook.of(Xc.glass, Xc.blurDp, (Xc.tint * tintTimes).coerceIn(0.05f, 0.98f))
        val base = if (light) Color.White else Xc.sPanel.value
        val outline = path(size, r)
        val src = state.layer
        val own = layer
        if (Xc.glass == GlassKind.SOLID || src == null || own == null || size.minDimension < 2f ||
            !drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
            drawPath(outline, base.copy(alpha = if (Xc.glass == GlassKind.SOLID) 1f else 0.86f))
            edge(r, light, look.shine)
        } else {
            val bent = glassBends && look.bend > 0f
            val key = listOf(size, r, look, base, density, weight)
            if (key != made) { made = key; effect = effect(size, r, look, base, density, bent) }
            state.tick.let { }
            own.record(IntSize(ceil(size.width).toInt(), ceil(size.height).toInt())) {
                translate(state.at.x - at.x, state.at.y - at.y) { drawLayer(src) }
            }
            own.renderEffect = effect
            clipPath(outline) {
                drawLayer(own)
                if (!bent) drawRect(base.copy(alpha = look.tint))
            }
            if (!bent) edge(r, light, look.shine)
        }
        drawContent()
    }

    private fun path(size: Size, r: Float): Path {
        val k = size to r
        val p = shape
        if (p != null && shapeFor == k) return p
        return Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(r))) }.also { shape = it; shapeFor = k }
    }

    /** The light along the edge where the GPU program can't draw it: brightest at the top left. */
    private fun ContentDrawScope.edge(r: Float, light: Boolean, shine: Float) {
        val w = 1.dp.toPx()
        val c = if (light) Color.Black else Color.White
        val a = if (light) 0.12f else 0.34f * shine
        drawRoundRect(
            Brush.linearGradient(0f to c.copy(alpha = a), 0.45f to c.copy(alpha = a * 0.28f), 1f to c.copy(alpha = a * 0.55f), start = Offset.Zero, end = Offset(size.width, size.height)),
            Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(abs(r - w / 2)), style = Stroke(w),
        )
    }

    private fun effect(size: Size, r: Float, look: GlassLook, base: Color, dp: Float, bent: Boolean): RenderEffect? {
        val b = look.blur * dp
        val blur = if (b >= 0.5f) android.graphics.RenderEffect.createBlurEffect(b, b, Shader.TileMode.CLAMP) else null
        if (!bent || Build.VERSION.SDK_INT < 33) return blur?.asComposeRenderEffect()
        val s = RuntimeShader(GLASS_AGSL)
        // a thin bar keeps a flat middle: the curved edge is never more than a third of it
        val bezel = minOf(look.bezel * dp * weight, size.minDimension * 0.34f)
        s.setFloatUniform("size", size.width, size.height)
        s.setFloatUniform("radius", r)
        s.setFloatUniform("bezel", bezel)
        s.setFloatUniform("power", minOf(look.bend * dp * weight, bezel * 1.6f))
        s.setFloatUniform("split", look.split)
        s.setFloatUniform("sat", look.vivid)
        s.setFloatUniform("shine", look.shine * (if (Xc.light) 0.55f else 1f))
        s.setFloatUniform("px", dp)
        s.setFloatUniform("tint", base.red, base.green, base.blue, look.tint)
        val bend = android.graphics.RenderEffect.createRuntimeShaderEffect(s, "content")
        return (if (blur != null) android.graphics.RenderEffect.createChainEffect(bend, blur) else bend).asComposeRenderEffect()
    }
}

/** Whether this phone can run the bending program (the picture tests turn it off: a PC can't). */
internal var glassBends = Build.VERSION.SDK_INT >= 33

/**
 * The bending (AGSL). A rounded box's distance gives how far a point is into the curved edge; the
 * picture behind is read a little further in there, more and more towards the rim, red a bit less and
 * blue a bit more. Then the glass's own colour, and light from the top left along the rim.
 */
internal const val GLASS_AGSL = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float bezel;
uniform float power;
uniform float split;
uniform float sat;
uniform float shine;
uniform float px;
uniform float4 tint;

float box(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0))) - r;
}

half4 main(float2 xy) {
    float2 c = size * 0.5;
    float2 p = xy - c;
    float d = box(p, c, radius);
    float k = clamp(1.0 + d / bezel, 0.0, 1.0);
    half3 col;
    float2 n = float2(0.0);
    if (k <= 0.0) {
        col = content.eval(xy).rgb;
    } else {
        n = float2(box(p + float2(1.0, 0.0), c, radius) - box(p - float2(1.0, 0.0), c, radius),
                   box(p + float2(0.0, 1.0), c, radius) - box(p - float2(0.0, 1.0), c, radius));
        float l = length(n);
        n = l > 0.0001 ? n / l : float2(0.0);
        float2 o = -n * (1.0 - sqrt(max(0.0, 1.0 - k * k))) * power;
        col = half3(content.eval(xy + o * (1.0 - split)).r, content.eval(xy + o).g, content.eval(xy + o * (1.0 + split)).b);
    }
    half g = dot(col, half3(0.2126, 0.7152, 0.0722));
    col = mix(half3(g), col, half(sat));
    col = mix(col, half3(tint.rgb), half(tint.a));
    float rim = smoothstep(-1.5 * px, -0.4 * px, d);
    float face = dot(n, float2(-0.5525, -0.8335));
    float glow = pow(max(face, 0.0), 2.0) * 0.55 + pow(max(-face, 0.0), 3.0) * 0.26 + 0.08;
    float inner = k * k * k * 0.07 * max(face, 0.0);
    col += half3(half((rim * glow + inner) * shine));
    return half4(clamp(col, half3(0.0), half3(1.0)), 1.0);
}
"""
