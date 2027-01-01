package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.Compat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.xenoorigin.xenion.client.AqualisConfig;
import com.xenoorigin.xenion.client.KillFx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Own nametag (your own name above your head in third person) and kill animations on what you kill. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("RETURN"), cancellable = true)
    private void aqualis$ownName(LivingEntity entity, double distance, CallbackInfoReturnable<Boolean> cir) {
        if (!AqualisConfig.on("own_name") || cir.getReturnValueZ()) return;
        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.player && !mc.options.getCameraType().isFirstPerson() && !Compat.hudHidden(mc)) cir.setReturnValue(true);
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
    private void aqualis$killState(LivingEntity entity, LivingEntityRenderState state, float partialTick, CallbackInfo ci) {
        KillFx.extract(entity, state);
    }

    @Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V", at = @At("TAIL"))
    private void aqualis$killPose(LivingEntityRenderState state, PoseStack pose, float bodyRot, float scale, CallbackInfo ci) {
        KillFx.transform(state, pose);
    }
}
