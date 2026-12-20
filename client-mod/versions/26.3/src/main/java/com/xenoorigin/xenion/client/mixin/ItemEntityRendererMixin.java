package com.xenoorigin.xenion.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.xenoorigin.xenion.client.ItemGround;
import com.xenoorigin.xenion.client.ItemPhysics;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemClusterRenderState;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Item Physics: see {@link ItemPhysics}. */
@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V", at = @At("TAIL"))
    private void aqualis$ground(ItemEntity item, ItemEntityRenderState state, float partialTick, CallbackInfo ci) {
        if (state instanceof ItemGround g) g.aqualis$setGround(item.onGround() || item.isInWater() && item.getDeltaMovement().lengthSqr() < 0.001,
                (item.getId() * 47 % 360 + 360) % 360);
    }

    @Redirect(method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/ItemEntityRenderer;submitMultipleFromCount(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/ItemClusterRenderState;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/phys/AABB;)V"))
    private void aqualis$physics(PoseStack pose, SubmitNodeCollector collector, int light, ItemClusterRenderState cluster, RandomSource random, AABB box,
                                 ItemEntityRenderState state, PoseStack pose2, SubmitNodeCollector collector2, CameraRenderState camera) {
        if (ItemPhysics.on()) {
            pose.popPose();  // back to where the game pushed, before its hover and spin
            pose.pushPose();
            ItemPhysics.pose(pose, state, box);
        }
        ItemEntityRenderer.submitMultipleFromCount(pose, collector, light, cluster, random, box);
    }
}
