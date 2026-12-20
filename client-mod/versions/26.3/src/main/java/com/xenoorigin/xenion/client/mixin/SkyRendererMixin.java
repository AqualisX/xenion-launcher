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

    @Inject(method = "renderSkyDisc", at = @At("TAIL"))
    private void aqualis$skybox(int color, CallbackInfo ci) {
        net.minecraft.util.profiling.Profiler.get().push("aqualis_skybox");
        Sky.drawSkybox();
        net.minecraft.util.profiling.Profiler.get().pop();
    }
}
