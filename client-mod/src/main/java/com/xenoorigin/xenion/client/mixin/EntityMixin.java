package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.Freelook;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Freelook: looking around turns the camera, not the player. */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void aqualis$freelook(double dx, double dy, CallbackInfo ci) {
        if (Freelook.holding() && (Object) this == Minecraft.getInstance().player) {
            Freelook.turn(dx, dy);
            ci.cancel();
        }
    }
}
