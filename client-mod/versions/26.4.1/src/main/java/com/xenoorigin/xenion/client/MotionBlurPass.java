package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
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
import org.joml.Vector4fc;

import java.util.Optional;

/**
 * Draws {@link MotionBlur}'s smear in two cheap steps: smear a small picture of the world, then lay it over the sharp one.
 * (It used to copy the whole screen and read it up to ten times a pixel, which a phone felt on every turn.)
 */
final class MotionBlurPass {
    private MotionBlurPass() {}

    private static final RenderPipeline SMEAR = pipeline("motion_blur", Optional.empty());
    private static final RenderPipeline LAY = pipeline("motion_blur_lay", Optional.of(BlendFunction.TRANSLUCENT));

    private static RenderPipeline pipeline(String name, Optional<BlendFunction> blend) {
        return RenderPipeline.builder(
                        RenderPipeline.builder().withBindGroupLayout(BindGroupLayouts.GLOBALS).buildSnippet())
                .withLocation(Identifier.fromNamespaceAndPath("xenion-client", "pipeline/" + name))
                .withVertexShader("core/screentriangle")
                .withFragmentShader(Identifier.fromNamespaceAndPath("xenion-client", "post/" + name + "_263"))
                .withBindGroupLayout(BindGroupLayouts.IN_SAMPLER)
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                // RGB only, no depth
                .withColorTargetState(new ColorTargetState(blend, ColorTargetState.WRITE_COLOR))
                .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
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
        pass(SMEAR, smallView, Optional.of(new Vector4f(0f, 0f, 0f, 1f)), target.getColorTextureView(), uniforms); // cleared: nothing old has to be read back
        pass(LAY, target.getColorTextureView(), Optional.empty(), smallView, uniforms);
    }

    private static void pass(RenderPipeline pipeline, GpuTextureView to, Optional<Vector4fc> clear, GpuTextureView from, GpuBufferSlice uniforms) {
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Fenix motion blur", RenderPassLayouts.COLOR_ONLY, to, clear)) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", uniforms);
            pass.setUniform("InSampler", from, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.draw(3, 1, 0, 0);
        }
    }
}
