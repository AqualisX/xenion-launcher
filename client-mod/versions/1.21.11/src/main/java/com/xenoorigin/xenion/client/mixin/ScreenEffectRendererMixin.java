package com.xenoorigin.xenion.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.xenoorigin.xenion.client.AqualisConfig;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Low fire: draws the on-fire overlay lower so it covers less of the screen. */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {
    @Inject(method = "renderFire", at = @At("HEAD"))
    private static void aqualis$lowFireStart(PoseStack pose, MultiBufferSource buffers, TextureAtlasSprite sprite, CallbackInfo ci) {
        pose.pushPose();
        if (AqualisConfig.on("low_fire")) pose.translate(0f, -0.3f, 0f);
    }

    @Inject(method = "renderFire", at = @At("TAIL"))
    private static void aqualis$lowFireEnd(PoseStack pose, MultiBufferSource buffers, TextureAtlasSprite sprite, CallbackInfo ci) {
        pose.popPose();
    }
}
