package com.xenoorigin.xenion.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.xenoorigin.xenion.client.HandSway;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dynamic Hand Sway: see {@link HandSway}. 26.3 draws the first-person hands in FirstPersonHandsAndItemsRenderer. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Inject(method = "submitHandsWithItems", at = @At("HEAD"))
    private void aqualis$swayIn(float partialTick, PoseStack pose, SubmitNodeCollector collector, PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, CallbackInfo ci) {
        pose.pushPose();
        var player = Minecraft.getInstance().player;
        if (player != null) HandSway.apply(pose, player, partialTick);
    }

    @Inject(method = "submitHandsWithItems", at = @At("RETURN"))
    private void aqualis$swayOut(float partialTick, PoseStack pose, SubmitNodeCollector collector, PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, CallbackInfo ci) {
        pose.popPose();
    }
}
