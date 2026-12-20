package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.Zoom;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zoom: scales the field of view the game is about to use. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    /** Development FPS bench: marks each frame (does nothing unless a demo script runs a bench). */
    @Inject(method = "render", at = @At("HEAD"))
    private void aqualis$benchFrame(CallbackInfo ci) { com.xenoorigin.xenion.client.Demo.frame(); }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void aqualis$zoom(Camera camera, float partialTick, boolean useFovSetting, CallbackInfoReturnable<Float> cir) {
        float f = Zoom.factor();
        if (f != 1f) cir.setReturnValue(cir.getReturnValueF() * f);
        if (useFovSetting) com.xenoorigin.xenion.client.Waypoints.lastFov = cir.getReturnValueF();
    }
}
