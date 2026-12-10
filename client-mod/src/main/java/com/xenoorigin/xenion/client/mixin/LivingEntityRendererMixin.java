package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.AqualisConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Own nametag: shows your own name above your head in third person. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("RETURN"), cancellable = true)
    private void aqualis$ownName(LivingEntity entity, double distance, CallbackInfoReturnable<Boolean> cir) {
        if (!AqualisConfig.on("own_name") || cir.getReturnValueZ()) return;
        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.player && !mc.options.getCameraType().isFirstPerson() && !mc.options.hideGui) cir.setReturnValue(true);
    }
}
