package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.Sky;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sky colours: the game paints most of the sky you see (everything near the horizon) with the fog
 * colour, so the fog gets the same look as the sky, or the new colours would hardly show.
 */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @Inject(method = "computeFogColor", at = @At("RETURN"))
    private void aqualis$skyFog(Camera camera, float partialTick, ClientLevel level, int renderDistance, float darken,
                                Vector4f dest, CallbackInfo ci) {
        // 26.3: the colour is written into dest instead of returned
        Sky.fog(dest, camera, level);
    }
}
