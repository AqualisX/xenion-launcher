package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.Sky;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Beautiful sky: nicer colours after the game works out the sky, and the skybox over the sky dome. */
@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {
    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void aqualis$colors(ClientLevel level, float partialTick, Camera camera, SkyRenderState state, CallbackInfo ci) {
        Sky.adjust(state);
    }

    /** 26.3: make textures before the sky pass opens (nothing may be uploaded while it is open). */
    @Inject(method = "render", at = @At("HEAD"))
    private void aqualis$prepare(com.mojang.renderpearl.api.buffers.GpuBufferSlice skyFog, SkyRenderState state, CallbackInfo ci) {
        Sky.prepare();
    }

    @Inject(method = "renderSkyDisc", at = @At("TAIL"))
    private void aqualis$skybox(com.mojang.renderpearl.api.commands.RenderPass pass, org.joml.Vector3fc skyColor, CallbackInfo ci) {
        net.minecraft.util.profiling.Profiler.get().push("aqualis_skybox");
        Sky.drawSkybox(pass);
        net.minecraft.util.profiling.Profiler.get().pop();
    }
}
