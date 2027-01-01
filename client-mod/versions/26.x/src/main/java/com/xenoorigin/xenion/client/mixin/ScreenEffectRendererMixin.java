package com.xenoorigin.xenion.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.xenoorigin.xenion.client.AqualisConfig;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Low fire: draws the on-fire overlay lower so it covers less of the screen. (26.1 calls it renderFire.) */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {
    @Inject(method = {"submitFire", "renderFire"}, at = @At("HEAD"))
    private static void aqualis$lowFireStart(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose) {
        pose.pushPose();
        if (AqualisConfig.on("low_fire")) pose.translate(0f, -0.3f, 0f);
    }

    @Inject(method = {"submitFire", "renderFire"}, at = @At("TAIL"))
    private static void aqualis$lowFireEnd(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose) {
        pose.popPose();
    }
}
