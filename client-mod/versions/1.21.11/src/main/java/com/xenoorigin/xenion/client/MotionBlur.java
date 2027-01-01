package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.OptionalInt;

/**
 * Motion blur when you turn the camera: the picture is smeared along the way it moves, like a camera's shutter
 * (see {@link Smear}). Standing still or moving without turning draws nothing extra.
 * Drawn after the world and before your hand, so the hand stays sharp.
 */
public final class MotionBlur {
    private MotionBlur() {}

    private static boolean broken, warm;
    /** Drawn once without being seen, so the first turn doesn't wait for the shaders to be made. */
    private static final float[] UNSEEN = { 0.001f, 0f, 0f };

    /** Called each frame just before the hand is drawn. Render thread. */
    public static void apply(Camera camera) {
        if (broken || !AqualisConfig.on("motion_blur")) return;
        Minecraft mc = Minecraft.getInstance();
        RenderTarget target = mc.getMainRenderTarget();
        float fovY = Waypoints.lastFov > 1f ? Waypoints.lastFov : mc.options.fov().get(); // includes zoom
        float[] d = Smear.next(camera.yRot(), camera.xRot(), fovY, target.width / (float) Math.max(1, target.height), Smear.shutter());
        if (!warm) { warm = true; d = UNSEEN; }
        else if (d == null || mc.screen != null && mc.isPaused() || Smear.tooSlow(mc.getFps())) return;
        try {
            draw(target, d);
        } catch (Throwable t) {
            broken = true; // never take the game down for a visual effect
            System.out.println("[Fenix] motion blur is off: " + t);
        }
    }

    private static final RenderPipeline SMEAR = pipeline("motion_blur").withoutBlend().build();
    private static final RenderPipeline LAY = pipeline("motion_blur_lay").withBlend(BlendFunction.TRANSLUCENT).build();

    private static RenderPipeline.Builder pipeline(String name) {
        return RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath("xenion-client", "pipeline/" + name))
                .withVertexShader("core/screenquad")
                .withFragmentShader(Identifier.fromNamespaceAndPath("xenion-client", "post/" + name))
                .withSampler("InSampler")
                .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                .withDepthWrite(false)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withColorWrite(true, false)
                .withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES);
    }

    private static GpuTexture small;
    private static GpuTextureView smallView;

    /**
     * Two cheap steps: smear a small picture of the world, then lay it over the sharp one.
     * (It used to copy the whole screen and read it up to ten times a pixel, which a phone felt on every turn.)
     */
    private static void draw(RenderTarget target, float[] d) {
        GpuTexture color = target.getColorTexture();
        if (color == null) return;
        int by = Smear.shrink(color.getHeight(0)), w = Math.max(1, color.getWidth(0) / by), h = Math.max(1, color.getHeight(0) / by);
        GpuDevice device = RenderSystem.getDevice();
        if (small == null || small.getWidth(0) != w || small.getHeight(0) != h || small.getFormat() != color.getFormat()) {
            if (smallView != null) smallView.close();
            if (small != null) small.close();
            small = device.createTexture(() -> "Fenix motion blur", GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING,
                    color.getFormat(), w, h, 1, 1);
            smallView = device.createTextureView(small);
        }
        GpuBufferSlice uniforms = RenderSystem.getDynamicUniforms()
                .writeTransform(new Matrix4f(), new Vector4f(d[0], d[1], d[2], 1f), new Vector3f(), new Matrix4f());
        pass(SMEAR, smallView, OptionalInt.of(0xFF000000), target.getColorTextureView(), uniforms); // cleared: nothing old has to be read back
        pass(LAY, target.getColorTextureView(), OptionalInt.empty(), smallView, uniforms);
    }

    private static void pass(RenderPipeline pipeline, GpuTextureView to, OptionalInt clear, GpuTextureView from, GpuBufferSlice uniforms) {
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Fenix motion blur", to, clear)) {
            pass.setPipeline(pipeline);
            pass.setUniform("DynamicTransforms", uniforms);
            pass.bindTexture("InSampler", from, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.draw(0, 3);
        }
    }
}
