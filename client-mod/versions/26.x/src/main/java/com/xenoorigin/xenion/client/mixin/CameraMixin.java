package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.Freelook;
import com.xenoorigin.xenion.client.Zoom;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 26.3: the camera works out its own angles and field of view.
 * Freelook: the camera uses its own angles while the player keeps facing ahead.
 * Zoom: scales the field of view the world is drawn with.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @ModifyArg(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V"), index = 0)
    private float aqualis$yaw(float yaw) { return Freelook.active ? Freelook.yaw : yaw; }

    @ModifyArg(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V"), index = 1)
    private float aqualis$pitch(float pitch) { return Freelook.active ? Freelook.pitch : pitch; }

    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void aqualis$zoom(float partialTicks, CallbackInfoReturnable<Float> cir) {
        float f = Zoom.factor();
        if (f != 1f) cir.setReturnValue(cir.getReturnValueF() * f);
        com.xenoorigin.xenion.client.Waypoints.lastFov = cir.getReturnValueF();
    }
}
