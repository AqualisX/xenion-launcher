package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.Optional;

/** Draws {@link MotionBlur}'s smear: a copy of the picture, then one full-screen pass over the original. */
final class MotionBlurPass {
    private MotionBlurPass() {}

    private static final RenderPipeline PIPELINE = RenderPipeline.builder(
                    RenderPipeline.builder().withBindGroupLayout(BindGroupLayouts.GLOBALS).buildSnippet())
            .withLocation(Identifier.fromNamespaceAndPath("xenion-client", "pipeline/motion_blur"))
            .withVertexShader("core/screenquad")
            .withFragmentShader(Identifier.fromNamespaceAndPath("xenion-client", "post/motion_blur_263"))
            .withBindGroupLayout(BindGroupLayouts.IN_SAMPLER)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            // RGB only, no blend, no depth: same as before.
            .withColorTargetState(new ColorTargetState(Optional.empty(), ColorTargetState.WRITE_COLOR))
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .build();

    private static GpuTexture copy;
    private static GpuTextureView copyView;

    static void draw(RenderTarget target, float[] d) {
        GpuTexture color = target.getColorTexture();
        if (color == null) return;
        int w = color.getWidth(0), h = color.getHeight(0);
        GpuDevice device = RenderSystem.getDevice();
        if (copy == null || copy.getWidth(0) != w || copy.getHeight(0) != h || copy.getFormat() != color.getFormat()) {
            if (copyView != null) copyView.close();
            if (copy != null) copy.close();
            copy = device.createTexture(() -> "Fenix motion blur", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                    color.getFormat(), w, h, 1, 1);
            copyView = device.createTextureView(copy);
        }
        var encoder = device.createCommandEncoder();
        encoder.copyTextureToTexture(color, copy, 0, 0, 0, 0, 0, w, h);

        float len = (float) Math.hypot(d[0] * w, d[1] * h);           // in pixels
        int samples = MotionBlur.samples(len);
        GpuBufferSlice uniforms = RenderSystem.getDynamicUniforms()
                .writeTransform(new Matrix4f(), new Vector4f(d[0], d[1], 0f, samples), new Vector3f(), new Matrix4f());
        try (RenderPass pass = encoder.createRenderPass(() -> "Fenix motion blur", RenderPassLayouts.COLOR_ONLY, target.getColorTextureView(), Optional.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE, pass.activeSubpass()));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", uniforms);
            pass.setUniform("InSampler", copyView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.draw(3, 1, 0, 0);
        }
    }
}
