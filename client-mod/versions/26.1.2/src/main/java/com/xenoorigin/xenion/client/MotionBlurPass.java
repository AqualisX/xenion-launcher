package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.Optional;
import java.util.OptionalInt;

/**
 * Draws {@link MotionBlur}'s smear in two cheap steps: smear a small picture of the world, then lay it over the sharp one.
 * (It used to copy the whole screen and read it up to ten times a pixel, which a phone felt on every turn.)
 */
final class MotionBlurPass {
    private MotionBlurPass() {}

    private static final RenderPipeline SMEAR = pipeline("motion_blur", Optional.empty());
    private static final RenderPipeline LAY = pipeline("motion_blur_lay", Optional.of(BlendFunction.TRANSLUCENT));

    private static RenderPipeline pipeline(String name, Optional<BlendFunction> blend) {
        return RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath("xenion-client", "pipeline/" + name))
                .withVertexShader("core/screenquad")
                .withFragmentShader(Identifier.fromNamespaceAndPath("xenion-client", "post/" + name))
                .withSampler("InSampler")
                .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                // RGB only, no depth
                .withColorTargetState(new ColorTargetState(blend, ColorTargetState.WRITE_COLOR))
                .withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES)
                .build();
    }

    private static GpuTexture small;
    private static GpuTextureView smallView;

    static void draw(RenderTarget target, float[] d) {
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
