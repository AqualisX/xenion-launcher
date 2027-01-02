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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil

/**
 * Our own liquid glass. Whatever is drawn under [glassBackdrop] is kept as a picture the phone's GPU
 * already has. One small blurred copy of it is made for all the glass on the screen, and each
 * [liquidGlass] panel draws the part behind it, bent at the rim like a thick piece of glass, with the
 * colours splitting slightly and a light running round the edge. The bending is a small GPU program
 * (Android 13+); Android 12 gets the blur and the edge light, and "Solid" draws a plain panel with no
 * cost at all.
 *
 * The world behind moves all the time while the page on the glass stands still, so a new picture of it
 * only goes into the layers the panels already show ([moved]): nothing on the page is drawn again.
 */
@Stable
class GlassBackdrop {
    /** The world as it is, and the small blurred copy the glass shows. */
    private var world: GraphicsLayer? = null
    private var soft: GraphicsLayer? = null
    private var worldSize = Size.Zero
    private var density: Density = Density(1f)
    /** True once there is something to show behind the glass. */
    internal var ready by mutableStateOf(false)
        private set
    internal var at = Offset.Zero
        set(v) { if (v != field) { field = v; panes.forEach { it.show() } } }
    private val panes = LinkedHashSet<GlassNode>()

    /** How far the glass blurs, in pixels of the screen; the same for every panel. */
    internal var blur = -1f
        set(v) { if (v != field) { field = v; soften() } }
    /** How many times smaller the blurred copy is: the softer the glass, the less there is to keep. */
    internal val smaller: Int get() = Softness.smaller(blur)

    internal fun add(p: GlassNode) { panes += p }
    internal fun remove(p: GlassNode) { panes -= p }

    internal fun open(c: androidx.compose.ui.graphics.GraphicsContext) { world = c.createGraphicsLayer(); soft = c.createGraphicsLayer() }
    internal fun close(c: androidx.compose.ui.graphics.GraphicsContext) {
        ready = false
        world?.let { c.releaseGraphicsLayer(it) }; soft?.let { c.releaseGraphicsLayer(it) }
        world = null; soft = null; worldSize = Size.Zero
    }

    /** Keeps what [draw] draws, and shows it; false when it can't be kept (a screen capture draws without the GPU). */
    internal fun keep(scope: ContentDrawScope): Boolean {
        val l = world ?: return false
        worldSize = scope.size; density = scope
        with(scope) { l.record { scope.drawContent() } }
        scope.drawLayer(l)
        moved()
        if (!ready) ready = true
        return true
    }

    /** Call when the world behind has a new picture: the glass over it shows it. */
    fun moved() { soften(); panes.forEach { it.show() } }

    private fun soften() {
        val l = world ?: return; val s = soft ?: return
        if (worldSize.minDimension < 1f || blur < 0f) return
        val k = smaller
        s.record(density, LayoutDirection.Ltr, IntSize(ceil(worldSize.width / k).toInt(), ceil(worldSize.height / k).toInt())) { scale(1f / k, Offset.Zero) { drawLayer(l) } }
        if (madeFor != blur || s.renderEffect == null) {
            madeFor = blur
            val b = blur / k
            s.clip = true
            s.renderEffect = if (b >= 0.4f) android.graphics.RenderEffect.createBlurEffect(b, b, Shader.TileMode.CLAMP).asComposeRenderEffect() else null
        }
    }
    private var madeFor = -1f

    /** Draws the part of the world behind something whose corner is at [from] on the screen. */
    internal fun behind(scope: DrawScope, from: Offset) {
        val s = soft ?: return
        with(scope) { translate(at.x - from.x, at.y - from.y) { scale(smaller.toFloat(), Offset.Zero) { drawLayer(s) } } }
    }
}

