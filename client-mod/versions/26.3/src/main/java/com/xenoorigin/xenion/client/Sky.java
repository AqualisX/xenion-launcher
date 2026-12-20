package com.xenoorigin.xenion.client;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Beautiful sky: nicer sky colours, sunsets and stars ("sky_colors"), and a skybox drawn over the
 * sky dome ("skybox"). The skybox pictures are made here in code, so nothing is downloaded.
 * Only this phone's picture changes; the world and the server are untouched.
 */
public final class Sky {
    private Sky() {}

    // ---------------------------------------------------------------- colours

    // Self-check counters: how often the game reached each hook (shown when a setting is switched).
    static volatile long seenSky, seenDisc, seenFog, drawnBox;
    static volatile String boxProblem = "";

    /** Called after the game filled in this frame's sky values. */
    public static void adjust(SkyRenderState s) {
        seenSky++;
        if (!AqualisConfig.on("sky_colors")) return;
        int sky = palette(argb(s.skyColor), AqualisConfig.str("sky_palette", "vivid"));
        s.skyColor = new org.joml.Vector3f((sky >> 16 & 255) / 255f, (sky >> 8 & 255) / 255f, (sky & 255) / 255f);
        lastSky = sky;
        int sun = sunset(argb(s.sunriseAndSunsetColor), AqualisConfig.str("sky_sunset", "strong"));
        s.sunriseAndSunsetColor = new org.joml.Vector4f((sun >> 16 & 255) / 255f, (sun >> 8 & 255) / 255f, (sun & 255) / 255f, (sun >>> 24) / 255f);
        if ("bright".equals(AqualisConfig.str("sky_stars", "bright"))) {
            s.starBrightness = Math.min(1f, s.starBrightness * 2.2f);
        }
    }

    /** The fog colour (RGBA 0..1, changed in place) gets the same look, outdoors in the overworld only. */
    public static void fog(Vector4f c, net.minecraft.client.Camera camera, net.minecraft.client.multiplayer.ClientLevel level) {
        seenFog++;
        if (!AqualisConfig.on("sky_colors") || c == null || level == null) return;
        if (camera.getFluidInCamera() != net.minecraft.world.level.material.FogType.ATMOSPHERIC) return;
        if (level.dimensionType().skybox() != net.minecraft.world.level.dimension.DimensionType.Skybox.OVERWORLD) return;
        int argb = 0xFF000000 | to255(c.x) << 16 | to255(c.y) << 8 | to255(c.z);
        int out = palette(argb, AqualisConfig.str("sky_palette", "vivid"));
        if (lastSky != 0) out = mix(out, lastSky, 0.55f); // haze leans to the sky colour
        c.set((out >> 16 & 255) / 255f, (out >> 8 & 255) / 255f, (out & 255) / 255f, c.w);
    }

    private static volatile int lastSky;

