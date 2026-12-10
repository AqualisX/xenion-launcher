package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.Freelook;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Freelook: the camera uses its own angles while the player keeps facing ahead. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @ModifyArg(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V"), index = 0)
    private float aqualis$yaw(float yaw) { return Freelook.active ? Freelook.yaw : yaw; }

    @ModifyArg(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V"), index = 1)
    private float aqualis$pitch(float pitch) { return Freelook.active ? Freelook.pitch : pitch; }
}
