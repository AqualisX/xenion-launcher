package com.xenoorigin.xenion.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.xenoorigin.xenion.client.HandSway;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dynamic Hand Sway: see {@link HandSway}. */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Inject(method = "renderHandsWithItems", at = @At("HEAD"))
    private void aqualis$swayIn(float partialTick, PoseStack pose, SubmitNodeCollector collector, LocalPlayer player, int light, CallbackInfo ci) {
        pose.pushPose();
        HandSway.apply(pose, player, partialTick);
    }

    @Inject(method = "renderHandsWithItems", at = @At("RETURN"))
    private void aqualis$swayOut(float partialTick, PoseStack pose, SubmitNodeCollector collector, LocalPlayer player, int light, CallbackInfo ci) {
        pose.popPose();
    }
}
