package com.xenoorigin.xenion.client;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.GpuFormat;
import net.minecraft.client.renderer.BindGroupLayouts;
import java.util.Optional;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;


/**
 * Motion blur when you turn the camera: the picture is smeared along the way it moved this frame,
 * like a camera's shutter. Standing still or moving without turning draws nothing extra.
 * Drawn after the world and before your hand, so the hand stays sharp.
 */
public final class MotionBlur {
    private MotionBlur() {}

    private static final RenderPipeline PIPELINE = RenderPipeline.builder(
                    RenderPipeline.builder().withBindGroupLayout(BindGroupLayouts.GLOBALS).buildSnippet())
            .withLocation(Identifier.fromNamespaceAndPath("xenion-client", "pipeline/motion_blur"))
            .withVertexShader("core/screenquad")
            .withFragmentShader(Identifier.fromNamespaceAndPath("xenion-client", "post/motion_blur_263"))
            .withBindGroupLayout(BindGroupLayouts.IN_SAMPLER)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            // RGB only, no blend, no depth: same as before.
            .withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_COLOR))
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .build();

    private static GpuTexture copy;
    private static GpuTextureView copyView;
    private static float lastYaw, lastPitch;
    private static boolean hasLast;
    private static boolean broken;
    private static boolean slow; // FPS too low: skip the blur until it recovers
    private static long slowSince;
    /** Once off for low FPS it stays off this long, so it doesn't switch on and off every second. */
    static final long HOLD_MS = 10_000;

    /** Below this many FPS the blur turns itself off; it comes back at [ON_FPS] (a gap so it doesn't flicker). */
    static final int OFF_FPS = 30, ON_FPS = 36;
    /** Most samples per pixel. Each one reads the whole screen again, so this is what the blur costs. */
    static final int MAX_SAMPLES = 10;

    /** Called each frame just before the hand is drawn. Render thread. */
    public static void apply(Camera camera) {
        Minecraft mc = Minecraft.getInstance();
        float yaw = camera.yRot(), pitch = camera.xRot();
        float dYaw = wrap(yaw - lastYaw), dPitch = pitch - lastPitch;
        boolean first = !hasLast;
        lastYaw = yaw; lastPitch = pitch; hasLast = true;
        if (broken || first || !AqualisConfig.on("motion_blur") || mc.gui.screen() != null && mc.isPaused()) return;
        long now = System.currentTimeMillis();
        boolean was = slow;
        slow = tooSlow(slow, mc.getFps(), now - slowSince);
        if (slow && !was) slowSince = now;
        if (slow) return; // on a weak phone the frames matter more than the smear

        RenderTarget target = mc.gameRenderer.mainRenderTarget();
        float fovY = Waypoints.lastFov > 1f ? Waypoints.lastFov : mc.options.fov().get(); // includes zoom
        float[] d = blur(dYaw, dPitch, fovY, target.width / (float) Math.max(1, target.height), shutter());
        if (d == null) return; // too small to see: skip the whole pass

        try {
            draw(target, d);
        } catch (Throwable t) {
            broken = true; // never take the game down for a visual effect
        }
    }

    /** How much of a frame the "shutter" stays open: bigger = longer smear. */
    static float shutter() {
        switch (AqualisConfig.str("motion_blur_strength", "medium")) {
            case "low": return 0.35f;
            case "high": return 0.9f;
            default: return 0.6f;
        }
    }

    /**
     * Blur length and direction in screen UV for a turn of dYaw/dPitch degrees this frame,
     * or null when it would be under about a pixel. Public for tests.
     */
    public static float[] blur(float dYaw, float dPitch, float fovYDeg, float aspect, float shutter) {
        double fovY = Math.toRadians(Math.max(10, fovYDeg));
        double fovX = 2 * Math.atan(Math.tan(fovY / 2) * aspect);
        float x = (float) (Math.toRadians(dYaw) / fovX) * shutter;
        float y = (float) (Math.toRadians(dPitch) / fovY) * shutter;
        float len = (float) Math.hypot(x, y);
        if (len < 0.002f) return null;
        float max = 0.08f; // big flicks would smear the whole screen
        if (len > max) { x *= max / len; y *= max / len; }
        return new float[] { -x, y };
    }

    /** Whether the blur should be off at this FPS, given whether it was off already and for how long. */
    static boolean tooSlow(boolean wasOff, int fps, long offForMs) {
        if (wasOff) return offForMs < HOLD_MS || fps < ON_FPS;
        return fps < OFF_FPS;
    }

    /** Samples for a smear this many pixels long: about one per 5 px, 4 to [MAX_SAMPLES]. */
    static int samples(float lenPx) {
        return Math.max(4, Math.min(MAX_SAMPLES, Math.round(lenPx / 5f)));
    }

    static float wrap(float deg) {
        deg %= 360f;
        if (deg > 180f) deg -= 360f;
        if (deg < -180f) deg += 360f;
        return deg;
    }

    private static void draw(RenderTarget target, float[] d) {
        GpuTexture color = target.getColorTexture();
        if (color == null) return;
        int w = color.getWidth(0), h = color.getHeight(0);
        GpuDevice device = RenderSystem.getDevice();
        if (copy == null || copy.getWidth(0) != w || copy.getHeight(0) != h || copy.getFormat() != color.getFormat()) {
            if (copyView != null) copyView.close();
            if (copy != null) copy.close();
            copy = device.createTexture(() -> "Aqualis motion blur", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                    color.getFormat(), w, h, 1, 1);
            copyView = device.createTextureView(copy);
        }
        var encoder = device.createCommandEncoder();
        encoder.copyTextureToTexture(color, copy, 0, 0, 0, 0, 0, w, h);

        float len = (float) Math.hypot(d[0] * w, d[1] * h);           // in pixels
        int samples = samples(len);
        GpuBufferSlice uniforms = RenderSystem.getDynamicUniforms()
                .writeTransform(new Matrix4f(), new Vector4f(d[0], d[1], 0f, samples), new Vector3f(), new Matrix4f());
        try (RenderPass pass = encoder.createRenderPass(() -> "Aqualis motion blur", target.getColorTextureView(), Optional.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", uniforms);
            pass.setUniform("InSampler", copyView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.draw(3, 1, 0, 0);
        }
    }
}