    static int mix(int a, int b, float t) {
        int r = Math.round((a >> 16 & 255) * (1 - t) + (b >> 16 & 255) * t);
        int g = Math.round((a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t);
        int l = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | r << 16 | g << 8 | l;
    }

    /** 26.3 keeps sky colours as float vectors; Aqualis' colour maths works on 0xAARRGGBB. */
    private static int argb(org.joml.Vector3fc c) { return 0xFF000000 | to255(c.x()) << 16 | to255(c.y()) << 8 | to255(c.z()); }
    private static int argb(org.joml.Vector4fc c) { return to255(c.w()) << 24 | to255(c.x()) << 16 | to255(c.y()) << 8 | to255(c.z()); }

    private static int to255(float v) { return Math.max(0, Math.min(255, Math.round(v * 255f))); }

    /** A short message on screen when a sky setting is switched, so you know the game got it. */
    public static void announce(String key) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui == null || mc.level == null || Demo.active()) return;
        String msg = null;
        if (key.equals("sky_colors")) msg = AqualisConfig.on(key) ? "Sky colours on" : "Sky colours off";
        else if (key.equals("skybox")) {
            if (!AqualisConfig.on(key)) msg = "Skybox off";
            else if (mc.level.dimensionType().skybox() != net.minecraft.world.level.dimension.DimensionType.Skybox.OVERWORLD) msg = "Skybox on: shows in the Overworld";
            else if ("night".equals(AqualisConfig.str("skybox_show", "always")) && night(mc.level.getDefaultClockTime()) < 0.5f) msg = "Skybox on: shows when night falls";
            else msg = "Skybox on";
        }
        if (msg != null) mc.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.literal(msg), false);
        if (!AqualisConfig.on(key)) return;
        // two seconds later: report what the game actually did
        long sky0 = seenSky, disc0 = seenDisc, fog0 = seenFog, box0 = drawnBox;
        Thread t = new Thread(() -> {
            try { Thread.sleep(2000); } catch (InterruptedException ignored) { return; }
            mc.execute(() -> {
                if (mc.gui == null || mc.level == null) return;
                String r = "Check: sky " + yes(seenSky > sky0) + ", dome " + yes(seenDisc > disc0) + ", fog " + yes(seenFog > fog0);
                if (key.equals("skybox")) r += ", picture " + (drawnBox > box0 ? "drawn" : boxProblem.isEmpty() ? "not drawn" : boxProblem);
                mc.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.literal(r), false);
                com.mojang.logging.LogUtils.getLogger().info("[Aqualis sky] {} (sky {} dome {} fog {} box {})", r, seenSky, seenDisc, seenFog, drawnBox);
            });
        }, "Aqualis sky check");
        t.setDaemon(true);
        t.start();
    }

    private static String yes(boolean b) { return b ? "OK" : "NO"; }

    /** Changes one sky colour (ARGB) to the chosen look. Public for tests. */
    public static int palette(int argb, String look) {
        float[] hsv = hsv(argb);
        switch (look) {
            case "pastel":
                hsv[0] = mixHue(hsv[0], 0.75f, 0.3f); hsv[1] *= 0.45f; hsv[2] = Math.min(1f, hsv[2] * 1.12f + 0.06f); break;
            case "deep":
                hsv[0] = mixHue(hsv[0], 0.66f, 0.35f); hsv[1] = Math.min(1f, hsv[1] * 1.9f + 0.1f); hsv[2] *= 0.7f; break;
            case "aqua":
                hsv[0] = mixHue(hsv[0], 0.50f, 0.7f); hsv[1] = Math.min(1f, hsv[1] * 1.8f + 0.08f); break;
            default: // vivid
                hsv[0] = mixHue(hsv[0], 0.60f, 0.4f); hsv[1] = Math.min(1f, hsv[1] * 2.4f + 0.12f); hsv[2] *= 0.82f; break;
        }
        return (argb & 0xFF000000) | rgb(hsv);
    }

    /** Sunrise/sunset glow (ARGB, alpha = how strong). Public for tests. */
    public static int sunset(int argb, String how) {
        int a = argb >>> 24;
        float[] hsv = hsv(argb);
        switch (how) {
            case "soft": a = a * 6 / 10; hsv[1] *= 0.8f; break;
            case "normal": break;
            default: a = Math.min(230, a * 13 / 10 + 8); hsv[1] = Math.min(1f, hsv[1] * 1.1f); break; // strong
        }
        if (a == 0) return argb & 0x00FFFFFF;
        return (a << 24) | rgb(hsv);
    }

    // ---------------------------------------------------------------- skybox

    private static final int SLICES = 48, STACKS = 20;
    private static final float RADIUS = 100f;
    /** Lowest and highest elevation drawn (radians): a little below the horizon to the top. */
    private static final float LOW = (float) Math.toRadians(-8), HIGH = (float) Math.toRadians(90);

    private static GpuBuffer dome;
    private static int domeQuads;
    private static DynamicTexture texture;
    private static String textureStyle = "";
    private static volatile NativeImage pending;
    private static volatile String pendingStyle = "";
    private static volatile boolean making;
    private static float fade;
    private static long lastFrame;

    private static boolean prepared;

    /**
     * 26.3: textures and buffers may only be made while no render pass is open, so this runs just
     * before the game opens its sky pass. drawSkybox then only draws.
     */
    public static void prepare() {
        prepared = false;
        try {
            if (Minecraft.getInstance().level == null) return;
            if (dome == null) buildDome();
            if (white == null) {
                NativeImage img = new NativeImage(1, 1, false);
                img.setPixel(0, 0, 0xFFFFFFFF);
                white = new DynamicTexture(() -> "aqualis sky tint", img);
            }
            if (AqualisConfig.on("skybox")) ready(AqualisConfig.str("skybox_style", "aurora"));
            prepared = true;
        } catch (Throwable e) {
            com.mojang.logging.LogUtils.getLogger().warn("[Aqualis sky] prepare failed", e);
        }
    }

    /**
     * Draws the skybox over the sky dome (overworld only). Render thread.
     * 26.3: runs inside the game's own sky pass, so it draws into [pass] instead of opening a second one.
     */
    public static void drawSkybox(RenderPass pass) {
        seenDisc++;
        if (!prepared) return;
        if (AqualisConfig.on("sky_colors")) {
            try { drawTint(pass); } catch (Throwable e) { com.mojang.logging.LogUtils.getLogger().warn("[Aqualis sky] tint failed", e); }
        }
        if (!AqualisConfig.on("skybox")) { fade = 0; return; }
        try {
            drawSkyboxNow(pass);
        } catch (Throwable e) {
            boxProblem = "error " + e.getClass().getSimpleName();
            com.mojang.logging.LogUtils.getLogger().warn("[Aqualis sky] skybox failed", e);
        }
    }

    private static void drawSkyboxNow(RenderPass pass) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        String style = AqualisConfig.str("skybox_style", "aurora");
        if (texture == null || !style.equals(textureStyle)) { /* made in prepare(), outside the pass */ if (boxProblem.isEmpty() || boxProblem.startsWith("making")) boxProblem = "making the picture"; return; }

        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 0f : Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        float want = strength(mc);
        fade += (want - fade) * Math.min(1f, dt * 2f); // eases in and out over about half a second
        if (fade < 0.01f) { boxProblem = "faded out (" + Math.round(want * 100) + "%)"; return; }

        if (dome == null) buildDome();
        float turn = "on".equals(AqualisConfig.str("skybox_motion", "on"))
                ? (float) ((mc.level.getGameTime() % 72000L) / 72000.0 * Math.PI * 2) : 0f;
        Matrix4f view = new Matrix4f(RenderSystem.getModelViewMatrixCopy()).rotateY(turn);
        GpuBufferSlice transform = RenderSystem.getDynamicUniforms()
                .writeTransform(view, new Vector4f(1f, 1f, 1f, fade), new Vector3f(), new Matrix4f());
        RenderSystem.AutoStorageIndexBuffer quads = RenderSystem.getSequentialBuffer(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS);
        GpuBuffer indices = quads.getBuffer(domeQuads * 6);
        pass.pushDebugGroup(() -> "Aqualis skybox");
        pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.END_SKY)); // textured, see-through, no depth: what a sky needs
        pass.setUniform("DynamicTransforms", transform);
        pass.setUniform("Sampler0", texture.getTextureView(), texture.getSampler());
        pass.setVertexBuffer(0, dome.slice());
        pass.setIndexBuffer(indices, quads.type());
        pass.drawIndexed(domeQuads * 6, 1, 0, 0, 0);
        pass.popDebugGroup();
        drawnBox++;
        boxProblem = "";
    }

    private static DynamicTexture white;

    /** A soft layer of the chosen sky colour over the pale haze above the horizon. */
    private static void drawTint(RenderPass pass) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || lastSky == 0) return;
        if (mc.level.dimensionType().skybox() != net.minecraft.world.level.dimension.DimensionType.Skybox.OVERWORLD) return;
        if (dome == null) buildDome();
        if (white == null) return;
        int c = mix(lastSky, 0xFFFFFFFF, 0.12f);
        float rain = mc.level.getRainLevel(1f);
        GpuBufferSlice transform = RenderSystem.getDynamicUniforms().writeTransform(
                new Matrix4f(RenderSystem.getModelViewMatrixCopy()),
                new Vector4f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 0.7f * (1f - rain * 0.8f)),
                new Vector3f(), new Matrix4f());
        RenderSystem.AutoStorageIndexBuffer quads = RenderSystem.getSequentialBuffer(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS);
        GpuBuffer indices = quads.getBuffer(domeQuads * 6);
        pass.pushDebugGroup(() -> "Aqualis sky tint");
        pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.END_SKY)); // textured, see-through, no depth: what a sky needs
        pass.setUniform("DynamicTransforms", transform);
        pass.setUniform("Sampler0", white.getTextureView(), white.getSampler());
        pass.setVertexBuffer(0, dome.slice());
        pass.setIndexBuffer(indices, quads.type());
        pass.drawIndexed(domeQuads * 6, 1, 0, 0, 0);
        pass.popDebugGroup();
    }

    /** How much of the skybox shows now: 0..1. "night" fades it out by day and in rain. */
    static float strength(Minecraft mc) {
        float rain = mc.level.getRainLevel(1f);
        if (!"night".equals(AqualisConfig.str("skybox_show", "always"))) return 1f - rain * 0.7f;
        return night(mc.level.getDefaultClockTime()) * (1f - rain);
    }

    /** 0 in full day, 1 in full night, smooth at dusk and dawn. Public for tests. */
    public static float night(long dayTime) {
        double t = Math.floorMod(dayTime, 24000L) / 24000.0;
        double f = t - 0.25;
        f = f - Math.floor(f);
        double light = Math.cos(f * Math.PI * 2) * 2 + 0.5; // the game's own daylight curve
        return (float) (1 - Math.max(0, Math.min(1, light)));
    }

    /** The picture for this style is on the GPU (makes it in the background the first time). */
    private static boolean ready(String style) {
        NativeImage img = pending;
        if (img != null && pendingStyle.equals(style)) {
            pending = null;
            if (texture == null) {
                texture = new Smooth(img);
            } else {
                texture.setPixels(img);
                texture.upload();
            }
            textureStyle = style;
        } else if (img != null) {
            pending = null;
            img.close(); // made for a style the player has already left
        }
        if (style.equals(textureStyle)) return true;
        if (!making) {
            making = true;
            Thread t = new Thread(() -> {
                try {
                    NativeImage made = new NativeImage(SkyArt.W, SkyArt.H, false);
                    int[] px = SkyArt.make(style);
                    for (int y = 0; y < SkyArt.H; y++)
                        for (int x = 0; x < SkyArt.W; x++) made.setPixel(x, y, px[y * SkyArt.W + x]);
                    pendingStyle = style;
                    pending = made;
                } catch (Throwable e) {
                    boxProblem = "picture failed " + e.getClass().getSimpleName();
                } finally {
                    making = false;
                }
            }, "Aqualis sky");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            t.start();
        }
        return false;
    }

    /** A dome of quads with the picture wrapped round it (equirectangular). Fades out at the horizon. */
    private static void buildDome() {
        domeQuads = SLICES * STACKS;
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(domeQuads * 4 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
            BufferBuilder b = new BufferBuilder(bytes, com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (int j = 0; j < STACKS; j++) {
                float e0 = LOW + (HIGH - LOW) * j / STACKS, e1 = LOW + (HIGH - LOW) * (j + 1) / STACKS;
                for (int i = 0; i < SLICES; i++) {
                    float a0 = (float) (Math.PI * 2 * i / SLICES), a1 = (float) (Math.PI * 2 * (i + 1) / SLICES);
                    vertex(b, a0, e0); vertex(b, a1, e0); vertex(b, a1, e1); vertex(b, a0, e1); // inward-facing: seen from inside
                }
            }
            try (MeshData mesh = b.buildOrThrow()) {
                dome = RenderSystem.getDevice().createBuffer(() -> "Aqualis skybox dome", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
            }
        }
    }

    private static final class Smooth extends DynamicTexture {
        Smooth(NativeImage img) {
            super(() -> "aqualis skybox", img);
            this.sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR);
        }
    }

    private static void vertex(BufferBuilder b, float az, float el) {
        float c = (float) Math.cos(el);
        float x = (float) Math.cos(az) * c * RADIUS, y = (float) Math.sin(el) * RADIUS, z = (float) Math.sin(az) * c * RADIUS;
        float u = (float) (az / (Math.PI * 2)), v = (float) (0.5 - el / Math.PI);
        float deg = (float) Math.toDegrees(el);
        float alpha = Math.max(0f, Math.min(1f, (deg + 4f) / 22f)); // see the game's fog at the horizon
        b.addVertex(x, y, z).setUv(u, v).setColor(((int) (alpha * 255) << 24) | 0xFFFFFF);
    }

    // ---------------------------------------------------------------- colour helpers

    static float[] hsv(int argb) {
        float r = (argb >> 16 & 255) / 255f, g = (argb >> 8 & 255) / 255f, bl = (argb & 255) / 255f;
        float max = Math.max(r, Math.max(g, bl)), min = Math.min(r, Math.min(g, bl)), d = max - min;
        float h = 0f;
        if (d > 0) {
            if (max == r) h = ((g - bl) / d) / 6f;
            else if (max == g) h = ((bl - r) / d + 2f) / 6f;
            else h = ((r - g) / d + 4f) / 6f;
            if (h < 0) h += 1f;
        }
        return new float[] { h, max == 0 ? 0 : d / max, max };
    }

    static int rgb(float[] hsv) {
        float h = ((hsv[0] % 1f) + 1f) % 1f * 6f, s = Math.max(0, Math.min(1, hsv[1])), v = Math.max(0, Math.min(1, hsv[2]));
        int i = (int) Math.floor(h);
        float f = h - i, p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f));
        float r, g, b;
        switch (i % 6) {
            case 0: r = v; g = t; b = p; break;
            case 1: r = q; g = v; b = p; break;
            case 2: r = p; g = v; b = t; break;
            case 3: r = p; g = q; b = v; break;
            case 4: r = t; g = p; b = v; break;
            default: r = v; g = p; b = q; break;
        }
        return Math.round(r * 255) << 16 | Math.round(g * 255) << 8 | Math.round(b * 255);
    }

    /** Moves hue h toward target by amount, the short way round the colour wheel. */
    static float mixHue(float h, float target, float amount) {
        float d = target - h;
        if (d > 0.5f) d -= 1f;
        if (d < -0.5f) d += 1f;
        float r = h + d * amount;
        return r < 0 ? r + 1 : r % 1f;
    }
}