/** How small the blurred copy of the world can be before you could tell. */
internal object Softness {
    fun smaller(blur: Float): Int = when { blur >= 20f -> 4; blur >= 8f -> 2; else -> 1 }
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
    override fun onAttach() { state.open(requireGraphicsContext()) }
    override fun onDetach() { state.close(requireGraphicsContext()) }
    override fun onGloballyPositioned(coordinates: LayoutCoordinates) { state.at = coordinates.positionInRoot() }
    override fun ContentDrawScope.draw() {
        // drawn into a plain picture (a screen capture) rather than on the screen: no GPU layers there
        if (!drawContext.canvas.nativeCanvas.isHardwareAccelerated || !state.keep(this)) drawContent()
    }
}

/** A panel of glass with rounded corners of [radius]; [weight] scales the bend (small things bend less). */
fun Modifier.liquidGlass(state: GlassBackdrop, radius: Dp, weight: Float = 1f, tintTimes: Float = 1f): Modifier =
    this then GlassElement(state, radius, weight, tintTimes)

private data class GlassElement(val state: GlassBackdrop, val radius: Dp, val weight: Float, val tintTimes: Float) : ModifierNodeElement<GlassNode>() {
    override fun create() = GlassNode(state, radius, weight, tintTimes)
    override fun update(node: GlassNode) { node.move(state); node.radius = radius; node.weight = weight; node.tintTimes = tintTimes; node.stale() }
    override fun InspectorInfo.inspectableProperties() { name = "liquidGlass" }
}

internal class GlassNode(var state: GlassBackdrop, var radius: Dp, var weight: Float, var tintTimes: Float) :
    Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    private var layer: GraphicsLayer? = null
    private var at = Offset.Zero
    private var made: Any? = null
    private var effect: RenderEffect? = null
    private var shape: Path? = null
    private var shapeFor: Any? = null
    /** The size of the pane, and the pixels in a dp, as last drawn. */
    private var pane = IntSize.Zero
    private var density: Density = Density(1f)

    fun stale() { made = null }
    fun move(to: GlassBackdrop) { if (to !== state) { state.remove(this); state = to; to.add(this) } }
    override fun onAttach() { layer = requireGraphicsContext().createGraphicsLayer(); state.add(this) }
    override fun onDetach() { state.remove(this); layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }; layer = null; made = null; pane = IntSize.Zero }
    override fun onGloballyPositioned(coordinates: LayoutCoordinates) { val p = coordinates.positionInRoot(); if (p != at) { at = p; show() } }

    /** Puts what is behind the pane now into the layer it shows. */
    fun show() {
        val own = layer ?: return
        if (pane.width > 0 && pane.height > 0) own.record(density, LayoutDirection.Ltr, pane) { state.behind(this, at) }
    }

    override fun ContentDrawScope.draw() {
        val r = minOf(radius.toPx(), size.minDimension / 2)
        val light = Xc.light
        val look = GlassLook.of(Xc.glass, Xc.blurDp, (Xc.tint * tintTimes).coerceIn(0.05f, 0.98f))
        val base = androidx.compose.ui.graphics.lerp(Xc.sPanel.value, Color.White, Xc.sLight.value)
        val outline = path(size, r)
        val own = layer
        if (Xc.glass == GlassKind.SOLID || !state.ready || own == null || size.minDimension < 2f ||
            !drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
            drawPath(outline, base.copy(alpha = if (Xc.glass == GlassKind.SOLID) 1f else 0.86f))
            edge(r, light, look.shine)
        } else {
            val bent = glassBends && look.bend > 0f
            val key = listOf(size, r, look, base, density, weight)
            if (key != made) { made = key; effect = if (bent) bend(size, r, look, base, density) else null }
            this@GlassNode.density = Density(density, fontScale)
            pane = IntSize(ceil(size.width).toInt(), ceil(size.height).toInt())
            state.blur = look.blur * density
            show()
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

    @androidx.annotation.RequiresApi(33)
    private fun bend(size: Size, r: Float, look: GlassLook, base: Color, dp: Float): RenderEffect {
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
        return android.graphics.RenderEffect.createRuntimeShaderEffect(s, "content").asComposeRenderEffect()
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
